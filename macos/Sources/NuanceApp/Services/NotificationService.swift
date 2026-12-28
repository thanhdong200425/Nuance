import Foundation
import NuanceCore
import UserNotifications

enum NotificationService {
    static let reminderIdentifier = "nuance.daily-review-reminder"
    static let dueThresholdIdentifier = "nuance.due-threshold-reminder"
    private static let lastDueAlertAtKey = "nuance.lastDueAlertAt"

    /// `UNUserNotificationCenter.current()` aborts a SwiftPM executable that is not inside an app bundle.
    static var isAvailable: Bool {
        Bundle.main.bundleIdentifier != nil && DebugOverrides.current == nil
    }

    static func getLastDueAlertAt() -> Date? {
        UserDefaults.standard.object(forKey: lastDueAlertAtKey) as? Date
    }

    static func setLastDueAlertAt(_ date: Date?) {
        if let date {
            UserDefaults.standard.set(date, forKey: lastDueAlertAtKey)
        } else {
            UserDefaults.standard.removeObject(forKey: lastDueAlertAtKey)
        }
    }

    static func requestAuthorization() async -> Bool {
        guard isAvailable else { return false }
        do {
            return try await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])
        } catch {
            return false
        }
    }

    static func scheduleDailyReminder(
        enabled: Bool,
        hour: Int,
        minute: Int,
        vocabDue: Int,
        writingDue: Int,
        dailyCap: Int
    ) async {
        guard isAvailable else { return }
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: [reminderIdentifier])

        let breakdown = DueBreakdown(vocabDue: vocabDue, writingDue: writingDue)
        guard enabled, breakdown.totalDue > 0 else { return }

        let content = UNMutableNotificationContent()
        content.title = "Nuance · Ôn nhẹ hôm nay"
        content.body = DueNotificationEvaluator.formatDailyBody(breakdown: breakdown, dailyCap: dailyCap)
        content.sound = .default

        var components = DateComponents()
        components.hour = hour
        components.minute = minute
        let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: true)
        let request = UNNotificationRequest(identifier: reminderIdentifier, content: content, trigger: trigger)
        try? await center.add(request)
    }

    static func scheduleDueThresholdReminder(
        enabled: Bool,
        decision: DueAlertDecision,
        cards: [DueNotificationCard],
        now: Date = .now,
        isAppActive: Bool
    ) async {
        guard isAvailable else { return }
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: [dueThresholdIdentifier])

        if !decision.breakdown.exceedsThreshold {
            center.removeDeliveredNotifications(withIdentifiers: [dueThresholdIdentifier])
        }

        guard enabled else { return }

        if decision.shouldNotifyNow && !isAppActive {
            let content = UNMutableNotificationContent()
            content.title = DueNotificationEvaluator.formatAlertTitle(decision.breakdown)
            content.body = DueNotificationEvaluator.formatAlertBody(decision.breakdown)
            content.sound = .default

            let trigger = UNTimeIntervalNotificationTrigger(timeInterval: 1, repeats: false)
            let request = UNNotificationRequest(identifier: dueThresholdIdentifier, content: content, trigger: trigger)
            try? await center.add(request)
            setLastDueAlertAt(now)
            return
        }

        let triggerDate: Date? = decision.shouldNotifyNow
            ? DueNotificationEvaluator.adjustForQuietHours(now.addingTimeInterval(15 * 60))
            : decision.nextCheckAt

        guard let scheduledDate = triggerDate else { return }
        let projectedBreakdown = decision.breakdown.exceedsThreshold
            ? decision.breakdown
            : DueNotificationEvaluator.countDue(cards: cards, now: scheduledDate)
        guard projectedBreakdown.exceedsThreshold else { return }

        let content = UNMutableNotificationContent()
        content.title = DueNotificationEvaluator.formatAlertTitle(projectedBreakdown)
        content.body = DueNotificationEvaluator.formatAlertBody(projectedBreakdown)
        content.sound = .default

        let components = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute, .second], from: scheduledDate)
        let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: false)
        let request = UNNotificationRequest(identifier: dueThresholdIdentifier, content: content, trigger: trigger)
        try? await center.add(request)
    }
}
