import Foundation
import Testing
@testable import NuanceCore

struct DailyReviewQueueTests {
    let calendar = Calendar(identifier: .gregorian)
    let now = Date(timeIntervalSince1970: 1_798_272_000) // 2026-12-26 07:00:00 UTC

    @Test func defaultCapIsFifteenAndLimitsNewPlusDueCards() {
        let cards = (0..<20).map { index in
            ReviewQueueCard(
                id: "card-\(index)",
                dueAt: now.addingTimeInterval(TimeInterval(-index)),
                state: index < 10 ? .review : .new
            )
        }
        let selection = DailyReviewQueue.select(cards: cards, logs: [], dailyCap: 15, now: now, calendar: calendar)
        #expect(DailyReviewQueue.defaultDailyCap == 15)
        #expect(selection.cards.count == 15)
        #expect(selection.remainingSlots == 15)
        #expect(selection.reviewedTodayCount == 0)
    }

    @Test func alreadyReviewedCardsConsumeDailySlots() {
        let cards = (0..<10).map { index in
            ReviewQueueCard(id: "card-\(index)", dueAt: now, state: .review)
        }
        let logs = (0..<12).map { index in
            ReviewQueueLog(cardId: "done-\(index)", reviewedAt: now)
        }
        let selection = DailyReviewQueue.select(cards: cards, logs: logs, dailyCap: 15, now: now, calendar: calendar)
        #expect(selection.reviewedTodayCount == 12)
        #expect(selection.remainingSlots == 3)
        #expect(selection.cards.count == 3)
    }

    @Test func learningCardsDueNowAreShownEvenAfterCapIsReached() {
        let cards = [
            ReviewQueueCard(id: "learn-1", dueAt: now.addingTimeInterval(-30), state: .learning),
            ReviewQueueCard(id: "review-1", dueAt: now, state: .review),
            ReviewQueueCard(id: "new-1", dueAt: now, state: .new)
        ]
        let logs = (0..<15).map { ReviewQueueLog(cardId: "done-\($0)", reviewedAt: now) }
        let selection = DailyReviewQueue.select(cards: cards, logs: logs, dailyCap: 15, now: now, calendar: calendar)
        #expect(selection.remainingSlots == 0)
        #expect(selection.cards.map(\.id) == ["learn-1"])
    }

    @Test func deletedAndFutureCardsAreExcluded() {
        let cards = [
            ReviewQueueCard(id: "due", dueAt: now.addingTimeInterval(-10), state: .review),
            ReviewQueueCard(id: "future", dueAt: now.addingTimeInterval(86_400), state: .review),
            ReviewQueueCard(id: "deleted", dueAt: now, state: .review, deletedAt: now)
        ]
        let selection = DailyReviewQueue.select(cards: cards, logs: [], now: now, calendar: calendar)
        #expect(selection.cards.map(\.id) == ["due"])
        #expect(selection.dueCount == 1)
    }

    @Test func reviewsFromYesterdayDoNotCountTowardTodayCap() {
        let yesterday = calendar.date(byAdding: .day, value: -1, to: now)!
        let cards = [ReviewQueueCard(id: "card-1", dueAt: now, state: .review)]
        let logs = [ReviewQueueLog(cardId: "old", reviewedAt: yesterday)]
        let selection = DailyReviewQueue.select(cards: cards, logs: logs, dailyCap: 15, now: now, calendar: calendar)
        #expect(selection.reviewedTodayCount == 0)
        #expect(selection.cards.map(\.id) == ["card-1"])
    }

    @Test func dueReviewsArePreferredOverNewCards() {
        let cards = [
            ReviewQueueCard(id: "new-1", dueAt: now.addingTimeInterval(-100), state: .new),
            ReviewQueueCard(id: "review-1", dueAt: now.addingTimeInterval(-10), state: .review)
        ]
        let selection = DailyReviewQueue.select(cards: cards, logs: [], dailyCap: 1, now: now, calendar: calendar)
        #expect(selection.cards.map(\.id) == ["review-1"])
    }

    @Test func nextLearnBatchCapsAtFive() {
        let cards = (0..<8).map { index in
            ReviewQueueCard(id: "card-\(index)", dueAt: now.addingTimeInterval(TimeInterval(-index)), state: .review)
        }
        let selection = DailyReviewQueue.select(cards: cards, logs: [], dailyCap: 15, now: now, calendar: calendar)
        #expect(DailyReviewQueue.learnBatchSize == 5)
        #expect(selection.cards.count == 8)
        #expect(selection.nextLearnBatch.count == 5)
        #expect(selection.nextLearnBatch.map(\.id) == ["card-7", "card-6", "card-5", "card-4", "card-3"])
    }
}
