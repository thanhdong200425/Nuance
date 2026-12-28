import Foundation

public struct DueNotificationCard: Equatable, Sendable {
    public var id: String
    public var cardType: CardType
    public var dueAt: Date
    public var deletedAt: Date?

    public init(id: String, cardType: CardType, dueAt: Date, deletedAt: Date? = nil) {
        self.id = id
        self.cardType = cardType
        self.dueAt = dueAt
        self.deletedAt = deletedAt
    }
}

public struct DueBreakdown: Equatable, Sendable {
    public var vocabDue: Int
    public var writingDue: Int

    public var totalDue: Int { vocabDue + writingDue }
    public var exceedsThreshold: Bool { totalDue > DueNotificationEvaluator.dueThreshold }

    public init(vocabDue: Int, writingDue: Int) {
        self.vocabDue = vocabDue
        self.writingDue = writingDue
    }
}

public struct DueAlertDecision: Equatable, Sendable {
    public var breakdown: DueBreakdown
    public var shouldNotifyNow: Bool
    public var nextCheckAt: Date?

    public init(breakdown: DueBreakdown, shouldNotifyNow: Bool, nextCheckAt: Date?) {
        self.breakdown = breakdown
        self.shouldNotifyNow = shouldNotifyNow
        self.nextCheckAt = nextCheckAt
    }
}

public enum DueNotificationEvaluator {
    public static let dueThreshold = 5
    public static let cooldownSeconds: TimeInterval = 4 * 3600
    public static let quietStartHour = 22
    public static let quietEndHour = 7

    public static func countDue(cards: [DueNotificationCard], now: Date) -> DueBreakdown {
        var vocabDue = 0
        var writingDue = 0

        for card in cards where card.deletedAt == nil && card.dueAt <= now {
            switch card.cardType {
            case .vocab:
                vocabDue += 1
            case .frame:
                writingDue += 1
            }
        }

        return DueBreakdown(vocabDue: vocabDue, writingDue: writingDue)
    }

    public static func nextThresholdCrossingAt(cards: [DueNotificationCard], now: Date) -> Date? {
        let sortedDueDates = cards
            .filter { $0.deletedAt == nil }
            .map(\.dueAt)
            .sorted()

        guard sortedDueDates.count > dueThreshold else { return nil }
        let sixthDue = sortedDueDates[dueThreshold]
        return sixthDue > now ? sixthDue : now
    }

    public static func adjustForQuietHours(_ target: Date, calendar: Calendar = .current) -> Date {
        let hour = calendar.component(.hour, from: target)
        if hour >= quietStartHour {
            guard let nextDay = calendar.date(byAdding: .day, value: 1, to: target) else { return target }
            return calendar.date(bySettingHour: quietEndHour, minute: 0, second: 0, of: nextDay) ?? target
        } else if hour < quietEndHour {
            return calendar.date(bySettingHour: quietEndHour, minute: 0, second: 0, of: target) ?? target
        }
        return target
    }

    public static func evaluate(
        cards: [DueNotificationCard],
        now: Date,
        lastAlertAt: Date?,
        calendar: Calendar = .current
    ) -> DueAlertDecision {
        let breakdown = countDue(cards: cards, now: now)
        if !breakdown.exceedsThreshold {
            let nextCheck = nextThresholdCrossingAt(cards: cards, now: now)
                .map { adjustForQuietHours($0, calendar: calendar) }
            return DueAlertDecision(
                breakdown: breakdown,
                shouldNotifyNow: false,
                nextCheckAt: nextCheck
            )
        }

        let hour = calendar.component(.hour, from: now)
        let inQuietHours = hour >= quietStartHour || hour < quietEndHour
        let cooldownUntil = lastAlertAt?.addingTimeInterval(cooldownSeconds)
        let cooldownActive = cooldownUntil.map { now < $0 } ?? false

        if !inQuietHours && !cooldownActive {
            return DueAlertDecision(
                breakdown: breakdown,
                shouldNotifyNow: true,
                nextCheckAt: adjustForQuietHours(now.addingTimeInterval(cooldownSeconds), calendar: calendar)
            )
        }

        let rawNext = cooldownActive ? (cooldownUntil ?? now) : now
        return DueAlertDecision(
            breakdown: breakdown,
            shouldNotifyNow: false,
            nextCheckAt: adjustForQuietHours(rawNext, calendar: calendar)
        )
    }

    public static func formatAlertTitle(_ breakdown: DueBreakdown) -> String {
        "Nuance · Có \(breakdown.totalDue) thẻ đến hạn"
    }

    public static func formatAlertBody(_ breakdown: DueBreakdown) -> String {
        if breakdown.vocabDue > 0 && breakdown.writingDue > 0 {
            return "Có \(breakdown.vocabDue) từ vựng và \(breakdown.writingDue) Writing đang chờ — vào ôn một phiên nhanh nhé."
        }
        if breakdown.writingDue > 0 {
            return "Có \(breakdown.writingDue) khung Writing đang đến hạn — vào luyện một phiên nhanh nhé."
        }
        return "Có \(breakdown.vocabDue) thẻ từ vựng đang đến hạn — vào ôn một phiên nhanh nhé."
    }

    public static func formatDailyBody(breakdown: DueBreakdown, dailyCap: Int) -> String {
        if breakdown.vocabDue > 0 && breakdown.writingDue > 0 {
            return "Có \(breakdown.totalDue) thẻ đến hạn (\(breakdown.vocabDue) từ vựng, \(breakdown.writingDue) Writing · tối đa \(dailyCap) thẻ/ngày)."
        }
        if breakdown.writingDue > 0 {
            return "Có \(breakdown.totalDue) khung Writing đang đến hạn (tối đa \(dailyCap) thẻ/ngày) — vào luyện nhẹ nhé."
        }
        return "Có \(breakdown.totalDue) thẻ từ vựng đến hạn (tối đa \(dailyCap) thẻ/ngày) — dành vài phút ôn nhẹ nhàng nhé."
    }
}
