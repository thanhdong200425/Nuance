import Foundation
import SwiftData

// MARK: - API DTOs (matching shared-spec/openapi.yaml)

enum NuanceAccent: String, Codable, Sendable {
    case us
    case uk
}

enum LookupMode: String, Codable, Sendable {
    case viConcept = "vi_concept"
    case viSituation = "vi_situation"
    case enExplain = "en_explain"
}

struct LookupRequest: Codable, Sendable {
    let query: String
    let preferredAccent: NuanceAccent
}

struct LookupCandidate: Codable, Sendable, Identifiable {
    var id: String { term }
    let term: String
    let ipa: String
    let partOfSpeech: String
    let register: String
    let nuanceVi: String
    let exampleEn: String
    let exampleVi: String
    let clozePrompt: String
    let cueVi: String
    let suggestedTags: [String]
}

struct SituationSentence: Codable, Sendable, Identifiable {
    var id: String { "\(tone)-\(sentenceEn)" }
    let tone: String
    let sentenceEn: String
    let sentenceVi: String
    let highlightedPhrases: [String]
}

struct LookupResponse: Codable, Sendable {
    let id: String
    let query: String
    let mode: LookupMode
    let candidates: [LookupCandidate]
    let situationSentences: [SituationSentence]?
    let comparisonNoteVi: String
    let createdAt: Date
}

struct ApplyEvaluateRequest: Codable, Sendable {
    let cardId: String?
    let term: String
    let contextPromptVi: String
    let userSentence: String
}

struct ApplyEvaluateResponse: Codable, Sendable {
    let score: Double
    let verdict: String
    let diffBefore: String
    let diffAfter: String
    let explanationVi: String
    let polishedEn: String
    let recommendedRating: Int
}

struct TtsRequest: Codable, Sendable {
    let text: String
    let accent: NuanceAccent
}

struct TtsResponse: Codable, Sendable {
    let audioKey: String
    let audioUrl: String
    let cached: Bool
    let contentType: String
}

struct CardRecord: Codable, Sendable {
    let id: String
    let term: String
    let ipa: String
    let partOfSpeech: String
    let register: String
    let nuanceVi: String
    let exampleEn: String
    let exampleVi: String
    let clozePrompt: String
    let cueVi: String
    let tags: [String]
    let audioUsKey: String?
    let audioUkKey: String?
    let sourceQuery: String?
    let createdAt: Date
    let updatedAt: Date
    let deletedAt: Date?
}

struct FsrsStateRecord: Codable, Sendable {
    let cardId: String
    let dueAt: Date
    let stability: Double
    let difficulty: Double
    let elapsedDays: Int
    let scheduledDays: Int
    let reps: Int
    let lapses: Int
    let state: Int
    let lastReviewAt: Date?
    let updatedAt: Date
}

struct ReviewLogRecord: Codable, Sendable {
    let id: String
    let cardId: String
    let mode: String
    let rating: Int
    let userSentence: String?
    let aiFeedbackJson: String?
    let reviewedAt: Date
}

struct SyncRequest: Codable, Sendable {
    let lastSyncAt: Date?
    let upsertedCards: [CardRecord]
    let upsertedFsrsStates: [FsrsStateRecord]
    let newReviewLogs: [ReviewLogRecord]
}

struct SyncResponse: Codable, Sendable {
    let serverTime: Date
    let cards: [CardRecord]
    let fsrsStates: [FsrsStateRecord]
    let reviewLogs: [ReviewLogRecord]
}

// MARK: - SwiftData Offline-First Models

@Model
final class CardEntity {
    @Attribute(.unique) var id: String
    var term: String
    var ipa: String
    var partOfSpeech: String
    var register: String
    var nuanceVi: String
    var exampleEn: String
    var exampleVi: String
    var clozePrompt: String
    var cueVi: String
    var tagsJson: String
    var audioUsKey: String?
    var audioUkKey: String?
    var sourceQuery: String?
    var createdAt: Date
    var updatedAt: Date
    var deletedAt: Date?
    var needsSync: Bool

    init(
        id: String = UUID().uuidString,
        term: String,
        ipa: String,
        partOfSpeech: String,
        register: String,
        nuanceVi: String,
        exampleEn: String,
        exampleVi: String,
        clozePrompt: String,
        cueVi: String,
        tagsJson: String = "[]",
        audioUsKey: String? = nil,
        audioUkKey: String? = nil,
        sourceQuery: String? = nil,
        createdAt: Date = .now,
        updatedAt: Date = .now,
        deletedAt: Date? = nil,
        needsSync: Bool = true
    ) {
        self.id = id
        self.term = term
        self.ipa = ipa
        self.partOfSpeech = partOfSpeech
        self.register = register
        self.nuanceVi = nuanceVi
        self.exampleEn = exampleEn
        self.exampleVi = exampleVi
        self.clozePrompt = clozePrompt
        self.cueVi = cueVi
        self.tagsJson = tagsJson
        self.audioUsKey = audioUsKey
        self.audioUkKey = audioUkKey
        self.sourceQuery = sourceQuery
        self.createdAt = createdAt
        self.updatedAt = updatedAt
        self.deletedAt = deletedAt
        self.needsSync = needsSync
    }
}

@Model
final class FsrsStateEntity {
    @Attribute(.unique) var cardId: String
    var dueAt: Date
    var stability: Double
    var difficulty: Double
    var elapsedDays: Int
    var scheduledDays: Int
    var reps: Int
    var lapses: Int
    var state: Int
    var lastReviewAt: Date?
    var updatedAt: Date
    var needsSync: Bool

    init(
        cardId: String,
        dueAt: Date = .now,
        stability: Double = 0,
        difficulty: Double = 0,
        elapsedDays: Int = 0,
        scheduledDays: Int = 0,
        reps: Int = 0,
        lapses: Int = 0,
        state: Int = 0,
        lastReviewAt: Date? = nil,
        updatedAt: Date = .now,
        needsSync: Bool = true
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
        self.needsSync = needsSync
    }
}

@Model
final class ReviewLogEntity {
    @Attribute(.unique) var id: String
    var cardId: String
    var mode: String
    var rating: Int
    var userSentence: String?
    var aiFeedbackJson: String?
    var reviewedAt: Date
    var synced: Bool

    init(
        id: String = UUID().uuidString,
        cardId: String,
        mode: String,
        rating: Int,
        userSentence: String? = nil,
        aiFeedbackJson: String? = nil,
        reviewedAt: Date = .now,
        synced: Bool = false
    ) {
        self.id = id
        self.cardId = cardId
        self.mode = mode
        self.rating = rating
        self.userSentence = userSentence
        self.aiFeedbackJson = aiFeedbackJson
        self.reviewedAt = reviewedAt
        self.synced = synced
    }
}
