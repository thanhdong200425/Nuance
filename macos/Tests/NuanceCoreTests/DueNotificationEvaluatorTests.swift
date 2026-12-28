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

    @Test func countDueCombinesVocabAndWritingAgainstThresholdFive() {
        let now = makeDate(year: 2026, month: 12, day: 28, hour: 10, minute: 0)
        let fiveCards = [
            DueNotificationCard(id: "v1", cardType: .vocab, dueAt: now.addingTimeInterval(-3600)),
            DueNotificationCard(id: "v2", cardType: .vocab, dueAt: now.addingTimeInterval(-1800)),
            DueNotificationCard(id: "v3", cardType: .vocab, dueAt: now),
            DueNotificationCard(id: "f1", cardType: .frame, dueAt: now.addingTimeInterval(-7200)),
            DueNotificationCard(id: "f2", cardType: .frame, dueAt: now.addingTimeInterval(-60)),
            DueNotificationCard(id: "future", cardType: .frame, dueAt: now.addingTimeInterval(3600)),
            DueNotificationCard(id: "deleted", cardType: .vocab, dueAt: now.addingTimeInterval(-7200), deletedAt: now)
        ]

        let fiveBreakdown = DueNotificationEvaluator.countDue(cards: fiveCards, now: now)
        #expect(fiveBreakdown.vocabDue == 3)
        #expect(fiveBreakdown.writingDue == 2)
        #expect(fiveBreakdown.totalDue == 5)
        #expect(!fiveBreakdown.exceedsThreshold)

        let sixCards = fiveCards + [DueNotificationCard(id: "f3", cardType: .frame, dueAt: now.addingTimeInterval(-30))]
        let sixBreakdown = DueNotificationEvaluator.countDue(cards: sixCards, now: now)
        #expect(sixBreakdown.vocabDue == 3)
        #expect(sixBreakdown.writingDue == 3)
        #expect(sixBreakdown.totalDue == 6)
        #expect(sixBreakdown.exceedsThreshold)
    }

    @Test func nextThresholdCrossingAtReturnsSixthEarliestDueDate() {
        let now = makeDate(year: 2026, month: 12, day: 28, hour: 10, minute: 0)
        let fiveOnly = (1...5).map { idx in
            DueNotificationCard(id: "c\(idx)", cardType: .vocab, dueAt: now.addingTimeInterval(TimeInterval(idx * 3600)))
        }
        #expect(DueNotificationEvaluator.nextThresholdCrossingAt(cards: fiveOnly, now: now) == nil)

        let cards = [
            DueNotificationCard(id: "d1", cardType: .vocab, dueAt: now.addingTimeInterval(-7200)),
            DueNotificationCard(id: "d2", cardType: .frame, dueAt: now.addingTimeInterval(-3600)),
            DueNotificationCard(id: "u1", cardType: .vocab, dueAt: now.addingTimeInterval(7200)),
            DueNotificationCard(id: "u2", cardType: .frame, dueAt: now.addingTimeInterval(10800)),
            DueNotificationCard(id: "u3", cardType: .vocab, dueAt: now.addingTimeInterval(14400)),
            DueNotificationCard(id: "u4", cardType: .frame, dueAt: now.addingTimeInterval(14400)),
            DueNotificationCard(id: "u5", cardType: .vocab, dueAt: now.addingTimeInterval(28800))
        ]
        #expect(DueNotificationEvaluator.nextThresholdCrossingAt(cards: cards, now: now) == now.addingTimeInterval(14400))
    }

    @Test func quietHoursDeferNotificationsToSevenAm() {
        let lateNight = makeDate(year: 2026, month: 12, day: 28, hour: 22, minute: 30)
        let earlyMorning = makeDate(year: 2026, month: 12, day: 28, hour: 3, minute: 0)
        let nextMorning = makeDate(year: 2026, month: 12, day: 29, hour: 7, minute: 0)
        let sameMorning = makeDate(year: 2026, month: 12, day: 28, hour: 7, minute: 0)

        #expect(DueNotificationEvaluator.adjustForQuietHours(lateNight, calendar: calendar) == nextMorning)
        #expect(DueNotificationEvaluator.adjustForQuietHours(earlyMorning, calendar: calendar) == sameMorning)

        let cards = (1...6).map { idx in
            DueNotificationCard(
                id: "c\(idx)",
                cardType: idx % 2 == 0 ? .frame : .vocab,
                dueAt: lateNight.addingTimeInterval(-3600)
            )
        }
        let decision = DueNotificationEvaluator.evaluate(cards: cards, now: lateNight, lastAlertAt: nil, calendar: calendar)
        #expect(!decision.shouldNotifyNow)
        #expect(decision.nextCheckAt == nextMorning)
    }

    @Test func cooldownSuppressesRepeatedAlertsForFourHours() {
        let now = makeDate(year: 2026, month: 12, day: 28, hour: 12, minute: 0)
        let cards = (1...6).map { idx in
            DueNotificationCard(id: "c\(idx)", cardType: .vocab, dueAt: now.addingTimeInterval(-3600))
        }
        let recentAlert = now.addingTimeInterval(-2 * 3600)
        let suppressed = DueNotificationEvaluator.evaluate(cards: cards, now: now, lastAlertAt: recentAlert, calendar: calendar)
        #expect(!suppressed.shouldNotifyNow)
        #expect(suppressed.nextCheckAt == recentAlert.addingTimeInterval(4 * 3600))

        let oldAlert = now.addingTimeInterval(-5 * 3600)
        let allowed = DueNotificationEvaluator.evaluate(cards: cards, now: now, lastAlertAt: oldAlert, calendar: calendar)
        #expect(allowed.shouldNotifyNow)
        #expect(allowed.nextCheckAt == now.addingTimeInterval(4 * 3600))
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
