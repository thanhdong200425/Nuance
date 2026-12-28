import Foundation
import NuanceCore
import UserNotifications

enum NotificationService {
    static let reminderIdentifier = "nuance.daily-review-reminder"
    static let dueThresholdIdentifier = "nuance.due-threshold-reminder"
    private static let lastDueAlertAtKey = "nuance.lastDueAlertAt"
    private static let scheduledDueAlertAtKey = "nuance.scheduledDueAlertAt"

    /// `UNUserNotificationCenter.current()` aborts a SwiftPM executable that is not inside an app bundle.
    static var isAvailable: Bool {
        Bundle.main.bundleIdentifier != nil && DebugOverrides.current == nil
    }

    /// Call before rescheduling: a pre-scheduled alert whose time has passed counts as the last alert.
    static func resolveLastDueAlertAt(now: Date) -> Date? {
        let defaults = UserDefaults.standard
        let lastAlertAt = DueNotificationEvaluator.effectiveLastAlertAt(
            recorded: defaults.object(forKey: lastDueAlertAtKey) as? Date,
            scheduled: defaults.object(forKey: scheduledDueAlertAtKey) as? Date,
            now: now
        )
        if let lastAlertAt {
            defaults.set(lastAlertAt, forKey: lastDueAlertAtKey)
        }
        return lastAlertAt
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
        breakdown: DueBreakdown,
        dailyCap: Int
    ) async {
        guard isAvailable else { return }
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: [reminderIdentifier])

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
        logs: [ReviewQueueLog],
        dailyCap: Int,
        now: Date = .now,
        isAppActive: Bool
    ) async {
        guard isAvailable else { return }
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: [dueThresholdIdentifier])
        UserDefaults.standard.removeObject(forKey: scheduledDueAlertAtKey)

        if !decision.breakdown.exceedsThreshold {
            center.removeDeliveredNotifications(withIdentifiers: [dueThresholdIdentifier])
        }

        guard enabled else { return }

        if decision.shouldNotifyNow && !isAppActive {
            let trigger = UNTimeIntervalNotificationTrigger(timeInterval: 1, repeats: false)
            if await addDueThresholdAlert(decision.breakdown, trigger: trigger) {
                UserDefaults.standard.set(now, forKey: lastDueAlertAtKey)
            }
            return
        }

        let triggerDate: Date? = decision.shouldNotifyNow
            ? DueNotificationEvaluator.adjustForQuietHours(now.addingTimeInterval(15 * 60))
            : decision.nextCheckAt

        guard let scheduledDate = triggerDate else { return }
        let projectedBreakdown = DueNotificationEvaluator.countDue(
            cards: cards,
            logs: logs,
            dailyCap: dailyCap,
            now: scheduledDate
        )
        guard projectedBreakdown.exceedsThreshold else { return }

        let components = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute, .second], from: scheduledDate)
        let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: false)
        if await addDueThresholdAlert(projectedBreakdown, trigger: trigger) {
            UserDefaults.standard.set(scheduledDate, forKey: scheduledDueAlertAtKey)
        }
    }

    private static func addDueThresholdAlert(_ breakdown: DueBreakdown, trigger: UNNotificationTrigger) async -> Bool {
        let content = UNMutableNotificationContent()
        content.title = DueNotificationEvaluator.formatAlertTitle(breakdown)
        content.body = DueNotificationEvaluator.formatAlertBody(breakdown)
        content.sound = .default

        let request = UNNotificationRequest(identifier: dueThresholdIdentifier, content: content, trigger: trigger)
        do {
            try await UNUserNotificationCenter.current().add(request)
            return true
        } catch {
            return false
        }
    }
}
