import Foundation

public struct ReviewQueueCard: Equatable, Sendable, Identifiable {
    public var id: String
    public var dueAt: Date
    public var state: FsrsCardState
    public var deletedAt: Date?

    public init(id: String, dueAt: Date, state: FsrsCardState, deletedAt: Date? = nil) {
        self.id = id
        self.dueAt = dueAt
        self.state = state
        self.deletedAt = deletedAt
    }
}

public struct ReviewQueueLog: Equatable, Sendable {
    public var cardId: String
    public var reviewedAt: Date

    public init(cardId: String, reviewedAt: Date) {
        self.cardId = cardId
        self.reviewedAt = reviewedAt
    }
}

public struct DailyReviewSelection: Equatable, Sendable {
    public var cards: [ReviewQueueCard]
    public var reviewedTodayCount: Int
    public var remainingSlots: Int
    public var dueCount: Int

    public var nextLearnBatch: [ReviewQueueCard] {
        Array(cards.prefix(DailyReviewQueue.learnBatchSize))
    }

    public init(cards: [ReviewQueueCard], reviewedTodayCount: Int, remainingSlots: Int, dueCount: Int) {
        self.cards = cards
        self.reviewedTodayCount = reviewedTodayCount
        self.remainingSlots = remainingSlots
        self.dueCount = dueCount
    }
}

public enum DailyReviewQueue {
    public static let defaultDailyCap = 15
    public static let learnBatchSize = 5

    public static func select(
        cards: [ReviewQueueCard],
        logs: [ReviewQueueLog],
        dailyCap: Int = defaultDailyCap,
        now: Date,
        calendar: Calendar = .current
    ) -> DailyReviewSelection {
        let cap = max(1, dailyCap)
        let reviewedToday = Set(
            logs
                .filter { calendar.isDate($0.reviewedAt, inSameDayAs: now) }
                .map(\.cardId)
        )
        let remaining = max(0, cap - reviewedToday.count)

        let active = cards.filter { $0.deletedAt == nil }
        let dueNow = active.filter { $0.dueAt <= now }

        let learningDue = dueNow
            .filter { $0.state == .learning || $0.state == .relearning }
            .sorted { $0.dueAt < $1.dueAt }

        let reviewDue = dueNow
            .filter { $0.state == .review && !reviewedToday.contains($0.id) }
            .sorted { $0.dueAt < $1.dueAt }

        let newDue = dueNow
            .filter { $0.state == .new && !reviewedToday.contains($0.id) }
            .sorted { $0.dueAt < $1.dueAt }

        var selected: [ReviewQueueCard] = []
        var seen = Set<String>()

        for card in learningDue where seen.insert(card.id).inserted {
            selected.append(card)
        }

        var slots = remaining
        for card in reviewDue where slots > 0 && seen.insert(card.id).inserted {
            selected.append(card)
            slots -= 1
        }
        for card in newDue where slots > 0 && seen.insert(card.id).inserted {
            selected.append(card)
            slots -= 1
        }

        return DailyReviewSelection(
            cards: selected,
            reviewedTodayCount: reviewedToday.count,
            remainingSlots: remaining,
            dueCount: dueNow.count
        )
    }
}
