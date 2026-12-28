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
    case learn
    case writing
    case flashcard
    case apply

    var id: String { rawValue }

    var isWritingTrack: Bool { self == .writing }
    var isLearnFlow: Bool { self == .learn || self == .writing }
}

enum LearnPhase: Equatable, Sendable {
    case idle
    case loading
    case active
    case summary
    case offlineFallback(String)
}

struct LearnQueueEntry: Equatable, Sendable, Identifiable {
    let id: String
    let cardId: String
    let term: String
    let cardType: CardType
    let cueVi: String
    let ipa: String
    let partOfSpeech: String
    let register: String
    let registerLevel: Int?
    let nuanceVi: String
    var masteryStage: MasteryStage
    var stageStreak: Int
    let item: LearnExerciseItem
    var effectiveType: LearnExerciseType
    var isRetry: Bool

    init(
        id: String = UUID().uuidString,
        cardId: String,
        term: String,
        cardType: CardType = .vocab,
        cueVi: String = "",
        ipa: String,
        partOfSpeech: String,
        register: String,
        registerLevel: Int?,
        nuanceVi: String,
        masteryStage: MasteryStage,
        stageStreak: Int,
        item: LearnExerciseItem,
        effectiveType: LearnExerciseType,
        isRetry: Bool = false
    ) {
        self.id = id
        self.cardId = cardId
        self.term = term
        self.cardType = cardType
        self.cueVi = cueVi
        self.ipa = ipa
        self.partOfSpeech = partOfSpeech
        self.register = register
        self.registerLevel = registerLevel
        self.nuanceVi = nuanceVi
        self.masteryStage = masteryStage
        self.stageStreak = stageStreak
        self.item = item
        self.effectiveType = effectiveType
        self.isRetry = isRetry
    }
}

struct LearnAnswerOutcome: Equatable, Sendable {
    let isCorrect: Bool
    let selectedOptionId: String?
    let userInput: String?
    let applyFeedback: ParsedApplyFeedback?
    let rating: FsrsRating
    let nextIntervalLabel: String
    let transition: MasteryTransition?
    let isRetry: Bool
    let usedFramePeek: Bool
}

struct PromotedWordSummary: Equatable, Sendable, Identifiable {
    var id: String { cardId }
    let cardId: String
    let term: String
    let newStage: MasteryStage
}

struct LearnSessionState: Equatable, Sendable {
    var phase: LearnPhase = .idle
    var accent: NuanceAccent = .us
    var queue: [LearnQueueEntry] = []
    var currentIndex: Int = 0
    var totalInitialCards: Int = 0
    var firstTryCorrectCount: Int = 0
    var audioMutedForSession: Bool = false
    var typedAnswer: String = ""
    var hintsUsed: Int = 0
    var grammarRetryUsed: Bool = false
    var grammarRetryPrompt: String?
    var applySentence: String = ""
    var isEvaluatingApply: Bool = false
    var applyError: String?
    var commitError: String? = nil
    var frameHintRevealed: Bool = false
    var outcome: LearnAnswerOutcome?
    var promotedWords: [PromotedWordSummary] = []

    var currentEntry: LearnQueueEntry? {
        queue.indices.contains(currentIndex) ? queue[currentIndex] : nil
    }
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
    var reviewMode: ReviewPracticeMode = .learn
    var learnState = LearnSessionState()
    var applyTargetCardId: String?
    private var applyReturnMode: ReviewPracticeMode?
    var isAddWritingSheetPresented = false
    var reviewQueue: [ReviewQueueCard] = []
    private(set) var vocabReviewQueue: [ReviewQueueCard] = []
    private(set) var writingReviewQueue: [ReviewQueueCard] = []
    private(set) var nextLearnBatch: [ReviewQueueCard] = []
    private(set) var vocabNextLearnBatch: [ReviewQueueCard] = []
    private(set) var writingNextLearnBatch: [ReviewQueueCard] = []
    private(set) var writingTotalCardCount = 0
    var remainingSlots = DailyReviewQueue.defaultDailyCap
    var reviewedTodayCount = 0
    private(set) var vocabReviewedTodayCount = 0
    private(set) var writingReviewedTodayCount = 0
    var onHotkeyChanged: ((HotkeyBinding) -> Void)?
    var onDismissFloatingPanel: (() -> Void)?

    var totalDueBadgeCount: Int {
        vocabReviewQueue.count + writingReviewQueue.count
    }

    let container: ModelContainer
    let audio = AudioPlaybackService()
    private(set) var apiClient: NuanceApiClient
    private var token: String
    private var pendingResync = false
    private var lastRegisteredHotkey: HotkeyBinding
    private var isLearnRequestInFlight = false
    private var isCommittingLearnOutcome = false
    private var learnSessionGeneration = 0
    private var learnLoadTask: Task<Void, Never>?
    private var backgroundReminderTask: Task<Void, Never>?
    private var autoLearnAttemptedForCurrentVisit = false

    var context: ModelContext { container.mainContext }

    var nextLearnBatchCount: Int {
        nextLearnBatch.count
    }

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
        if backgroundReminderTask == nil {
            backgroundReminderTask = Task { [weak self] in
                while !Task.isCancelled {
                    try? await Task.sleep(for: .seconds(30 * 60))
                    guard !Task.isCancelled, let self else { break }
                    await self.syncIfPossible()
                    await self.refreshReminder()
                }
            }
        }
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

    func playAudio(
        _ text: String,
        accent: NuanceAccent? = nil,
        cardId: String? = nil,
        audioUrl: String? = nil,
        audioKey: String? = nil
    ) async {
        let targetAccent = accent ?? settings.preferredAccent
        guard let resolvedKey = await audio.play(
            text: text,
            accent: targetAccent,
            client: apiClient,
            audioUrl: audioUrl,
            audioKey: audioKey
        ) else {
            return
        }
        guard let cardId, let card = try? LibraryStore.card(id: cardId, context: context) else {
            return
        }
        var changed = false
        switch targetAccent {
        case .us where card.audioUsKey != resolvedKey:
            card.audioUsKey = resolvedKey
            changed = true
        case .uk where card.audioUkKey != resolvedKey:
            card.audioUkKey = resolvedKey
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

    func playLearnAudio(text: String, audioUrl: String? = nil, audioKey: String? = nil) async {
        await playAudio(
            text,
            accent: learnState.accent,
            cardId: nil,
            audioUrl: audioUrl,
            audioKey: audioKey
        )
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

    func extractWritingFrames(input: String, contextHint: String?) async throws -> [ExtractedFrame] {
        let trimmedInput = input.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedHint = contextHint?.trimmingCharacters(in: .whitespacesAndNewlines)
        let response = try await apiClient.extractFrames(
            FrameExtractRequest(
                input: trimmedInput,
                contextHint: (trimmedHint?.isEmpty == false) ? trimmedHint : nil
            )
        )
        return response.frames
    }

    @discardableResult
    func saveWritingFrames(_ frames: [ExtractedFrame], sourceQuery: String?) -> Int {
        var savedCount = 0
        for frame in frames {
            let trimmed = frame.frame.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !trimmed.isEmpty else { continue }
            do {
                _ = try LibraryStore.saveFrame(frame, sourceQuery: sourceQuery, context: context)
                savedCount += 1
            } catch {
                syncMessage = error.localizedDescription
            }
        }
        if savedCount > 0 {
            refreshReviewQueue()
            Task { await refreshReminder() }
            Task { await syncIfPossible() }
        }
        return savedCount
    }

    func deleteCard(_ card: CardEntity) {
        do {
            try LibraryStore.softDelete(card, context: context)
            if applyTargetCardId == card.id {
                applyTargetCardId = nil
                applyReturnMode = nil
            }
            pruneLearnQueue(removingCardId: card.id, wasDeleted: true)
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
        audio.stop()
        if learnState.phase == .loading {
            cancelInFlightLearnLoad()
        }
        if selectedTab == .review && reviewMode != .apply {
            applyReturnMode = reviewMode
        } else if selectedTab != .review {
            applyReturnMode = nil
        }
        applyTargetCardId = cardId
        reviewMode = .apply
        selectedTab = .review
    }

    func cancelManualApply() {
        let targetMode = applyReturnMode ?? .learn
        applyTargetCardId = nil
        applyReturnMode = nil
        setReviewMode(targetMode)
    }

    func finishManualApplyRating() {
        let targetMode = applyReturnMode
        applyTargetCardId = nil
        applyReturnMode = nil
        if let targetMode {
            setReviewMode(targetMode)
        } else {
            refreshReviewQueue()
        }
    }

    func onReviewTabAppear() {
        refreshReviewQueue()
        guard reviewMode.isLearnFlow else { return }
        switch learnState.phase {
        case .idle:
            if !autoLearnAttemptedForCurrentVisit && !reviewQueue.isEmpty {
                autoLearnAttemptedForCurrentVisit = true
                startLearnSession()
            }
        case .summary:
            if !reviewQueue.isEmpty {
                autoLearnAttemptedForCurrentVisit = true
                startLearnSession(forceReload: true)
            }
        case .loading, .active, .offlineFallback:
            break
        }
    }

    func onReviewTabDisappear() {
        audio.stop()
        autoLearnAttemptedForCurrentVisit = false
    }

    func setReviewMode(_ mode: ReviewPracticeMode) {
        if reviewMode == mode { return }
        audio.stop()
        let previousTrackIsWriting = reviewMode.isWritingTrack
        let nextTrackIsWriting = mode.isWritingTrack
        let switchedTrack = previousTrackIsWriting != nextTrackIsWriting

        if (!mode.isLearnFlow || switchedTrack) && learnState.phase == .loading {
            cancelInFlightLearnLoad()
        }
        if mode != .apply {
            applyTargetCardId = nil
            applyReturnMode = nil
        }
        reviewMode = mode
        if switchedTrack {
            learnSessionGeneration += 1
            learnLoadTask?.cancel()
            learnLoadTask = nil
            isLearnRequestInFlight = false
            isCommittingLearnOutcome = false
            learnState = LearnSessionState(
                phase: .idle,
                accent: settings.preferredAccent,
                audioMutedForSession: learnState.audioMutedForSession
            )
        }
        refreshReviewQueue()
        if mode.isLearnFlow {
            switch learnState.phase {
            case .idle:
                if !reviewQueue.isEmpty {
                    startLearnSession()
                }
            case .summary:
                if !reviewQueue.isEmpty {
                    startLearnSession(forceReload: true)
                } else {
                    learnState.phase = .idle
                }
            case .loading, .active, .offlineFallback:
                break
            }
        }
    }

    func revealBlindFrameHint() {
        guard learnState.outcome == nil else { return }
        learnState.frameHintRevealed = true
    }

    private func cancelInFlightLearnLoad() {
        learnSessionGeneration += 1
        learnLoadTask?.cancel()
        learnLoadTask = nil
        isLearnRequestInFlight = false
        if learnState.phase == .loading {
            learnState.phase = .idle
        }
    }

    func startLearnSession(forceReload: Bool = false, practiceAllFrames: Bool = false) {
        if isLearnRequestInFlight { return }
        if !forceReload && (learnState.phase == .loading || learnState.phase == .active) {
            return
        }
        audio.stop()

        let isWriting = reviewMode.isWritingTrack
        let batchData = fetchNextLearnBatch(isWriting: isWriting, practiceAllFrames: practiceAllFrames)
        guard !batchData.inputs.isEmpty else {
            learnState = LearnSessionState(
                phase: .idle,
                accent: settings.preferredAccent,
                audioMutedForSession: learnState.audioMutedForSession
            )
            return
        }

        learnSessionGeneration += 1
        let requestGen = learnSessionGeneration
        isCommittingLearnOutcome = false
        isLearnRequestInFlight = true
        let audioEnabled = isWriting ? false : !learnState.audioMutedForSession
        let preferredAccent = settings.preferredAccent
        let request = LearnSessionRequest(
            cards: batchData.inputs,
            preferredAccent: preferredAccent,
            audioEnabled: audioEnabled
        )
        let snapshots = batchData.snapshots

        learnState = LearnSessionState(
            phase: .loading,
            accent: preferredAccent,
            audioMutedForSession: isWriting ? learnState.audioMutedForSession : !audioEnabled
        )

        learnLoadTask = Task { [weak self] in
            guard let self else { return }
            defer {
                if self.learnSessionGeneration == requestGen {
                    self.isLearnRequestInFlight = false
                    self.learnLoadTask = nil
                }
            }
            do {
                let response = try await self.apiClient.generateLearnSession(request)
                guard self.learnSessionGeneration == requestGen && !Task.isCancelled else { return }

                let entries = response.items.compactMap { item -> LearnQueueEntry? in
                    guard let snap = snapshots[item.cardId],
                          let liveCard = try? LibraryStore.card(id: item.cardId, context: self.context),
                          liveCard.deletedAt == nil else { return nil }
                    let effectiveType = audioEnabled
                        ? item.exerciseType
                        : TypingEvaluator.toMutedExerciseType(item.exerciseType)
                    return LearnQueueEntry(
                        cardId: snap.cardId,
                        term: snap.term,
                        cardType: snap.cardType,
                        cueVi: snap.cueVi,
                        ipa: snap.ipa,
                        partOfSpeech: snap.partOfSpeech,
                        register: snap.register,
                        registerLevel: snap.registerLevel,
                        nuanceVi: snap.nuanceVi,
                        masteryStage: snap.masteryStage,
                        stageStreak: snap.stageStreak,
                        item: item,
                        effectiveType: effectiveType,
                        isRetry: false
                    )
                }

                // Best-effort local audio prefetch for listening cards.
                for item in response.items where item.exerciseType.isListening {
                    if let audioText = item.audioText,
                       !audioText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
                       let audioUrl = item.audioUrl,
                       !audioUrl.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                        let accent = response.accent
                        let audioKey = item.audioKey
                        Task { [weak self] in
                            guard let self else { return }
                            await self.audio.prefetch(
                                text: audioText,
                                accent: accent,
                                audioUrl: audioUrl,
                                audioKey: audioKey,
                                client: self.apiClient
                            )
                        }
                    }
                }

                if entries.isEmpty {
                    self.learnState.phase = .offlineFallback("Phiên học trả về trống. Bạn có thể ôn Flashcard cục bộ.")
                } else {
                    self.learnState = LearnSessionState(
                        phase: .active,
                        accent: response.accent,
                        queue: entries,
                        currentIndex: 0,
                        totalInitialCards: entries.count,
                        audioMutedForSession: isWriting ? self.learnState.audioMutedForSession : !audioEnabled
                    )
                    if self.selectedTab == .review,
                       self.reviewMode == .learn,
                       !self.learnState.audioMutedForSession {
                        self.autoPlayIfListening(entries[0], accent: response.accent)
                    }
                }
            } catch {
                guard self.learnSessionGeneration == requestGen && !Task.isCancelled else { return }
                self.learnState.phase = .offlineFallback(error.localizedDescription)
            }
        }
    }

    private struct LearnCardSnapshot {
        let cardId: String
        let term: String
        let cardType: CardType
        let cueVi: String
        let ipa: String
        let partOfSpeech: String
        let register: String
        let registerLevel: Int?
        let nuanceVi: String
        let masteryStage: MasteryStage
        let stageStreak: Int
    }

    private func fetchNextLearnBatch(
        isWriting: Bool = false,
        practiceAllFrames: Bool = false
    ) -> (inputs: [LearnSessionCardInput], snapshots: [String: LearnCardSnapshot]) {
        refreshReviewQueue()
        let cards = (try? context.fetch(FetchDescriptor<CardEntity>())) ?? []
        let states = (try? context.fetch(FetchDescriptor<FsrsStateEntity>())) ?? []
        let cardByID = Dictionary(cards.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        let stateByID = Dictionary(states.map { ($0.cardId, $0) }, uniquingKeysWith: { first, _ in first })

        var batchIDs = isWriting ? writingNextLearnBatch.map(\.id) : vocabNextLearnBatch.map(\.id)
        if isWriting && practiceAllFrames && batchIDs.isEmpty {
            batchIDs = cards
                .filter { $0.deletedAt == nil && $0.kind == .frame }
                .sorted { lhs, rhs in
                    let lDue = stateByID[lhs.id]?.dueAt ?? .distantPast
                    let rDue = stateByID[rhs.id]?.dueAt ?? .distantPast
                    return lDue < rDue
                }
                .prefix(DailyReviewQueue.learnBatchSize)
                .map(\.id)
        }
        guard !batchIDs.isEmpty else { return ([], [:]) }

        var inputs: [LearnSessionCardInput] = []
        var snapshots: [String: LearnCardSnapshot] = [:]

        for id in batchIDs {
            guard let card = cardByID[id], card.deletedAt == nil, let state = stateByID[id] else { continue }
            let stage = state.stage
            inputs.append(
                LearnSessionCardInput(
                    cardId: card.id,
                    term: card.term,
                    cardType: card.kind,
                    partOfSpeech: card.partOfSpeech,
                    register: card.register,
                    registerLevel: card.registerLevel,
                    nuanceVi: card.nuanceVi,
                    exampleEn: card.exampleEn,
                    cueVi: card.cueVi,
                    masteryStage: stage,
                    stageStreak: state.stageStreak
                )
            )
            snapshots[card.id] = LearnCardSnapshot(
                cardId: card.id,
                term: card.term,
                cardType: card.kind,
                cueVi: card.cueVi,
                ipa: card.ipa,
                partOfSpeech: card.partOfSpeech,
                register: card.register,
                registerLevel: card.registerLevel,
                nuanceVi: card.nuanceVi,
                masteryStage: stage,
                stageStreak: state.stageStreak
            )
        }

        return (inputs, snapshots)
    }

    private func pruneLearnQueue(removingCardId cardId: String, wasDeleted: Bool) {
        guard learnState.phase == .active else { return }
        if wasDeleted {
            learnState.promotedWords.removeAll { $0.cardId == cardId }
        }

        let trailingStart = learnState.currentIndex + 1
        if trailingStart < learnState.queue.count {
            var keptTrailing: [LearnQueueEntry] = []
            for entry in learnState.queue[trailingStart...] {
                if entry.cardId == cardId {
                    if !entry.isRetry {
                        learnState.totalInitialCards = max(0, learnState.totalInitialCards - 1)
                    }
                } else {
                    keptTrailing.append(entry)
                }
            }
            learnState.queue.replaceSubrange(trailingStart..., with: keptTrailing)
        }

        if learnState.queue.indices.contains(learnState.currentIndex),
           learnState.queue[learnState.currentIndex].cardId == cardId,
           learnState.outcome == nil {
            audio.stop()
            learnSessionGeneration += 1
            let removed = learnState.queue.remove(at: learnState.currentIndex)
            if !removed.isRetry {
                learnState.totalInitialCards = max(0, learnState.totalInitialCards - 1)
            }
            learnState.typedAnswer = ""
            learnState.hintsUsed = 0
            learnState.grammarRetryUsed = false
            learnState.grammarRetryPrompt = nil
            learnState.applySentence = ""
            learnState.isEvaluatingApply = false
            learnState.applyError = nil
            learnState.commitError = nil
            learnState.frameHintRevealed = false
            learnState.outcome = nil

            if learnState.currentIndex >= learnState.queue.count {
                if learnState.totalInitialCards == 0 && learnState.currentIndex == 0 {
                    learnState.phase = .idle
                } else {
                    learnState.phase = .summary
                }
                refreshReviewQueue()
            } else if selectedTab == .review && reviewMode == .learn {
                autoPlayIfListening(learnState.queue[learnState.currentIndex], accent: learnState.accent)
            }
        }
    }

    private func autoPlayIfListening(_ entry: LearnQueueEntry, accent: NuanceAccent) {
        guard entry.effectiveType.isListening, !learnState.audioMutedForSession else { return }
        let text = entry.item.audioText ?? entry.item.sentenceEn
        guard !text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return }
        let audioUrl = entry.item.audioUrl
        let audioKey = entry.item.audioKey
        Task { [weak self] in
            guard let self else { return }
            await self.playAudio(text, accent: accent, cardId: nil, audioUrl: audioUrl, audioKey: audioKey)
        }
    }

    func selectListenOption(_ optionId: String) {
        guard let entry = learnState.currentEntry,
              learnState.outcome == nil,
              entry.effectiveType == .listenChoice else { return }
        learnState.commitError = nil
        let isCorrect = optionId == entry.item.correctOptionId
        let rating = TypingEvaluator.autoGrade(
            exerciseType: entry.effectiveType,
            isCorrect: isCorrect,
            hintsUsed: learnState.hintsUsed,
            neededGrammarRetry: learnState.grammarRetryUsed
        )
        finalizeLearnEntry(
            entry: entry,
            isCorrect: isCorrect,
            rating: rating,
            selectedOptionId: optionId,
            userInput: nil,
            applyFeedback: nil
        )
    }

    func requestLearnHint() {
        guard learnState.outcome == nil else { return }
        learnState.hintsUsed = min(4, learnState.hintsUsed + 1)
    }

    func updateLearnTypedAnswer(_ value: String) {
        learnState.typedAnswer = value
        learnState.grammarRetryPrompt = nil
        learnState.commitError = nil
    }

    func submitLearnTypedAnswer() {
        guard let entry = learnState.currentEntry, learnState.outcome == nil else { return }
        let typed = learnState.typedAnswer.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !typed.isEmpty else { return }

        let result = TypingEvaluator.check(
            userInput: typed,
            expectedAnswer: entry.item.expectedAnswer,
            acceptedAnswers: entry.item.acceptedAnswers,
            baseTerm: entry.term
        )

        switch result {
        case .needsInflection:
            if !learnState.grammarRetryUsed {
                let hint = entry.item.grammarHintVi.trimmingCharacters(in: .whitespacesAndNewlines)
                let resolvedHint = hint.isEmpty
                    ? "Hãy kiểm tra lại thì, số nhiều hoặc dạng từ trong câu."
                    : hint
                learnState.grammarRetryUsed = true
                learnState.grammarRetryPrompt = "Bạn gõ đúng từ gốc rồi! Nhưng cần chia đúng ngữ pháp: \(resolvedHint)"
            } else {
                finalizeLearnEntry(
                    entry: entry,
                    isCorrect: false,
                    rating: .again,
                    selectedOptionId: nil,
                    userInput: typed,
                    applyFeedback: nil
                )
            }
        case .exactMatch:
            let rating = TypingEvaluator.autoGrade(
                exerciseType: entry.effectiveType,
                isCorrect: true,
                hintsUsed: learnState.hintsUsed,
                neededGrammarRetry: learnState.grammarRetryUsed
            )
            finalizeLearnEntry(
                entry: entry,
                isCorrect: true,
                rating: rating,
                selectedOptionId: nil,
                userInput: typed,
                applyFeedback: nil
            )
        case .incorrect:
            finalizeLearnEntry(
                entry: entry,
                isCorrect: false,
                rating: .again,
                selectedOptionId: nil,
                userInput: typed,
                applyFeedback: nil
            )
        }
    }

    func giveUpLearnTypedAnswer() {
        guard let entry = learnState.currentEntry, learnState.outcome == nil else { return }
        learnState.commitError = nil
        let trimmed = learnState.typedAnswer.trimmingCharacters(in: .whitespacesAndNewlines)
        finalizeLearnEntry(
            entry: entry,
            isCorrect: false,
            rating: .again,
            selectedOptionId: nil,
            userInput: trimmed.isEmpty ? nil : trimmed,
            applyFeedback: nil
        )
    }

    func evaluateLearnApply() async {
        guard let entry = learnState.currentEntry, learnState.outcome == nil else { return }
        let sentence = learnState.applySentence.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !sentence.isEmpty, !learnState.isEvaluatingApply else { return }

        let sessionGen = learnSessionGeneration
        let entryIndex = learnState.currentIndex
        learnState.isEvaluatingApply = true
        learnState.applyError = nil
        defer {
            if learnSessionGeneration == sessionGen && learnState.currentIndex == entryIndex {
                learnState.isEvaluatingApply = false
            }
        }

        do {
            let usedPeek = learnState.frameHintRevealed && entry.effectiveType == .blindFrameApply
            let response = try await apiClient.evaluateApply(
                ApplyEvaluateRequest(
                    cardId: entry.cardId,
                    term: entry.term,
                    contextPromptVi: entry.item.contextPromptVi,
                    userSentence: sentence,
                    register: entry.register,
                    registerLevel: entry.registerLevel,
                    nuanceVi: entry.nuanceVi,
                    cardType: entry.cardType,
                    exerciseType: entry.effectiveType
                )
            )
            guard learnSessionGeneration == sessionGen,
                  learnState.currentIndex == entryIndex,
                  learnState.outcome == nil else { return }

            let parsed = try ApplyFeedbackParser.parse(response: response, userSentence: sentence)
            let rating = TypingEvaluator.autoGrade(
                exerciseType: entry.effectiveType,
                isCorrect: response.score >= 5.0,
                applyScore: response.score,
                aiRecommendedRating: parsed.recommendedRating,
                usedFramePeek: usedPeek
            )
            finalizeLearnEntry(
                entry: entry,
                isCorrect: rating != .again,
                rating: rating,
                selectedOptionId: nil,
                userInput: sentence,
                applyFeedback: parsed
            )
        } catch {
            guard learnSessionGeneration == sessionGen,
                  learnState.currentIndex == entryIndex else { return }
            learnState.applyError = error.localizedDescription
        }
    }

    private func finalizeLearnEntry(
        entry: LearnQueueEntry,
        isCorrect: Bool,
        rating: FsrsRating,
        selectedOptionId: String?,
        userInput: String?,
        applyFeedback: ParsedApplyFeedback?
    ) {
        guard !isCommittingLearnOutcome,
              learnState.outcome == nil,
              learnState.currentEntry?.id == entry.id else { return }

        learnState.commitError = nil
        isCommittingLearnOutcome = true
        defer { isCommittingLearnOutcome = false }

        let mode: ReviewMode
        switch entry.effectiveType {
        case .contextualApply, .guidedFrameApply, .blindFrameApply: mode = .apply
        case .listenChoice: mode = .recall
        case .guidedCloze, .typingCloze, .listenType, .frameCloze: mode = .cloze
        }
        let usedFramePeek = learnState.frameHintRevealed && entry.effectiveType == .blindFrameApply

        if !entry.isRetry {
            let now = Date()
            let feedbackJSON = applyFeedback.flatMap { try? ApplyFeedbackParser.encode($0.response) }
            do {
                guard let committed = try LibraryStore.recordReviewOutcome(
                    cardId: entry.cardId,
                    rating: rating,
                    mode: mode,
                    exerciseType: entry.effectiveType.rawValue,
                    source: .learn,
                    applyScore: applyFeedback?.response.score,
                    userSentence: userInput,
                    feedbackJSON: feedbackJSON,
                    context: context,
                    now: now
                ) else {
                    pruneLearnQueue(removingCardId: entry.cardId, wasDeleted: true)
                    return
                }

                let nextIntervalLabel = FSRSScheduler.formatInterval(from: now, to: committed.updatedCard.dueAt)
                if rating == .again {
                    let retryEntry = LearnQueueEntry(
                        cardId: entry.cardId,
                        term: entry.term,
                        cardType: entry.cardType,
                        cueVi: entry.cueVi,
                        ipa: entry.ipa,
                        partOfSpeech: entry.partOfSpeech,
                        register: entry.register,
                        registerLevel: entry.registerLevel,
                        nuanceVi: entry.nuanceVi,
                        masteryStage: committed.transition.newStage,
                        stageStreak: committed.transition.newStreak,
                        item: entry.item,
                        effectiveType: TypingEvaluator.toRetryExerciseType(entry.effectiveType),
                        isRetry: true
                    )
                    learnState.queue.append(retryEntry)
                }
                if isCorrect && rating != .again {
                    learnState.firstTryCorrectCount += 1
                }
                if committed.transition.promoted {
                    learnState.promotedWords.removeAll { $0.cardId == entry.cardId }
                    learnState.promotedWords.append(
                        PromotedWordSummary(
                            cardId: entry.cardId,
                            term: entry.term,
                            newStage: committed.transition.newStage
                        )
                    )
                }
                learnState.grammarRetryPrompt = nil
                learnState.outcome = LearnAnswerOutcome(
                    isCorrect: isCorrect,
                    selectedOptionId: selectedOptionId,
                    userInput: userInput,
                    applyFeedback: applyFeedback,
                    rating: rating,
                    nextIntervalLabel: nextIntervalLabel,
                    transition: committed.transition,
                    isRetry: false,
                    usedFramePeek: usedFramePeek
                )

                refreshReviewQueue()
                Task { await refreshReminder() }
                Task { await syncIfPossible() }
            } catch {
                syncMessage = error.localizedDescription
                learnState.commitError = error.localizedDescription
            }
        } else {
            if !isCorrect {
                learnState.queue.append(
                    LearnQueueEntry(
                        cardId: entry.cardId,
                        term: entry.term,
                        cardType: entry.cardType,
                        cueVi: entry.cueVi,
                        ipa: entry.ipa,
                        partOfSpeech: entry.partOfSpeech,
                        register: entry.register,
                        registerLevel: entry.registerLevel,
                        nuanceVi: entry.nuanceVi,
                        masteryStage: entry.masteryStage,
                        stageStreak: entry.stageStreak,
                        item: entry.item,
                        effectiveType: entry.cardType == .frame ? .frameCloze : .guidedCloze,
                        isRetry: true
                    )
                )
            }
            learnState.grammarRetryPrompt = nil
            learnState.outcome = LearnAnswerOutcome(
                isCorrect: isCorrect,
                selectedOptionId: selectedOptionId,
                userInput: userInput,
                applyFeedback: applyFeedback,
                rating: rating,
                nextIntervalLabel: "Đã ghi nhận ở lượt đầu",
                transition: nil,
                isRetry: true,
                usedFramePeek: usedFramePeek
            )
        }
    }

    func muteAudioForLearnSession() {
        audio.stop()
        learnState.commitError = nil
        let shouldResetCurrent = learnState.outcome == nil
            && (learnState.currentEntry?.effectiveType.isListening == true)
        for idx in learnState.queue.indices where idx >= learnState.currentIndex {
            if learnState.queue[idx].effectiveType.isListening {
                learnState.queue[idx].effectiveType = TypingEvaluator.toMutedExerciseType(learnState.queue[idx].effectiveType)
            }
        }
        learnState.audioMutedForSession = true
        if shouldResetCurrent {
            learnState.typedAnswer = ""
            learnState.hintsUsed = 0
            learnState.grammarRetryUsed = false
            learnState.grammarRetryPrompt = nil
        }
    }

    func unmuteAudioForLearnSession() {
        learnState.commitError = nil
        var restoredCurrentEntry: LearnQueueEntry?
        for idx in learnState.queue.indices {
            let canRestoreCurrent = idx == learnState.currentIndex && learnState.outcome == nil
            let shouldRestore = (idx > learnState.currentIndex || canRestoreCurrent)
                && !learnState.queue[idx].isRetry
                && learnState.queue[idx].item.exerciseType.isListening
            if shouldRestore && learnState.queue[idx].effectiveType != learnState.queue[idx].item.exerciseType {
                learnState.queue[idx].effectiveType = learnState.queue[idx].item.exerciseType
                if idx == learnState.currentIndex {
                    restoredCurrentEntry = learnState.queue[idx]
                }
            }
        }
        learnState.audioMutedForSession = false
        if let restoredCurrentEntry {
            learnState.typedAnswer = ""
            learnState.hintsUsed = 0
            learnState.grammarRetryUsed = false
            learnState.grammarRetryPrompt = nil
            if selectedTab == .review && reviewMode == .learn {
                autoPlayIfListening(restoredCurrentEntry, accent: learnState.accent)
            }
        }
    }

    func advanceLearnCard() {
        audio.stop()
        let nextIndex = learnState.currentIndex + 1
        learnState.outcome = nil
        learnState.typedAnswer = ""
        learnState.hintsUsed = 0
        learnState.grammarRetryUsed = false
        learnState.grammarRetryPrompt = nil
        learnState.applySentence = ""
        learnState.applyError = nil
        learnState.commitError = nil
        learnState.frameHintRevealed = false

        if nextIndex >= learnState.queue.count {
            learnState.phase = .summary
            refreshReviewQueue()
            return
        }

        learnState.currentIndex = nextIndex
        autoPlayIfListening(learnState.queue[nextIndex], accent: learnState.accent)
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

            let vocabCards = cards.filter { $0.kind == .vocab }
            let frameCards = cards.filter { $0.kind == .frame }
            let vocabIDs = Set(vocabCards.map(\.id))
            let frameIDs = Set(frameCards.map(\.id))
            writingTotalCardCount = frameCards.filter { $0.deletedAt == nil }.count

            let vocabQueueCards = vocabCards.compactMap { card -> ReviewQueueCard? in
                guard let state = stateByID[card.id] else { return nil }
                return ReviewQueueCard(
                    id: card.id,
                    dueAt: state.dueAt,
                    state: FsrsCardState(rawValue: state.state) ?? .new,
                    deletedAt: card.deletedAt
                )
            }
            let frameQueueCards = frameCards.compactMap { card -> ReviewQueueCard? in
                guard let state = stateByID[card.id] else { return nil }
                return ReviewQueueCard(
                    id: card.id,
                    dueAt: state.dueAt,
                    state: FsrsCardState(rawValue: state.state) ?? .new,
                    deletedAt: card.deletedAt
                )
            }

            let vocabSelection = DailyReviewQueue.select(
                cards: vocabQueueCards,
                logs: logs.filter { vocabIDs.contains($0.cardId) }.map { ReviewQueueLog(cardId: $0.cardId, reviewedAt: $0.reviewedAt) },
                dailyCap: settings.dailyCardCap,
                now: .now
            )
            let writingSelection = DailyReviewQueue.select(
                cards: frameQueueCards,
                logs: logs.filter { frameIDs.contains($0.cardId) }.map { ReviewQueueLog(cardId: $0.cardId, reviewedAt: $0.reviewedAt) },
                dailyCap: settings.dailyCardCap,
                now: .now
            )

            vocabReviewQueue = vocabSelection.cards
            vocabNextLearnBatch = vocabSelection.nextLearnBatch
            vocabReviewedTodayCount = vocabSelection.reviewedTodayCount

            writingReviewQueue = writingSelection.cards
            writingNextLearnBatch = writingSelection.nextLearnBatch
            writingReviewedTodayCount = writingSelection.reviewedTodayCount

            if reviewMode.isWritingTrack {
                reviewQueue = writingSelection.cards
                nextLearnBatch = writingSelection.nextLearnBatch
                remainingSlots = writingSelection.remainingSlots
                reviewedTodayCount = writingSelection.reviewedTodayCount
            } else {
                reviewQueue = vocabSelection.cards
                nextLearnBatch = vocabSelection.nextLearnBatch
                remainingSlots = vocabSelection.remainingSlots
                reviewedTodayCount = vocabSelection.reviewedTodayCount
            }
        } catch {
            reviewQueue = []
            nextLearnBatch = []
            vocabReviewQueue = []
            vocabNextLearnBatch = []
            writingReviewQueue = []
            writingNextLearnBatch = []
            writingTotalCardCount = 0
        }
    }

    func rate(
        cardId: String,
        rating: FsrsRating,
        mode: ReviewMode,
        exerciseType: String? = nil,
        source: ReviewSource? = nil,
        applyScore: Double? = nil,
        userSentence: String? = nil,
        feedbackJSON: String? = nil
    ) {
        do {
            try LibraryStore.applyReview(
                cardId: cardId,
                rating: rating,
                mode: mode,
                exerciseType: exerciseType,
                source: source,
                applyScore: applyScore,
                userSentence: userSentence,
                feedbackJSON: feedbackJSON,
                context: context
            )
            pruneLearnQueue(removingCardId: cardId, wasDeleted: false)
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
        let now = Date.now
        let cards = (try? context.fetch(FetchDescriptor<CardEntity>())) ?? []
        let states = (try? context.fetch(FetchDescriptor<FsrsStateEntity>())) ?? []
        let stateByID = Dictionary(
            states.map { ($0.cardId, $0) },
            uniquingKeysWith: { first, _ in first }
        )
        let notificationCards = cards.compactMap { card -> DueNotificationCard? in
            guard let state = stateByID[card.id] else { return nil }
            return DueNotificationCard(
                id: card.id,
                cardType: card.kind,
                dueAt: state.dueAt,
                state: FsrsCardState(rawValue: state.state) ?? .new,
                deletedAt: card.deletedAt
            )
        }
        let startOfToday = Calendar.current.startOfDay(for: now)
        let todayLogs = (try? context.fetch(
            FetchDescriptor<ReviewLogEntity>(predicate: #Predicate { $0.reviewedAt >= startOfToday })
        )) ?? []
        let queueLogs = todayLogs.map { ReviewQueueLog(cardId: $0.cardId, reviewedAt: $0.reviewedAt) }
        let decision = DueNotificationEvaluator.evaluate(
            cards: notificationCards,
            logs: queueLogs,
            dailyCap: settings.dailyCardCap,
            now: now,
            lastAlertAt: NotificationService.resolveLastDueAlertAt(now: now)
        )
        await NotificationService.scheduleDailyReminder(
            enabled: settings.reminderEnabled,
            hour: settings.reminderHour,
            minute: settings.reminderMinute,
            breakdown: decision.breakdown,
            dailyCap: settings.dailyCardCap
        )
        await NotificationService.scheduleDueThresholdReminder(
            enabled: settings.reminderEnabled,
            decision: decision,
            cards: notificationCards,
            logs: queueLogs,
            dailyCap: settings.dailyCardCap,
            now: now,
            isAppActive: NSApp.isActive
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
