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

enum ReviewPracticeMode: String, CaseIterable, Identifiable, Sendable {
    case cloze
    case apply

    var id: String { rawValue }
}

@MainActor
@Observable
final class AppSession {
    var selectedTab: NuanceTab = .lookup
    var queryText = ""
    var lookupPhase: LookupPhase = .idle
    var lookupResult: LookupResponse?
    /// The open candidate. The main window and the floating panel share it.
    var selectedCandidateID: String?
    /// Terms of all active cards, in `LibraryStore.termKey` form. Stored here because SwiftUI
    /// does not track a manual fetch, so a "saved" state read from the store would not refresh.
    private(set) var savedTerms: Set<String> = []
    var audioStatus: AudioPlaybackStatus = .idle
    var settings: AppSettings
    var tokenDraft = ""
    var hasStoredToken = false
    var syncMessage: String?
    var isSyncing = false
    var healthMessage: String?
    var hotkeyError: String?
    var pendingHandoffQuery: String?
    var floatingPanelActivationCount = 0
    var reviewMode: ReviewPracticeMode = .cloze
    var applyTargetCardId: String?
    var reviewQueue: [ReviewQueueCard] = []
    var remainingSlots = DailyReviewQueue.defaultDailyCap
    var reviewedTodayCount = 0
    var onHotkeyChanged: ((HotkeyBinding) -> Void)?
    var onDismissFloatingPanel: (() -> Void)?

    let container: ModelContainer
    let audio = AudioPlaybackService()
    private(set) var apiClient: NuanceApiClient
    private var token: String
    private var pendingResync = false
    private var lastRegisteredHotkey: HotkeyBinding

    var context: ModelContext { container.mainContext }

    init() {
        var loadedSettings = SettingsStore.load()
        let overrides = DebugOverrides.current
        if let baseURL = overrides?.baseURL { loadedSettings.baseURLString = baseURL }
        // With overrides on, never read the real token: it must not reach a test server.
        let loadedToken = overrides.map { $0.token } ?? (try? KeychainStore.loadToken()) ?? ""
        settings = loadedSettings
        lastRegisteredHotkey = loadedSettings.hotkey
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
            if let storeURL = overrides?.storeURL {
                container = try ModelContainer(for: schema, configurations: ModelConfiguration(schema: schema, url: storeURL))
            } else {
                container = try ModelContainer(for: schema)
            }
        } catch {
            fatalError("Unable to create SwiftData container: \(error)")
        }

        let url = URL(string: loadedSettings.baseURLString) ?? URL(string: AppSettings.defaultAPIBaseURL)!
        apiClient = NuanceApiClient(baseURL: url, bearerToken: loadedToken)

        audio.onStatusChange = { [weak self] status in
            self?.audioStatus = status
        }
    }

    func bootstrap() async {
        _ = await NotificationService.requestAuthorization()
        refreshReviewQueue()
        await refreshReminder()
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
            selectedCandidateID = result.candidates.first?.id
            lookupPhase = .loaded
        } catch {
            lookupPhase = .failed(error.localizedDescription)
        }
    }

    func playAudio(_ text: String, accent: NuanceAccent? = nil, cardId: String? = nil) async {
        let targetAccent = accent ?? settings.preferredAccent
        guard let audioKey = await audio.play(text: text, accent: targetAccent, client: apiClient) else {
            return
        }
        guard let cardId, let card = try? LibraryStore.card(id: cardId, context: context) else {
            return
        }
        var changed = false
        switch targetAccent {
        case .us where card.audioUsKey != audioKey:
            card.audioUsKey = audioKey
            changed = true
        case .uk where card.audioUkKey != audioKey:
            card.audioUkKey = audioKey
            changed = true
        default:
            break
        }
        if changed {
            card.updatedAt = .now
            card.needsSync = true
            try? context.save()
            Task { await syncIfPossible() }
        }
    }

    func saveCandidate(_ candidate: LookupCandidate) {
        do {
            _ = try LibraryStore.saveCandidate(candidate, sourceQuery: lookupResult?.query, context: context)
            refreshReviewQueue()
            Task { await refreshReminder() }
            Task { await syncIfPossible() }
        } catch {
            lookupPhase = .failed(error.localizedDescription)
        }
    }

    func deleteCard(_ card: CardEntity) {
        do {
            try LibraryStore.softDelete(card, context: context)
            if applyTargetCardId == card.id {
                applyTargetCardId = nil
            }
            refreshReviewQueue()
            Task { await refreshReminder() }
            Task { await syncIfPossible() }
        } catch {
            syncMessage = error.localizedDescription
        }
    }

    func isSaved(_ candidate: LookupCandidate) -> Bool {
        savedTerms.contains(LibraryStore.termKey(candidate.term))
    }

    var selectedCandidate: LookupCandidate? {
        guard let candidates = lookupResult?.candidates else { return nil }
        return candidates.first { $0.id == selectedCandidateID } ?? candidates.first
    }

    func practiceCardInApply(cardId: String) {
        applyTargetCardId = cardId
        reviewMode = .apply
        selectedTab = .review
    }

    func refreshReviewQueue() {
        do {
            let cards = try context.fetch(FetchDescriptor<CardEntity>())
            let states = try context.fetch(FetchDescriptor<FsrsStateEntity>())
            let logs = try context.fetch(FetchDescriptor<ReviewLogEntity>())
            let stateByID = Dictionary(
                states.map { ($0.cardId, $0) },
                uniquingKeysWith: { first, _ in first }
            )
            savedTerms = Set(cards.filter { $0.deletedAt == nil }.map { LibraryStore.termKey($0.term) })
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

    func rate(
        cardId: String,
        rating: FsrsRating,
        mode: ReviewMode,
        userSentence: String? = nil,
        feedbackJSON: String? = nil
    ) {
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
            Task { await refreshReminder() }
            Task { await syncIfPossible() }
        } catch {
            syncMessage = error.localizedDescription
        }
    }

    func applyPreferences() {
        SettingsStore.save(settings)
        if settings.hotkey != lastRegisteredHotkey {
            lastRegisteredHotkey = settings.hotkey
            onHotkeyChanged?(settings.hotkey)
        }
        refreshReviewQueue()
        Task { await refreshReminder() }
    }

    func persistSettings(tokenInput: String?) async {
        let trimmedURL = settings.baseURLString.trimmingCharacters(in: .whitespacesAndNewlines)
        if !trimmedURL.isEmpty {
            settings.baseURLString = trimmedURL
        }
        SettingsStore.save(settings)

        guard let url = URL(string: settings.baseURLString), url.scheme != nil else {
            healthMessage = "URL Backend không hợp lệ."
            return
        }

        if let tokenInput {
            let trimmed = tokenInput.trimmingCharacters(in: .whitespacesAndNewlines)
            if !trimmed.isEmpty && trimmed != "••••••••" {
                do {
                    try KeychainStore.saveToken(trimmed)
                    token = trimmed
                    hasStoredToken = true
                    tokenDraft = "••••••••"
                } catch {
                    healthMessage = error.localizedDescription
                    return
                }
            }
        }
        await apiClient.update(baseURL: url, bearerToken: token)
        if settings.hotkey != lastRegisteredHotkey {
            lastRegisteredHotkey = settings.hotkey
            onHotkeyChanged?(settings.hotkey)
        }
        healthMessage = "Đã lưu cấu hình Backend."
        refreshReviewQueue()
        await refreshReminder()
    }

    func clearToken() async {
        do {
            try KeychainStore.deleteToken()
            token = ""
            tokenDraft = ""
            hasStoredToken = false
            if let url = URL(string: settings.baseURLString), url.scheme != nil {
                await apiClient.update(baseURL: url, bearerToken: "")
            }
            healthMessage = "Đã xóa token khỏi Keychain."
        } catch {
            healthMessage = error.localizedDescription
        }
    }

    func testConnection() async {
        let raw = settings.baseURLString.trimmingCharacters(in: .whitespacesAndNewlines)
        guard let url = URL(string: raw), url.scheme != nil else {
            healthMessage = "URL Backend không hợp lệ."
            return
        }
        do {
            let health = try await apiClient.health(baseURLOverride: url)
            healthMessage = "Kết nối tốt. Tra cứu dùng \(health.aiProvider), giọng đọc dùng \(health.ttsProvider)."
        } catch {
            healthMessage = error.localizedDescription
        }
    }

    func syncIfPossible() async {
        guard hasStoredToken else { return }
        if isSyncing {
            pendingResync = true
            return
        }
        isSyncing = true
        defer { isSyncing = false }

        repeat {
            pendingResync = false
            do {
                try await SyncService.sync(context: context, client: apiClient)
                syncMessage = "Đã đồng bộ vừa xong"
                refreshReviewQueue()
                await refreshReminder()
            } catch {
                syncMessage = error.localizedDescription
                break
            }
        } while pendingResync
    }

    func refreshReminder() async {
        await NotificationService.scheduleDailyReminder(
            enabled: settings.reminderEnabled,
            hour: settings.reminderHour,
            minute: settings.reminderMinute,
            dueCount: reviewQueue.count
        )
    }

    func dismissFloatingPanel() {
        onDismissFloatingPanel?()
    }

    func openMainWindow(tab: NuanceTab = .lookup, query: String? = nil) {
        selectedTab = tab
        if let query {
            let trimmed = query.trimmingCharacters(in: .whitespacesAndNewlines)
            if !trimmed.isEmpty {
                pendingHandoffQuery = trimmed
                queryText = trimmed
            }
        }
        NSApp.activate(ignoringOtherApps: true)
        if let window = NSApp.windows.first(where: { $0.identifier?.rawValue == "nuance-main" || $0.title == "Nuance" }) {
            window.makeKeyAndOrderFront(nil)
        }
    }
}
