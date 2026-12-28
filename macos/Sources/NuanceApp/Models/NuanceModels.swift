import Foundation
import NuanceCore
import SwiftData

@Model
final class CardEntity {
    @Attribute(.unique) var id: String
    var term: String
    var cardType: String = "vocab"
    var ipa: String
    var partOfSpeech: String
    var register: String
    /// 1...5, see `RegisterLevel`. Nil when the backend gave no level.
    var registerLevel: Int?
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
        cardType: String = CardType.vocab.rawValue,
        ipa: String,
        partOfSpeech: String,
        register: String,
        registerLevel: Int? = nil,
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
        self.cardType = cardType
        self.ipa = ipa
        self.partOfSpeech = partOfSpeech
        self.register = register
        self.registerLevel = registerLevel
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

    var kind: CardType {
        CardType.from(raw: cardType)
    }

    var tags: [String] {
        get { TagNormalizer.decode(tagsJson) }
        set { tagsJson = TagNormalizer.encode(newValue) }
    }

    func asRecord() -> CardRecord {
        CardRecord(
            id: id,
            term: term,
            cardType: kind,
            ipa: ipa,
            partOfSpeech: partOfSpeech,
            register: register,
            registerLevel: registerLevel,
            nuanceVi: nuanceVi,
            exampleEn: exampleEn,
            exampleVi: exampleVi,
            clozePrompt: clozePrompt,
            cueVi: cueVi,
            tags: tags,
            audioUsKey: audioUsKey,
            audioUkKey: audioUkKey,
            sourceQuery: sourceQuery,
            createdAt: createdAt,
            updatedAt: updatedAt,
            deletedAt: deletedAt
        )
    }

    func apply(_ record: CardRecord) {
        term = record.term
        cardType = record.cardType.rawValue
        ipa = record.ipa
        partOfSpeech = record.partOfSpeech
        register = record.register
        registerLevel = record.registerLevel
        nuanceVi = record.nuanceVi
        exampleEn = record.exampleEn
        exampleVi = record.exampleVi
        clozePrompt = record.clozePrompt
        cueVi = record.cueVi
        tags = record.tags
        audioUsKey = record.audioUsKey
        audioUkKey = record.audioUkKey
        sourceQuery = record.sourceQuery
        createdAt = record.createdAt
        updatedAt = record.updatedAt
        deletedAt = record.deletedAt
        needsSync = false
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
    var masteryStage: String = "passive"
    var stageStreak: Int = 0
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
        masteryStage: String = MasteryStage.passive.rawValue,
        stageStreak: Int = 0,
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
        self.masteryStage = masteryStage
        self.stageStreak = stageStreak
        self.needsSync = needsSync
    }

    var stage: MasteryStage {
        MasteryStage.from(raw: masteryStage)
    }

    var fsrsCard: FsrsCard {
        get {
            FsrsCard(
                dueAt: dueAt,
                stability: stability,
                difficulty: difficulty,
                elapsedDays: elapsedDays,
                scheduledDays: scheduledDays,
                reps: reps,
                lapses: lapses,
                state: FsrsCardState(rawValue: state) ?? .new,
                lastReviewAt: lastReviewAt
            )
        }
        set {
            dueAt = newValue.dueAt
            stability = newValue.stability
            difficulty = newValue.difficulty
            elapsedDays = newValue.elapsedDays
            scheduledDays = newValue.scheduledDays
            reps = newValue.reps
            lapses = newValue.lapses
            state = newValue.state.rawValue
            lastReviewAt = newValue.lastReviewAt
        }
    }

    func asRecord() -> FsrsStateRecord {
        FsrsStateRecord(
            cardId: cardId,
            dueAt: dueAt,
            stability: stability,
            difficulty: difficulty,
            elapsedDays: elapsedDays,
            scheduledDays: scheduledDays,
            reps: reps,
            lapses: lapses,
            state: state,
            lastReviewAt: lastReviewAt,
            updatedAt: updatedAt,
            masteryStage: stage.rawValue,
            stageStreak: max(0, stageStreak)
        )
    }

    func apply(_ record: FsrsStateRecord) {
        dueAt = record.dueAt
        stability = record.stability
        difficulty = record.difficulty
        elapsedDays = record.elapsedDays
        scheduledDays = record.scheduledDays
        reps = record.reps
        lapses = record.lapses
        state = record.state
        lastReviewAt = record.lastReviewAt
        updatedAt = record.updatedAt
        masteryStage = MasteryStage.from(raw: record.masteryStage).rawValue
        stageStreak = max(0, record.stageStreak)
        needsSync = false
    }
}

@Model
final class ReviewLogEntity {
    @Attribute(.unique) var id: String
    var cardId: String
    var mode: String
    var exerciseType: String?
    var rating: Int
    var userSentence: String?
    var aiFeedbackJson: String?
    var reviewedAt: Date
    var synced: Bool

    init(
        id: String = UUID().uuidString,
        cardId: String,
        mode: String,
        exerciseType: String? = nil,
        rating: Int,
        userSentence: String? = nil,
        aiFeedbackJson: String? = nil,
        reviewedAt: Date = .now,
        synced: Bool = false
    ) {
        self.id = id
        self.cardId = cardId
        self.mode = mode
        self.exerciseType = exerciseType
        self.rating = rating
        self.userSentence = userSentence
        self.aiFeedbackJson = aiFeedbackJson
        self.reviewedAt = reviewedAt
        self.synced = synced
    }

    func asRecord() -> ReviewLogRecord {
        ReviewLogRecord(
            id: id,
            cardId: cardId,
            mode: mode,
            exerciseType: exerciseType,
            rating: rating,
            userSentence: userSentence,
            aiFeedbackJson: aiFeedbackJson,
            reviewedAt: reviewedAt
        )
    }
}

@Model
final class SyncStateEntity {
    @Attribute(.unique) var id: String
    var lastSyncAt: Date?
    var masteryBackfilled: Bool = false

    init(id: String = "default", lastSyncAt: Date? = nil, masteryBackfilled: Bool = false) {
        self.id = id
        self.lastSyncAt = lastSyncAt
        self.masteryBackfilled = masteryBackfilled
    }
}
