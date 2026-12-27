import Foundation

public enum NuanceAccent: String, Codable, Sendable, CaseIterable {
    case us
    case uk
}

public enum LookupMode: String, Codable, Sendable {
    case viConcept = "vi_concept"
    case viSituation = "vi_situation"
    case enExplain = "en_explain"
}

public enum ReviewMode: String, Codable, Sendable {
    case recall
    case cloze
    case apply
}

public struct LookupRequest: Codable, Sendable, Equatable {
    public var query: String
    public var preferredAccent: NuanceAccent

    public init(query: String, preferredAccent: NuanceAccent = .us) {
        self.query = query
        self.preferredAccent = preferredAccent
    }
}

public struct LookupCandidate: Codable, Sendable, Equatable, Identifiable {
    public var id: String { term }
    public var term: String
    public var ipa: String
    public var partOfSpeech: String
    public var register: String
    public var registerLevel: Int?
    public var nuanceVi: String
    public var exampleEn: String
    public var exampleVi: String
    public var clozePrompt: String
    public var cueVi: String
    public var suggestedTags: [String]

    public init(
        term: String,
        ipa: String,
        partOfSpeech: String,
        register: String,
        registerLevel: Int? = nil,
        nuanceVi: String,
        exampleEn: String,
        exampleVi: String,
        clozePrompt: String,
        cueVi: String,
        suggestedTags: [String]
    ) {
        self.term = term
        self.ipa = ipa
        self.partOfSpeech = partOfSpeech
        self.register = register
        self.registerLevel = registerLevel
        self.nuanceVi = nuanceVi
        self.exampleEn = exampleEn
        self.exampleVi = exampleVi
        self.clozePrompt = clozePrompt
        self.cueVi = cueVi
        self.suggestedTags = suggestedTags
    }
}

public struct SituationSentence: Codable, Sendable, Equatable, Identifiable {
    public var id: String { "\(tone)-\(sentenceEn)" }
    public var tone: String
    public var sentenceEn: String
    public var sentenceVi: String
    public var highlightedPhrases: [String]

    public init(tone: String, sentenceEn: String, sentenceVi: String, highlightedPhrases: [String]) {
        self.tone = tone
        self.sentenceEn = sentenceEn
        self.sentenceVi = sentenceVi
        self.highlightedPhrases = highlightedPhrases
    }
}

public struct LookupResponse: Codable, Sendable, Equatable {
    public var id: String
    public var query: String
    public var mode: LookupMode
    public var candidates: [LookupCandidate]
    public var situationSentences: [SituationSentence]?
    public var comparisonNoteVi: String
    public var createdAt: Date

    public init(
        id: String,
        query: String,
        mode: LookupMode,
        candidates: [LookupCandidate],
        situationSentences: [SituationSentence]?,
        comparisonNoteVi: String,
        createdAt: Date
    ) {
        self.id = id
        self.query = query
        self.mode = mode
        self.candidates = candidates
        self.situationSentences = situationSentences
        self.comparisonNoteVi = comparisonNoteVi
        self.createdAt = createdAt
    }
}

public enum MasteryStage: String, Codable, Sendable, CaseIterable, Equatable, Hashable {
    case passive
    case prompted
    case active

    public var labelVi: String {
        switch self {
        case .passive: return "Thụ động"
        case .prompted: return "Gợi nhớ"
        case .active: return "Chủ động"
        }
    }

    public var rank: Int {
        switch self {
        case .passive: return 0
        case .prompted: return 1
        case .active: return 2
        }
    }

    public static func from(raw: String?) -> MasteryStage {
        guard let normalized = raw?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased(),
              let stage = MasteryStage(rawValue: normalized)
        else {
            return .passive
        }
        return stage
    }
}

public enum LearnExerciseType: String, Codable, Sendable, CaseIterable, Equatable, Hashable {
    case listenChoice = "listen_choice"
    case guidedCloze = "guided_cloze"
    case typingCloze = "typing_cloze"
    case listenType = "listen_type"
    case contextualApply = "contextual_apply"

    public var isListening: Bool {
        self == .listenChoice || self == .listenType
    }

    public var badgeLabelVi: String {
        switch self {
        case .listenChoice: return "Nghe & chọn"
        case .guidedCloze: return "Điền có gợi ý"
        case .typingCloze: return "Gõ cụm từ"
        case .listenType: return "Nghe & gõ"
        case .contextualApply: return "Đặt câu tình huống"
        }
    }
}

public struct ApplyEvaluateRequest: Codable, Sendable, Equatable {
    public var cardId: String?
    public var term: String
    public var contextPromptVi: String
    public var userSentence: String
    public var register: String?
    public var registerLevel: Int?
    public var nuanceVi: String?

    public init(
        cardId: String?,
        term: String,
        contextPromptVi: String,
        userSentence: String,
        register: String? = nil,
        registerLevel: Int? = nil,
        nuanceVi: String? = nil
    ) {
        self.cardId = cardId
        self.term = term
        self.contextPromptVi = contextPromptVi
        self.userSentence = userSentence
        self.register = register
        self.registerLevel = registerLevel
        self.nuanceVi = nuanceVi
    }

    enum CodingKeys: String, CodingKey {
        case cardId, term, contextPromptVi, userSentence, register, registerLevel, nuanceVi
    }

    public func encode(to encoder: Encoder) throws {
        var container = encoder.container(keyedBy: CodingKeys.self)
        try container.encodeIfPresent(cardId, forKey: .cardId)
        try container.encode(term, forKey: .term)
        try container.encode(contextPromptVi, forKey: .contextPromptVi)
        try container.encode(userSentence, forKey: .userSentence)
        try container.encodeIfPresent(register, forKey: .register)
        try container.encodeIfPresent(registerLevel, forKey: .registerLevel)
        try container.encodeIfPresent(nuanceVi, forKey: .nuanceVi)
    }
}

public struct ApplyEvaluateResponse: Codable, Sendable, Equatable {
    public var score: Double
    public var verdict: String
    public var diffBefore: String
    public var diffAfter: String
    public var explanationVi: String
    public var polishedEn: String
    public var recommendedRating: Int

    public init(
        score: Double,
        verdict: String,
        diffBefore: String,
        diffAfter: String,
        explanationVi: String,
        polishedEn: String,
        recommendedRating: Int
    ) {
        self.score = score
        self.verdict = verdict
        self.diffBefore = diffBefore
        self.diffAfter = diffAfter
        self.explanationVi = explanationVi
        self.polishedEn = polishedEn
        self.recommendedRating = recommendedRating
    }
}

public struct LearnSessionCardInput: Codable, Sendable, Equatable {
    public var cardId: String
    public var term: String
    public var partOfSpeech: String
    public var register: String
    public var registerLevel: Int?
    public var nuanceVi: String
    public var exampleEn: String
    public var cueVi: String
    public var masteryStage: MasteryStage
    public var stageStreak: Int

    public init(
        cardId: String,
        term: String,
        partOfSpeech: String = "",
        register: String = "",
        registerLevel: Int? = nil,
        nuanceVi: String,
        exampleEn: String = "",
        cueVi: String = "",
        masteryStage: MasteryStage = .passive,
        stageStreak: Int = 0
    ) {
        self.cardId = cardId
        self.term = term
        self.partOfSpeech = partOfSpeech
        self.register = register
        self.registerLevel = registerLevel
        self.nuanceVi = nuanceVi
        self.exampleEn = exampleEn
        self.cueVi = cueVi
        self.masteryStage = masteryStage
        self.stageStreak = stageStreak
    }
}

public struct LearnSessionRequest: Codable, Sendable, Equatable {
    public var cards: [LearnSessionCardInput]
    public var preferredAccent: NuanceAccent
    public var audioEnabled: Bool

    public init(
        cards: [LearnSessionCardInput],
        preferredAccent: NuanceAccent = .us,
        audioEnabled: Bool = true
    ) {
        self.cards = cards
        self.preferredAccent = preferredAccent
        self.audioEnabled = audioEnabled
    }
}

public struct LearnExerciseOption: Codable, Sendable, Equatable, Identifiable {
    public var id: String
    public var labelVi: String
    public var nuanceNoteVi: String

    public init(id: String, labelVi: String, nuanceNoteVi: String = "") {
        self.id = id
        self.labelVi = labelVi
        self.nuanceNoteVi = nuanceNoteVi
    }

    enum CodingKeys: String, CodingKey {
        case id, labelVi, nuanceNoteVi
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decode(String.self, forKey: .id)
        labelVi = try container.decode(String.self, forKey: .labelVi)
        nuanceNoteVi = try container.decodeIfPresent(String.self, forKey: .nuanceNoteVi) ?? ""
    }
}

public struct LearnExerciseItem: Codable, Sendable, Equatable {
    public var cardId: String
    public var exerciseType: LearnExerciseType
    public var sentenceEn: String
    public var blankedSentenceEn: String
    public var sentenceVi: String
    public var expectedAnswer: String
    public var acceptedAnswers: [String]
    public var contextPromptVi: String
    public var grammarHintVi: String
    public var explanationVi: String
    public var options: [LearnExerciseOption]?
    public var correctOptionId: String?
    public var audioText: String?
    public var audioKey: String?
    public var audioUrl: String?

    public init(
        cardId: String,
        exerciseType: LearnExerciseType,
        sentenceEn: String,
        blankedSentenceEn: String,
        sentenceVi: String,
        expectedAnswer: String,
        acceptedAnswers: [String] = [],
        contextPromptVi: String,
        grammarHintVi: String = "",
        explanationVi: String,
        options: [LearnExerciseOption]? = nil,
        correctOptionId: String? = nil,
        audioText: String? = nil,
        audioKey: String? = nil,
        audioUrl: String? = nil
    ) {
        self.cardId = cardId
        self.exerciseType = exerciseType
        self.sentenceEn = sentenceEn
        self.blankedSentenceEn = blankedSentenceEn
        self.sentenceVi = sentenceVi
        self.expectedAnswer = expectedAnswer
        self.acceptedAnswers = acceptedAnswers
        self.contextPromptVi = contextPromptVi
        self.grammarHintVi = grammarHintVi
        self.explanationVi = explanationVi
        self.options = options
        self.correctOptionId = correctOptionId
        self.audioText = audioText
        self.audioKey = audioKey
        self.audioUrl = audioUrl
    }

    enum CodingKeys: String, CodingKey {
        case cardId
        case exerciseType
        case sentenceEn
        case blankedSentenceEn
        case sentenceVi
        case expectedAnswer
        case acceptedAnswers
        case contextPromptVi
        case grammarHintVi
        case explanationVi
        case options
        case correctOptionId
        case audioText
        case audioKey
        case audioUrl
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        cardId = try container.decode(String.self, forKey: .cardId)
        exerciseType = try container.decode(LearnExerciseType.self, forKey: .exerciseType)
        sentenceEn = try container.decode(String.self, forKey: .sentenceEn)
        blankedSentenceEn = try container.decode(String.self, forKey: .blankedSentenceEn)
        sentenceVi = try container.decode(String.self, forKey: .sentenceVi)
        expectedAnswer = try container.decode(String.self, forKey: .expectedAnswer)
        acceptedAnswers = try container.decodeIfPresent([String].self, forKey: .acceptedAnswers) ?? []
        contextPromptVi = try container.decode(String.self, forKey: .contextPromptVi)
        grammarHintVi = try container.decodeIfPresent(String.self, forKey: .grammarHintVi) ?? ""
        explanationVi = try container.decode(String.self, forKey: .explanationVi)
        options = try container.decodeIfPresent([LearnExerciseOption].self, forKey: .options)
        correctOptionId = try container.decodeIfPresent(String.self, forKey: .correctOptionId)
        audioText = try container.decodeIfPresent(String.self, forKey: .audioText)
        audioKey = try container.decodeIfPresent(String.self, forKey: .audioKey)
        audioUrl = try container.decodeIfPresent(String.self, forKey: .audioUrl)
    }
}

public struct LearnSessionResponse: Codable, Sendable, Equatable {
    public var sessionId: String
    public var accent: NuanceAccent
    public var items: [LearnExerciseItem]
    public var createdAt: Date

    public init(sessionId: String, accent: NuanceAccent, items: [LearnExerciseItem], createdAt: Date) {
        self.sessionId = sessionId
        self.accent = accent
        self.items = items
        self.createdAt = createdAt
    }
}

public struct TtsRequest: Codable, Sendable, Equatable {
    public var text: String
    public var accent: NuanceAccent

    public init(text: String, accent: NuanceAccent = .us) {
        self.text = text
        self.accent = accent
    }
}

public struct TtsResponse: Codable, Sendable, Equatable {
    public var audioKey: String
    public var audioUrl: String
    public var cached: Bool
    public var contentType: String

    public init(audioKey: String, audioUrl: String, cached: Bool, contentType: String) {
        self.audioKey = audioKey
        self.audioUrl = audioUrl
        self.cached = cached
        self.contentType = contentType
    }
}

public struct CardRecord: Codable, Sendable, Equatable {
    public var id: String
    public var term: String
    public var ipa: String
    public var partOfSpeech: String
    public var register: String
    public var registerLevel: Int?
    public var nuanceVi: String
    public var exampleEn: String
    public var exampleVi: String
    public var clozePrompt: String
    public var cueVi: String
    public var tags: [String]
    public var audioUsKey: String?
    public var audioUkKey: String?
    public var sourceQuery: String?
    public var createdAt: Date
    public var updatedAt: Date
    public var deletedAt: Date?

    public init(
        id: String,
        term: String,
        ipa: String,
        partOfSpeech: String,
        register: String,
        registerLevel: Int? = nil,
        nuanceVi: String,
        exampleEn: String,
        exampleVi: String,
        clozePrompt: String,
        cueVi: String,
        tags: [String],
        audioUsKey: String? = nil,
        audioUkKey: String? = nil,
        sourceQuery: String? = nil,
        createdAt: Date,
        updatedAt: Date,
        deletedAt: Date? = nil
    ) {
        self.id = id
        self.term = term
        self.ipa = ipa
        self.partOfSpeech = partOfSpeech
        self.register = register
        self.registerLevel = registerLevel
        self.nuanceVi = nuanceVi
        self.exampleEn = exampleEn
        self.exampleVi = exampleVi
        self.clozePrompt = clozePrompt
        self.cueVi = cueVi
        self.tags = tags
        self.audioUsKey = audioUsKey
        self.audioUkKey = audioUkKey
        self.sourceQuery = sourceQuery
        self.createdAt = createdAt
        self.updatedAt = updatedAt
        self.deletedAt = deletedAt
    }
}

public struct FsrsStateRecord: Codable, Sendable, Equatable {
    public var cardId: String
    public var dueAt: Date
    public var stability: Double
    public var difficulty: Double
    public var elapsedDays: Int
    public var scheduledDays: Int
    public var reps: Int
    public var lapses: Int
    public var state: Int
    public var lastReviewAt: Date?
    public var updatedAt: Date
    public var masteryStage: String
    public var stageStreak: Int

    public init(
        cardId: String,
        dueAt: Date,
        stability: Double,
        difficulty: Double,
        elapsedDays: Int,
        scheduledDays: Int,
        reps: Int,
        lapses: Int,
        state: Int,
        lastReviewAt: Date?,
        updatedAt: Date,
        masteryStage: String = MasteryStage.passive.rawValue,
        stageStreak: Int = 0
    ) {
        self.cardId = cardId
        self.dueAt = dueAt
        self.stability = stability
        self.difficulty = difficulty
        self.elapsedDays = elapsedDays
        self.scheduledDays = scheduledDays
        self.reps = reps
        self.lapses = lapses
        self.state = state
        self.lastReviewAt = lastReviewAt
        self.updatedAt = updatedAt
        self.masteryStage = masteryStage
        self.stageStreak = stageStreak
    }

    enum CodingKeys: String, CodingKey {
        case cardId
        case dueAt
        case stability
        case difficulty
        case elapsedDays
        case scheduledDays
        case reps
        case lapses
        case state
        case lastReviewAt
        case updatedAt
        case masteryStage
        case stageStreak
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        cardId = try container.decode(String.self, forKey: .cardId)
        dueAt = try container.decode(Date.self, forKey: .dueAt)
        stability = try container.decode(Double.self, forKey: .stability)
        difficulty = try container.decode(Double.self, forKey: .difficulty)
        elapsedDays = try container.decode(Int.self, forKey: .elapsedDays)
        scheduledDays = try container.decode(Int.self, forKey: .scheduledDays)
        reps = try container.decode(Int.self, forKey: .reps)
        lapses = try container.decode(Int.self, forKey: .lapses)
        state = try container.decode(Int.self, forKey: .state)
        lastReviewAt = try container.decodeIfPresent(Date.self, forKey: .lastReviewAt)
        updatedAt = try container.decode(Date.self, forKey: .updatedAt)
        masteryStage = try container.decodeIfPresent(String.self, forKey: .masteryStage) ?? MasteryStage.passive.rawValue
        stageStreak = try container.decodeIfPresent(Int.self, forKey: .stageStreak) ?? 0
    }
}

public struct ReviewLogRecord: Codable, Sendable, Equatable {
    public var id: String
    public var cardId: String
    public var mode: String
    public var exerciseType: String?
    public var rating: Int
    public var userSentence: String?
    public var aiFeedbackJson: String?
    public var reviewedAt: Date

    public init(
        id: String,
        cardId: String,
        mode: String,
        exerciseType: String? = nil,
        rating: Int,
        userSentence: String? = nil,
        aiFeedbackJson: String? = nil,
        reviewedAt: Date
    ) {
        self.id = id
        self.cardId = cardId
        self.mode = mode
        self.exerciseType = exerciseType
        self.rating = rating
        self.userSentence = userSentence
        self.aiFeedbackJson = aiFeedbackJson
        self.reviewedAt = reviewedAt
    }
}

public struct SyncRequest: Codable, Sendable, Equatable {
    public var lastSyncAt: Date?
    public var upsertedCards: [CardRecord]
    public var upsertedFsrsStates: [FsrsStateRecord]
    public var newReviewLogs: [ReviewLogRecord]

    public init(
        lastSyncAt: Date?,
        upsertedCards: [CardRecord],
        upsertedFsrsStates: [FsrsStateRecord],
        newReviewLogs: [ReviewLogRecord]
    ) {
        self.lastSyncAt = lastSyncAt
        self.upsertedCards = upsertedCards
        self.upsertedFsrsStates = upsertedFsrsStates
        self.newReviewLogs = newReviewLogs
    }
}

public struct SyncResponse: Codable, Sendable, Equatable {
    public var serverTime: Date
    public var cards: [CardRecord]
    public var fsrsStates: [FsrsStateRecord]
    public var reviewLogs: [ReviewLogRecord]

    public init(
        serverTime: Date,
        cards: [CardRecord],
        fsrsStates: [FsrsStateRecord],
        reviewLogs: [ReviewLogRecord]
    ) {
        self.serverTime = serverTime
        self.cards = cards
        self.fsrsStates = fsrsStates
        self.reviewLogs = reviewLogs
    }
}

public struct HealthResponse: Codable, Sendable, Equatable {
    public var status: String
    public var service: String
    public var aiProvider: String
    public var applyAiProvider: String
    public var ttsProvider: String
    public var timestamp: Date
}

public struct ApiErrorBody: Codable, Sendable, Equatable {
    public var error: String
    public var message: String
}
