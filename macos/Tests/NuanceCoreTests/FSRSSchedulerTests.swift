import Foundation
import Testing
@testable import NuanceCore

struct FSRSSchedulerTests {
    let scheduler = FSRSScheduler()
    let start = Date(timeIntervalSince1970: 1_672_317_000) // 2022-12-29 12:30:00 UTC

    @Test func firstReviewInitializesStrictFsrs5MemoryState() {
        let card = FsrsCard.newCard(now: start)
        let again = scheduler.review(card, rating: .again, now: start)
        let hard = scheduler.review(card, rating: .hard, now: start)
        let good = scheduler.review(card, rating: .good, now: start)
        let easy = scheduler.review(card, rating: .easy, now: start)

        #expect(again.stability == 0.40255)
        #expect(hard.stability == 1.18385)
        #expect(good.stability == 3.173)
        #expect(easy.stability == 15.69105)

        #expect(abs(again.difficulty - 7.1949) < 0.0000001)
        #expect(abs(hard.difficulty - 6.48830527) < 0.0000001)
        #expect(abs(good.difficulty - 5.28243442) < 0.0000001)
        #expect(abs(easy.difficulty - 3.22450159) < 0.0000001)

        #expect(again.state == .learning)
        #expect(again.dueAt.timeIntervalSince(start) == 10 * 60)
        #expect(hard.state == .learning)
        #expect(hard.dueAt.timeIntervalSince(start) == 60 * 60)
        #expect(good.state == .learning)
        #expect(good.dueAt.timeIntervalSince(start) == 4 * 60 * 60)
        #expect(easy.state == .review)
        #expect(easy.scheduledDays == 4)
        #expect(again.reps == 1)
        #expect(good.lapses == 0)
    }

    @Test func intervalHistoryMatchesStrictFsrs5Sequence() {
        var card = FsrsCard.newCard(now: start)
        var now = start
        let ratings: [FsrsRating] = [.good, .good, .good, .good, .good, .good, .good, .good]
        var history: [Int] = []
        for rating in ratings {
            card = scheduler.review(card, rating: rating, now: now)
            history.append(card.scheduledDays)
            now = card.dueAt
        }
        #expect(history == [0, 1, 2, 3, 5, 8, 13, 19])
    }

    @Test func customRetentionSchedulerStillSupportsNinetyPercent() {
        let relaxed = FSRSScheduler(requestRetention: 0.9)
        var card = FsrsCard.newCard(now: start)
        card = relaxed.review(card, rating: .easy, now: start)
        #expect(card.scheduledDays == 16)
    }

    @Test func reviewAgainMovesCardToRelearningAndHardKeepsRelearning() {
        var card = FsrsCard.newCard(now: start)
        card = scheduler.review(card, rating: .easy, now: start)
        #expect(card.state == .review)

        let later = card.dueAt
        let next = scheduler.review(card, rating: .again, now: later)
        #expect(next.state == .relearning)
        #expect(next.lapses == 1)
        #expect(next.scheduledDays == 0)
        #expect(next.dueAt.timeIntervalSince(later) == 10 * 60)
        #expect(next.stability < card.stability)
        #expect(next.difficulty > card.difficulty)

        let relearnHard = scheduler.review(next, rating: .hard, now: later.addingTimeInterval(10 * 60))
        #expect(relearnHard.state == .relearning)
        #expect(relearnHard.dueAt.timeIntervalSince(later.addingTimeInterval(10 * 60)) == 2 * 60 * 60)
    }

    @Test func easySchedulesLongerThanGoodWhichSchedulesLongerThanHard() {
        var card = FsrsCard.newCard(now: start)
        card = scheduler.review(card, rating: .easy, now: start)
        let now = card.dueAt
        let hard = scheduler.review(card, rating: .hard, now: now)
        let good = scheduler.review(card, rating: .good, now: now)
        let easy = scheduler.review(card, rating: .easy, now: now)
        #expect(hard.scheduledDays < good.scheduledDays)
        #expect(good.scheduledDays < easy.scheduledDays)
        #expect(hard.state == .review)
        #expect(good.state == .review)
        #expect(easy.state == .review)
    }

    @Test func matureCardsNeverExceedMaximumInterval() {
        var mature = FsrsCard.newCard(now: start)
        mature.stability = 900
        mature.difficulty = 3
        mature.reps = 12
        mature.lastReviewAt = start
        let now = start.addingTimeInterval(170 * 86_400)
        for state in [FsrsCardState.review, .relearning] {
            mature.state = state
            for rating in [FsrsRating.good, .easy] {
                let next = scheduler.review(mature, rating: rating, now: now)
                #expect(next.scheduledDays == FSRSScheduler.maximumInterval)
            }
        }
    }

    @Test func retrievabilityDecaysOverTimeAndStaysInUnitInterval() {
        var card = FsrsCard.newCard(now: start)
        card = scheduler.review(card, rating: .easy, now: start)
        let atReview = scheduler.retrievability(of: card, now: start)
        let later = scheduler.retrievability(of: card, now: start.addingTimeInterval(20 * 86_400))
        #expect(atReview > later)
        #expect(later > 0)
        #expect(later < 1)
        #expect(scheduler.retrievability(of: .newCard(now: start), now: start) == 0)
    }

    @Test func difficultyStaysWithinOneToTenAcrossManyReviews() {
        var card = FsrsCard.newCard(now: start)
        var now = start
        for rating in [FsrsRating.again, .hard, .good, .easy, .again, .good, .hard, .easy] {
            card = scheduler.review(card, rating: rating, now: now)
            #expect(card.difficulty >= 1)
            #expect(card.difficulty <= 10)
            #expect(card.stability >= FSRSScheduler.sMin)
            now = card.dueAt
        }
    }

    @Test func forgettingCurveIsNinetyPercentAtStabilityHorizon() {
        let retrievability = scheduler.forgettingCurve(elapsedDays: 10, stability: 10)
        #expect(abs(retrievability - 0.9) < 0.0001)
    }
}
