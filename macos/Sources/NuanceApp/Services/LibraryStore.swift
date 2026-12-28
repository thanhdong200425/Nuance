import Foundation
import NuanceCore
import SwiftData

struct CommittedReview: Sendable {
    var cardId: String
    var preReviewCard: FsrsCard
    var preReviewStage: MasteryStage
    var preReviewStreak: Int
    var updatedCard: FsrsCard
    var transition: MasteryTransition
    var logId: String
    var reviewedAt: Date
}

@MainActor
enum LibraryStore {
    static func saveCandidate(
        _ candidate: LookupCandidate,
        sourceQuery: String?,
        context: ModelContext
    ) throws -> CardEntity {
        if let existing = try findActiveCard(term: candidate.term, context: context) {
            return existing
        }

        let now = Date()
        let card = CardEntity(
            term: candidate.term,
            cardType: CardType.vocab.rawValue,
            ipa: candidate.ipa,
            partOfSpeech: candidate.partOfSpeech,
            register: candidate.register,
            registerLevel: candidate.registerLevel,
            nuanceVi: candidate.nuanceVi,
            exampleEn: candidate.exampleEn,
            exampleVi: candidate.exampleVi,
            clozePrompt: candidate.clozePrompt,
            cueVi: candidate.cueVi,
            tagsJson: TagNormalizer.encode(candidate.suggestedTags),
            sourceQuery: sourceQuery,
            createdAt: now,
            updatedAt: now,
            needsSync: true
        )
        let fsrs = FsrsStateEntity(cardId: card.id, dueAt: now, updatedAt: now, needsSync: true)
        context.insert(card)
        context.insert(fsrs)
        try context.save()
        return card
    }

    static func saveFrame(
        _ frame: ExtractedFrame,
        sourceQuery: String?,
        context: ModelContext
    ) throws -> CardEntity {
        let trimmedFrame = frame.frame.trimmingCharacters(in: .whitespacesAndNewlines)
        if let existing = try findActiveCard(term: trimmedFrame, context: context) {
            return existing
        }

        var tags = frame.suggestedTags
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines).trimmingCharacters(in: CharacterSet(charactersIn: "#")) }
            .filter { !$0.isEmpty }
        if !tags.contains(where: { $0.caseInsensitiveCompare("Writing") == .orderedSame }) {
            tags.insert("Writing", at: 0)
        }

        let trimmedExample = frame.exampleEn.trimmingCharacters(in: .whitespacesAndNewlines)
        let trimmedCloze = frame.clozePrompt.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedCloze = trimmedCloze.isEmpty ? trimmedExample : trimmedCloze
        let now = Date()
        let card = CardEntity(
            term: trimmedFrame,
            cardType: CardType.frame.rawValue,
            ipa: "",
            partOfSpeech: frame.category.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                ? "Writing"
                : frame.category.trimmingCharacters(in: .whitespacesAndNewlines),
            register: frame.register.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                ? "Học thuật / Writing"
                : frame.register.trimmingCharacters(in: .whitespacesAndNewlines),
            registerLevel: frame.registerLevel ?? 5,
            nuanceVi: frame.nuanceVi.trimmingCharacters(in: .whitespacesAndNewlines),
            exampleEn: trimmedExample.isEmpty ? trimmedFrame : trimmedExample,
            exampleVi: frame.exampleVi.trimmingCharacters(in: .whitespacesAndNewlines),
            clozePrompt: resolvedCloze.isEmpty ? trimmedFrame : resolvedCloze,
            cueVi: frame.functionVi.trimmingCharacters(in: .whitespacesAndNewlines),
            tagsJson: TagNormalizer.encode(tags),
            sourceQuery: sourceQuery?.trimmingCharacters(in: .whitespacesAndNewlines),
            createdAt: now,
            updatedAt: now,
            needsSync: true
        )
        let fsrs = FsrsStateEntity(cardId: card.id, dueAt: now, updatedAt: now, needsSync: true)
        context.insert(card)
        context.insert(fsrs)
        try context.save()
        return card
    }

    static func softDelete(_ card: CardEntity, context: ModelContext) throws {
        let now = Date()
        card.deletedAt = now
        card.updatedAt = now
        card.needsSync = true
        try context.save()
    }

    static func findActiveCard(term: String, context: ModelContext) throws -> CardEntity? {
        let descriptor = FetchDescriptor<CardEntity>()
        let cards = try context.fetch(descriptor)
        return cards.first {
            $0.deletedAt == nil && isSameTerm($0.term, term)
        }
    }

    static func isSameTerm(_ lhs: String, _ rhs: String) -> Bool {
        termKey(lhs) == termKey(rhs)
    }

    static func termKey(_ term: String) -> String {
        term.folding(options: [.caseInsensitive, .diacriticInsensitive], locale: nil)
    }

    static func card(id: String, context: ModelContext) throws -> CardEntity? {
        let descriptor = FetchDescriptor<CardEntity>(predicate: #Predicate { $0.id == id })
        return try context.fetch(descriptor).first
    }

    static func fsrs(cardId: String, context: ModelContext) throws -> FsrsStateEntity? {
        let descriptor = FetchDescriptor<FsrsStateEntity>(predicate: #Predicate { $0.cardId == cardId })
        return try context.fetch(descriptor).first
    }

    @discardableResult
    static func recordReviewOutcome(
        cardId: String,
        rating: FsrsRating,
        mode: ReviewMode,
        exerciseType: String?,
        source: ReviewSource,
        applyScore: Double? = nil,
        userSentence: String? = nil,
        feedbackJSON: String? = nil,
        scheduler: FSRSScheduler = FSRSScheduler(),
        context: ModelContext,
        now: Date = .now
    ) throws -> CommittedReview? {
        guard let card = try card(id: cardId, context: context), card.deletedAt == nil else {
            return nil
        }
        let state: FsrsStateEntity
        if let existing = try fsrs(cardId: cardId, context: context) {
            state = existing
        } else {
            let created = FsrsStateEntity(cardId: cardId, dueAt: now, updatedAt: now, needsSync: true)
            context.insert(created)
            state = created
        }
        let preCard = state.fsrsCard
        let preStage = state.stage
        let preStreak = state.stageStreak
        let parsedExercise = exerciseType.flatMap { LearnExerciseType(rawValue: $0) }

        let transition = MasteryEngine.transition(
            currentStage: preStage,
            currentStreak: preStreak,
            rating: rating,
            exerciseType: parsedExercise,
            source: source,
            applyScore: applyScore
        )
        let next = scheduler.review(preCard, rating: rating, now: now)
        state.fsrsCard = next
        state.masteryStage = transition.newStage.rawValue
        state.stageStreak = transition.newStreak
        state.updatedAt = now
        state.needsSync = true

        let logId = UUID().uuidString
        let trimmedSentence = userSentence?.trimmingCharacters(in: .whitespacesAndNewlines)
        let log = ReviewLogEntity(
            id: logId,
            cardId: cardId,
            mode: mode.rawValue,
            exerciseType: exerciseType,
            rating: rating.rawValue,
            userSentence: (trimmedSentence?.isEmpty == false) ? trimmedSentence : nil,
            aiFeedbackJson: feedbackJSON,
            reviewedAt: now,
            synced: false
        )
        context.insert(log)
        try context.save()

        return CommittedReview(
            cardId: cardId,
            preReviewCard: preCard,
            preReviewStage: preStage,
            preReviewStreak: preStreak,
            updatedCard: next,
            transition: transition,
            logId: logId,
            reviewedAt: now
        )
    }

    static func applyReview(
        cardId: String,
        rating: FsrsRating,
        mode: ReviewMode,
        exerciseType: String? = nil,
        source: ReviewSource? = nil,
        applyScore: Double? = nil,
        userSentence: String? = nil,
        feedbackJSON: String? = nil,
        scheduler: FSRSScheduler = FSRSScheduler(),
        context: ModelContext,
        now: Date = .now
    ) throws {
        let resolvedSource = source ?? (mode == .apply ? .manualApply : .flashcard)
        let resolvedExercise = exerciseType ?? (mode == .apply ? LearnExerciseType.contextualApply.rawValue : "flashcard")
        _ = try recordReviewOutcome(
            cardId: cardId,
            rating: rating,
            mode: mode,
            exerciseType: resolvedExercise,
            source: resolvedSource,
            applyScore: applyScore,
            userSentence: userSentence,
            feedbackJSON: feedbackJSON,
            scheduler: scheduler,
            context: context,
            now: now
        )
    }
}
