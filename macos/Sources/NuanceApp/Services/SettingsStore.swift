import Foundation
import NuanceCore

struct AppSettings: Equatable {
    var baseURLString: String
    var dailyCardCap: Int
    var reminderHour: Int
    var reminderMinute: Int
    var preferredAccent: NuanceAccent
    var hotkey: HotkeyBinding

    static let `default` = AppSettings(
        baseURLString: "http://localhost:8787",
        dailyCardCap: DailyReviewQueue.defaultDailyCap,
        reminderHour: 7,
        reminderMinute: 0,
        preferredAccent: .us,
        hotkey: .default
    )
}

enum SettingsStore {
    private static var defaults: UserDefaults { .standard }
    private static let baseURLKey = "nuance.baseURL"
    private static let dailyCapKey = "nuance.dailyCardCap"
    private static let reminderHourKey = "nuance.reminderHour"
    private static let reminderMinuteKey = "nuance.reminderMinute"
    private static let accentKey = "nuance.preferredAccent"
    private static let hotkeyKey = "nuance.hotkey"

    static func load() -> AppSettings {
        var settings = AppSettings.default
        if let url = defaults.string(forKey: baseURLKey), !url.isEmpty {
            settings.baseURLString = url
        }
        let cap = defaults.object(forKey: dailyCapKey) as? Int
        if let cap, cap > 0 {
            settings.dailyCardCap = cap
        }
        if defaults.object(forKey: reminderHourKey) != nil {
            settings.reminderHour = defaults.integer(forKey: reminderHourKey)
        }
        if defaults.object(forKey: reminderMinuteKey) != nil {
            settings.reminderMinute = defaults.integer(forKey: reminderMinuteKey)
        }
        if let raw = defaults.string(forKey: accentKey), let accent = NuanceAccent(rawValue: raw) {
            settings.preferredAccent = accent
        }
        if let data = defaults.data(forKey: hotkeyKey),
           let hotkey = try? JSONDecoder().decode(HotkeyBinding.self, from: data) {
            settings.hotkey = hotkey
        }
        return settings
    }

    static func save(_ settings: AppSettings) {
        defaults.set(settings.baseURLString, forKey: baseURLKey)
        defaults.set(settings.dailyCardCap, forKey: dailyCapKey)
        defaults.set(settings.reminderHour, forKey: reminderHourKey)
        defaults.set(settings.reminderMinute, forKey: reminderMinuteKey)
        defaults.set(settings.preferredAccent.rawValue, forKey: accentKey)
        if let data = try? JSONEncoder().encode(settings.hotkey) {
            defaults.set(data, forKey: hotkeyKey)
        }
    }
}
