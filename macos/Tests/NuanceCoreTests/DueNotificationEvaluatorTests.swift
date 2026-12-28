import Foundation
import Testing
@testable import NuanceCore

struct DueNotificationEvaluatorTests {
    private var calendar: Calendar {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(identifier: "Asia/Ho_Chi_Minh") ?? .gmt
        return cal
    }

    private func makeDate(year: Int, month: Int, day: Int, hour: Int, minute: Int) -> Date {
        let components = DateComponents(
            calendar: calendar,
            timeZone: calendar.timeZone,
            year: year,
            month: month,
            day: day,
            hour: hour,
            minute: minute
        )
        return calendar.date(from: components)!
    }

    private func makeCard(
        id: String,
        cardType: CardType = .vocab,
        dueAt: Date,
        state: FsrsCardState = .review,
        deletedAt: Date? = nil
    ) -> DueNotificationCard {
        DueNotificationCard(id: id, cardType: cardType, dueAt: dueAt, state: state, deletedAt: deletedAt)
    }

    private func countDue(
        _ cards: [DueNotificationCard],
        logs: [ReviewQueueLog] = [],
        dailyCap: Int = DailyReviewQueue.defaultDailyCap,
        now: Date
    ) -> DueBreakdown {
        DueNotificationEvaluator.countDue(cards: cards, logs: logs, dailyCap: dailyCap, now: now, calendar: calendar)
    }

    private func nextCrossing(_ cards: [DueNotificationCard], now: Date) -> Date? {
        DueNotificationEvaluator.nextThresholdCrossingAt(
            cards: cards,
            logs: [],
            dailyCap: DailyReviewQueue.defaultDailyCap,
            now: now,
            calendar: calendar
        )
    }

    private func evaluate(
        _ cards: [DueNotificationCard],
        logs: [ReviewQueueLog] = [],
        dailyCap: Int = DailyReviewQueue.defaultDailyCap,
        now: Date,
        lastAlertAt: Date?
    ) -> DueAlertDecision {
        DueNotificationEvaluator.evaluate(
            cards: cards,
            logs: logs,
            dailyCap: dailyCap,
            now: now,
            lastAlertAt: lastAlertAt,
            calendar: calendar
        )
    }

    @Test func countDueCombinesVocabAndWritingAgainstThresholdFive() {
        let now = makeDate(year: 2026, month: 12, day: 28, hour: 10, minute: 0)
        let fiveCards = [
            makeCard(id: "v1", cardType: .vocab, dueAt: now.addingTimeInterval(-3600)),
            makeCard(id: "v2", cardType: .vocab, dueAt: now.addingTimeInterval(-1800)),
            makeCard(id: "v3", cardType: .vocab, dueAt: now),
            makeCard(id: "f1", cardType: .frame, dueAt: now.addingTimeInterval(-7200)),
            makeCard(id: "f2", cardType: .frame, dueAt: now.addingTimeInterval(-60)),
            makeCard(id: "future", cardType: .frame, dueAt: now.addingTimeInterval(3600)),
            makeCard(id: "deleted", cardType: .vocab, dueAt: now.addingTimeInterval(-7200), deletedAt: now)
        ]

        let fiveBreakdown = countDue(fiveCards, now: now)
        #expect(fiveBreakdown.vocabDue == 3)
        #expect(fiveBreakdown.writingDue == 2)
        #expect(fiveBreakdown.totalDue == 5)
        #expect(!fiveBreakdown.exceedsThreshold)

        let sixCards = fiveCards + [makeCard(id: "f3", cardType: .frame, dueAt: now.addingTimeInterval(-30))]
        let sixBreakdown = countDue(sixCards, now: now)
        #expect(sixBreakdown.vocabDue == 3)
        #expect(sixBreakdown.writingDue == 3)
        #expect(sixBreakdown.totalDue == 6)
        #expect(sixBreakdown.exceedsThreshold)
    }

    @Test func nextThresholdCrossingAtReturnsSixthEarliestDueDate() {
        let now = makeDate(year: 2026, month: 12, day: 28, hour: 10, minute: 0)
        let fiveOnly = (1...5).map { idx in
            makeCard(id: "c\(idx)", cardType: .vocab, dueAt: now.addingTimeInterval(TimeInterval(idx * 3600)))
        }
        #expect(nextCrossing(fiveOnly, now: now) == nil)

        let cards = [
            makeCard(id: "d1", cardType: .vocab, dueAt: now.addingTimeInterval(-7200)),
            makeCard(id: "d2", cardType: .frame, dueAt: now.addingTimeInterval(-3600)),
            makeCard(id: "u1", cardType: .vocab, dueAt: now.addingTimeInterval(7200)),
            makeCard(id: "u2", cardType: .frame, dueAt: now.addingTimeInterval(10800)),
            makeCard(id: "u3", cardType: .vocab, dueAt: now.addingTimeInterval(14400)),
            makeCard(id: "u4", cardType: .frame, dueAt: now.addingTimeInterval(14400)),
            makeCard(id: "u5", cardType: .vocab, dueAt: now.addingTimeInterval(28800))
        ]
        #expect(nextCrossing(cards, now: now) == now.addingTimeInterval(14400))
    }

    @Test func quietHoursDeferNotificationsToSevenAm() {
        let lateNight = makeDate(year: 2026, month: 12, day: 28, hour: 22, minute: 30)
        let earlyMorning = makeDate(year: 2026, month: 12, day: 28, hour: 3, minute: 0)
        let nextMorning = makeDate(year: 2026, month: 12, day: 29, hour: 7, minute: 0)
        let sameMorning = makeDate(year: 2026, month: 12, day: 28, hour: 7, minute: 0)

        #expect(DueNotificationEvaluator.adjustForQuietHours(lateNight, calendar: calendar) == nextMorning)
        #expect(DueNotificationEvaluator.adjustForQuietHours(earlyMorning, calendar: calendar) == sameMorning)

        let cards = (1...6).map { idx in
            makeCard(
                id: "c\(idx)",
                cardType: idx % 2 == 0 ? .frame : .vocab,
                dueAt: lateNight.addingTimeInterval(-3600)
            )
        }
        let decision = evaluate(cards, now: lateNight, lastAlertAt: nil)
        #expect(!decision.shouldNotifyNow)
        #expect(decision.nextCheckAt == nextMorning)
    }

    @Test func cooldownSuppressesRepeatedAlertsForFourHours() {
        let now = makeDate(year: 2026, month: 12, day: 28, hour: 12, minute: 0)
        let cards = (1...6).map { idx in
            makeCard(id: "c\(idx)", cardType: .vocab, dueAt: now.addingTimeInterval(-3600))
        }
        let recentAlert = now.addingTimeInterval(-2 * 3600)
        let suppressed = evaluate(cards, now: now, lastAlertAt: recentAlert)
        #expect(!suppressed.shouldNotifyNow)
        #expect(suppressed.nextCheckAt == recentAlert.addingTimeInterval(4 * 3600))

        let oldAlert = now.addingTimeInterval(-5 * 3600)
        let allowed = evaluate(cards, now: now, lastAlertAt: oldAlert)
        #expect(allowed.shouldNotifyNow)
        #expect(allowed.nextCheckAt == now.addingTimeInterval(4 * 3600))
    }

    @Test func exhaustedDailyCapSuppressesAlertUntilNextMorning() {
        let now = makeDate(year: 2026, month: 12, day: 28, hour: 12, minute: 0)
        let reviewed = (1...5).map { makeCard(id: "done\($0)", dueAt: now.addingTimeInterval(3 * 86_400)) }
        let backlog = (1...20).map { makeCard(id: "due\($0)", dueAt: now.addingTimeInterval(-3600)) }
        let logs = reviewed.map { ReviewQueueLog(cardId: $0.id, reviewedAt: now.addingTimeInterval(-1800)) }

        let capped = evaluate(reviewed + backlog, logs: logs, dailyCap: 5, now: now, lastAlertAt: nil)
        #expect(capped.breakdown.totalDue == 0)
        #expect(!capped.shouldNotifyNow)
        #expect(capped.nextCheckAt == nil, "A cap of 5 on one track can never offer more than 5 cards")

        let roomier = evaluate(reviewed + backlog, logs: logs, dailyCap: 6, now: now, lastAlertAt: nil)
        #expect(roomier.breakdown.totalDue == 1)
        #expect(!roomier.shouldNotifyNow)
        #expect(roomier.nextCheckAt == makeDate(year: 2026, month: 12, day: 29, hour: 7, minute: 0))
    }

    @Test func dailyCapAppliesToEachTrackSeparately() {
        let now = makeDate(year: 2026, month: 12, day: 28, hour: 12, minute: 0)
        let cards = (1...10).map { makeCard(id: "v\($0)", dueAt: now) }
            + (1...10).map { makeCard(id: "f\($0)", cardType: .frame, dueAt: now) }
        let logs = [ReviewQueueLog(cardId: "f1", reviewedAt: now)]
        #expect(countDue(cards, logs: logs, dailyCap: 5, now: now) == DueBreakdown(vocabDue: 5, writingDue: 4))
    }

    @Test func learningCardsStillAlertAfterDailyCapIsReached() {
        let now = makeDate(year: 2026, month: 12, day: 28, hour: 12, minute: 0)
        let learning = (1...6).map { makeCard(id: "l\($0)", dueAt: now.addingTimeInterval(-300), state: .learning) }
        let logs = learning.map { ReviewQueueLog(cardId: $0.id, reviewedAt: now.addingTimeInterval(-900)) }
        let decision = evaluate(learning, logs: logs, dailyCap: 5, now: now, lastAlertAt: nil)
        #expect(decision.breakdown.vocabDue == 6)
        #expect(decision.shouldNotifyNow)
    }

    @Test func nextCheckBelowThresholdWaitsForCooldown() {
        let now = makeDate(year: 2026, month: 12, day: 28, hour: 12, minute: 0)
        let cards = (1...6).map { makeCard(id: "c\($0)", dueAt: now.addingTimeInterval(3600)) }
        let lastAlert = now.addingTimeInterval(-3600)
        #expect(evaluate(cards, now: now, lastAlertAt: lastAlert).nextCheckAt == now.addingTimeInterval(3 * 3600))
        #expect(evaluate(cards, now: now, lastAlertAt: nil).nextCheckAt == now.addingTimeInterval(3600))
    }

    @Test func deliveredScheduledAlertStartsCooldown() {
        let now = makeDate(year: 2026, month: 12, day: 28, hour: 12, minute: 0)
        let delivered = now.addingTimeInterval(-600)
        let older = now.addingTimeInterval(-6 * 3600)
        let cards = (1...6).map { makeCard(id: "c\($0)", dueAt: older) }

        let lastAlert = DueNotificationEvaluator.effectiveLastAlertAt(recorded: older, scheduled: delivered, now: now)
        #expect(lastAlert == delivered)
        let decision = evaluate(cards, now: now, lastAlertAt: lastAlert)
        #expect(!decision.shouldNotifyNow)
        #expect(decision.nextCheckAt == delivered.addingTimeInterval(4 * 3600))

        let pending = now.addingTimeInterval(600)
        #expect(DueNotificationEvaluator.effectiveLastAlertAt(recorded: older, scheduled: pending, now: now) == older)
        #expect(DueNotificationEvaluator.effectiveLastAlertAt(recorded: nil, scheduled: pending, now: now) == nil)
        #expect(DueNotificationEvaluator.effectiveLastAlertAt(recorded: nil, scheduled: delivered, now: now) == delivered)
    }

    @Test func formatsVietnameseCopyForMixedVocabAndWriting() {
        let mixed = DueBreakdown(vocabDue: 4, writingDue: 2)
        #expect(DueNotificationEvaluator.formatAlertTitle(mixed) == "Nuance · Có 6 thẻ đến hạn")
        #expect(DueNotificationEvaluator.formatAlertBody(mixed).contains("4 từ vựng"))
        #expect(DueNotificationEvaluator.formatAlertBody(mixed).contains("2 Writing"))
        #expect(DueNotificationEvaluator.formatDailyBody(breakdown: mixed, dailyCap: 15).contains("4 từ vựng, 2 Writing"))

        let writingOnly = DueBreakdown(vocabDue: 0, writingDue: 7)
        #expect(DueNotificationEvaluator.formatAlertBody(writingOnly).contains("7 khung Writing"))
    }
}
