import Foundation
import NuanceCore
import SwiftData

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

    static func applyReview(
        cardId: String,
        rating: FsrsRating,
        mode: ReviewMode,
        userSentence: String? = nil,
        feedbackJSON: String? = nil,
        scheduler: FSRSScheduler = FSRSScheduler(),
        context: ModelContext,
        now: Date = .now
    ) throws {
        guard let state = try fsrs(cardId: cardId, context: context) else { return }
        let next = scheduler.review(state.fsrsCard, rating: rating, now: now)
        state.fsrsCard = next
        state.updatedAt = now
        state.needsSync = true

        let log = ReviewLogEntity(
            cardId: cardId,
            mode: mode.rawValue,
            rating: rating.rawValue,
            userSentence: userSentence,
            aiFeedbackJson: feedbackJSON,
            reviewedAt: now,
            synced: false
        )
        context.insert(log)
        try context.save()
    }
}
