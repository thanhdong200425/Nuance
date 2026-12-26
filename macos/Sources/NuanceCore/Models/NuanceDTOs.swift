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

public struct ApplyEvaluateRequest: Codable, Sendable, Equatable {
    public var cardId: String?
    public var term: String
    public var contextPromptVi: String
    public var userSentence: String

    public init(cardId: String?, term: String, contextPromptVi: String, userSentence: String) {
        self.cardId = cardId
        self.term = term
        self.contextPromptVi = contextPromptVi
        self.userSentence = userSentence
    }

    enum CodingKeys: String, CodingKey {
        case cardId, term, contextPromptVi, userSentence
    }

    public func encode(to encoder: Encoder) throws {
        var container = encoder.container(keyedBy: CodingKeys.self)
        try container.encodeIfPresent(cardId, forKey: .cardId)
        try container.encode(term, forKey: .term)
        try container.encode(contextPromptVi, forKey: .contextPromptVi)
        try container.encode(userSentence, forKey: .userSentence)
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
        updatedAt: Date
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
    }
}

public struct ReviewLogRecord: Codable, Sendable, Equatable {
    public var id: String
    public var cardId: String
    public var mode: String
    public var rating: Int
    public var userSentence: String?
    public var aiFeedbackJson: String?
    public var reviewedAt: Date

    public init(
        id: String,
        cardId: String,
        mode: String,
        rating: Int,
        userSentence: String? = nil,
        aiFeedbackJson: String? = nil,
        reviewedAt: Date
    ) {
        self.id = id
        self.cardId = cardId
        self.mode = mode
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
