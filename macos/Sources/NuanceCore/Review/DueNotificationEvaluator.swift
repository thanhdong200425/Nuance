import Foundation

public struct DueNotificationCard: Equatable, Sendable {
    public var id: String
    public var cardType: CardType
    public var dueAt: Date
    public var state: FsrsCardState
    public var deletedAt: Date?

    public init(id: String, cardType: CardType, dueAt: Date, state: FsrsCardState, deletedAt: Date? = nil) {
        self.id = id
        self.cardType = cardType
        self.dueAt = dueAt
        self.state = state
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

    /// Counts the cards the Review tab would actually offer at `now`: each track applies its own daily
    /// cap, so cards beyond today's quota never trigger an alert the user cannot act on.
    public static func countDue(
        cards: [DueNotificationCard],
        logs: [ReviewQueueLog],
        dailyCap: Int,
        now: Date,
        calendar: Calendar = .current
    ) -> DueBreakdown {
        func offeredCount(_ cardType: CardType) -> Int {
            let track = cards.filter { $0.cardType == cardType }
            let trackIDs = Set(track.map(\.id))
            return DailyReviewQueue.select(
                cards: track.map {
                    ReviewQueueCard(id: $0.id, dueAt: $0.dueAt, state: $0.state, deletedAt: $0.deletedAt)
                },
                logs: logs.filter { trackIDs.contains($0.cardId) },
                dailyCap: dailyCap,
                now: now,
                calendar: calendar
            ).cards.count
        }

        return DueBreakdown(vocabDue: offeredCount(.vocab), writingDue: offeredCount(.frame))
    }

    public static func nextThresholdCrossingAt(
        cards: [DueNotificationCard],
        logs: [ReviewQueueLog],
        dailyCap: Int,
        now: Date,
        calendar: Calendar = .current
    ) -> Date? {
        func exceeds(at date: Date) -> Bool {
            countDue(cards: cards, logs: logs, dailyCap: dailyCap, now: date, calendar: calendar).exceedsThreshold
        }

        // Without new reviews the count only grows between two quota resets, so it can be bisected.
        func firstExceeding(_ candidates: [Date]) -> Date? {
            guard let last = candidates.last, exceeds(at: last) else { return nil }
            var low = 0
            var high = candidates.count - 1
            while low < high {
                let mid = (low + high) / 2
                if exceeds(at: candidates[mid]) {
                    high = mid
                } else {
                    low = mid + 1
                }
            }
            return candidates[low]
        }

        if exceeds(at: now) { return now }
        guard let nextMidnight = calendar.date(
            byAdding: .day,
            value: 1,
            to: calendar.startOfDay(for: now)
        ) else { return nil }

        let upcoming = Set(cards.filter { $0.deletedAt == nil && $0.dueAt > now }.map(\.dueAt)).sorted()
        return firstExceeding(upcoming.filter { $0 < nextMidnight })
            ?? firstExceeding([nextMidnight] + upcoming.filter { $0 >= nextMidnight })
    }

    /// The system delivers a pre-scheduled alert without running the app, so its delivery only becomes
    /// known once the scheduled time has passed.
    public static func effectiveLastAlertAt(recorded: Date?, scheduled: Date?, now: Date) -> Date? {
        guard let scheduled, scheduled <= now else { return recorded }
        return max(recorded ?? scheduled, scheduled)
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
        logs: [ReviewQueueLog],
        dailyCap: Int,
        now: Date,
        lastAlertAt: Date?,
        calendar: Calendar = .current
    ) -> DueAlertDecision {
        let breakdown = countDue(cards: cards, logs: logs, dailyCap: dailyCap, now: now, calendar: calendar)
        let cooldownUntil = lastAlertAt?.addingTimeInterval(cooldownSeconds)
        if !breakdown.exceedsThreshold {
            let nextCheck = nextThresholdCrossingAt(
                cards: cards,
                logs: logs,
                dailyCap: dailyCap,
                now: now,
                calendar: calendar
            )
            .map { adjustForQuietHours(max($0, cooldownUntil ?? $0), calendar: calendar) }
            return DueAlertDecision(
                breakdown: breakdown,
                shouldNotifyNow: false,
                nextCheckAt: nextCheck
            )
        }

        let hour = calendar.component(.hour, from: now)
        let inQuietHours = hour >= quietStartHour || hour < quietEndHour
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
