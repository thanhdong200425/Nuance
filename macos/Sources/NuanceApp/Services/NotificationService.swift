import Foundation
import UserNotifications

enum NotificationService {
    static let reminderIdentifier = "nuance.daily-review-reminder"

    /// `UNUserNotificationCenter.current()` aborts a SwiftPM executable that is not inside an app bundle.
    static var isAvailable: Bool {
        Bundle.main.bundleIdentifier != nil && DebugOverrides.current == nil
    }

    static func requestAuthorization() async -> Bool {
        guard isAvailable else { return false }
        do {
            return try await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])
        } catch {
            return false
        }
    }

    static func scheduleDailyReminder(enabled: Bool, hour: Int, minute: Int, dueCount: Int) async {
        guard isAvailable else { return }
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: [reminderIdentifier])

        guard enabled, dueCount > 0 else { return }

        let content = UNMutableNotificationContent()
        content.title = "Nuance"
        content.body = "Bạn có \(dueCount) thẻ đến hạn ôn hôm nay — dành vài phút nhẹ nhàng nhé."
        content.sound = .default

        var components = DateComponents()
        components.hour = hour
        components.minute = minute
        let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: true)
        let request = UNNotificationRequest(identifier: reminderIdentifier, content: content, trigger: trigger)
        try? await center.add(request)
    }
}
