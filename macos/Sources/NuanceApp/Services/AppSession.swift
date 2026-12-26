import AppKit
import Foundation
import NuanceCore
import Observation
import SwiftData

enum LookupPhase: Equatable {
    case idle
    case loading
    case loaded
    case failed(String)
}

@MainActor
@Observable
final class AppSession {
    var selectedTab: NuanceTab = .lookup
    var queryText = ""
    var lookupPhase: LookupPhase = .idle
    var lookupResult: LookupResponse?
    var audioState: AudioPlaybackState = .idle
    var settings: AppSettings
    var tokenDraft = ""
    var hasStoredToken = false
    var syncMessage: String?
    var isSyncing = false
    var healthMessage: String?
    var pendingHandoffQuery: String?
    var reviewQueue: [ReviewQueueCard] = []
    var remainingSlots = DailyReviewQueue.defaultDailyCap
    var reviewedTodayCount = 0
    var onHotkeyChanged: ((HotkeyBinding) -> Void)?

    let container: ModelContainer
    let audio = AudioPlaybackService()
    private(set) var apiClient: NuanceApiClient
    private var token: String

    var context: ModelContext { container.mainContext }

    init() {
        let loadedSettings = SettingsStore.load()
        let loadedToken = (try? KeychainStore.loadToken()) ?? ""
        settings = loadedSettings
        token = loadedToken
        hasStoredToken = !loadedToken.isEmpty
        tokenDraft = loadedToken.isEmpty ? "" : "••••••••"

        let schema = Schema([
            CardEntity.self,
            FsrsStateEntity.self,
            ReviewLogEntity.self,
            SyncStateEntity.self
        ])
        do {
            container = try ModelContainer(for: schema)
        } catch {
            fatalError("Unable to create SwiftData container: \(error)")
        }

        let url = URL(string: loadedSettings.baseURLString) ?? URL(string: "http://localhost:8787")!
        apiClient = NuanceApiClient(baseURL: url, bearerToken: loadedToken)

        audio.onStateChange = { [weak self] state in
            self?.audioState = state
        }
    }

    func bootstrap() async {
        _ = await NotificationService.requestAuthorization()
        refreshReviewQueue()
        await NotificationService.scheduleDailyReminder(
            hour: settings.reminderHour,
            minute: settings.reminderMinute,
            dueCount: reviewQueue.count
        )
        await syncIfPossible()
    }

    func performLookup(query: String? = nil) async {
        let text = (query ?? queryText).trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.isEmpty else { return }
        queryText = text
        lookupPhase = .loading
        do {
            let result = try await apiClient.lookup(query: text, preferredAccent: settings.preferredAccent)
            lookupResult = result
            lookupPhase = .loaded
        } catch {
            lookupPhase = .failed(error.localizedDescription)
        }
    }

    func playAudio(_ text: String) async {
        await audio.play(text: text, accent: settings.preferredAccent, client: apiClient)
    }

    func saveCandidate(_ candidate: LookupCandidate) {
        do {
            _ = try LibraryStore.saveCandidate(candidate, sourceQuery: lookupResult?.query, context: context)
            refreshReviewQueue()
            Task { await syncIfPossible() }
        } catch {
            lookupPhase = .failed(error.localizedDescription)
        }
    }

    func isSaved(_ candidate: LookupCandidate) -> Bool {
        LibraryStore.isSaved(term: candidate.term, context: context)
    }

    func refreshReviewQueue() {
        do {
            let cards = try context.fetch(FetchDescriptor<CardEntity>())
            let states = try context.fetch(FetchDescriptor<FsrsStateEntity>())
            let logs = try context.fetch(FetchDescriptor<ReviewLogEntity>())
            let stateByID = Dictionary(uniqueKeysWithValues: states.map { ($0.cardId, $0) })
            let queueCards = cards.compactMap { card -> ReviewQueueCard? in
                guard let state = stateByID[card.id] else { return nil }
                return ReviewQueueCard(
                    id: card.id,
                    dueAt: state.dueAt,
                    state: FsrsCardState(rawValue: state.state) ?? .new,
                    deletedAt: card.deletedAt
                )
            }
            let selection = DailyReviewQueue.select(
                cards: queueCards,
                logs: logs.map { ReviewQueueLog(cardId: $0.cardId, reviewedAt: $0.reviewedAt) },
                dailyCap: settings.dailyCardCap,
                now: .now
            )
            reviewQueue = selection.cards
            remainingSlots = selection.remainingSlots
            reviewedTodayCount = selection.reviewedTodayCount
        } catch {
            reviewQueue = []
        }
    }

    func rate(cardId: String, rating: FsrsRating, mode: ReviewMode, userSentence: String? = nil, feedbackJSON: String? = nil) {
        do {
            try LibraryStore.applyReview(
                cardId: cardId,
                rating: rating,
                mode: mode,
                userSentence: userSentence,
                feedbackJSON: feedbackJSON,
                context: context
            )
            refreshReviewQueue()
            Task { await syncIfPossible() }
        } catch {
            syncMessage = error.localizedDescription
        }
    }

    func persistSettings(tokenInput: String?) async {
        SettingsStore.save(settings)
        if let url = URL(string: settings.baseURLString) {
            if let tokenInput {
                let trimmed = tokenInput.trimmingCharacters(in: .whitespacesAndNewlines)
                if !trimmed.isEmpty && trimmed != "••••••••" {
                    try? KeychainStore.saveToken(trimmed)
                    token = trimmed
                    hasStoredToken = true
                    tokenDraft = "••••••••"
                }
            }
            await apiClient.update(baseURL: url, bearerToken: token)
        }
        onHotkeyChanged?(settings.hotkey)
        refreshReviewQueue()
        await NotificationService.scheduleDailyReminder(
            hour: settings.reminderHour,
            minute: settings.reminderMinute,
            dueCount: reviewQueue.count
        )
    }

    func testConnection() async {
        do {
            let health = try await apiClient.health()
            healthMessage = "Connected to \(health.service) · AI \(health.aiProvider) · TTS \(health.ttsProvider)"
        } catch {
            healthMessage = error.localizedDescription
        }
    }

    func syncIfPossible() async {
        guard hasStoredToken else { return }
        isSyncing = true
        defer { isSyncing = false }
        do {
            try await SyncService.sync(context: context, client: apiClient)
            syncMessage = "Synced just now"
            refreshReviewQueue()
        } catch {
            syncMessage = error.localizedDescription
        }
    }

    func openMainWindow(tab: NuanceTab = .lookup, query: String? = nil) {
        selectedTab = tab
        if let query {
            pendingHandoffQuery = query
            queryText = query
        }
        NSApp.activate(ignoringOtherApps: true)
        if let window = NSApp.windows.first(where: { $0.identifier?.rawValue == "nuance-main" || $0.title == "Nuance" }) {
            window.makeKeyAndOrderFront(nil)
        } else {
            NSApp.windows.first?.makeKeyAndOrderFront(nil)
        }
    }
}
