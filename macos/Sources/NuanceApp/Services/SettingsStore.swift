import Foundation
import NuanceCore
import SwiftUI

enum AppThemeMode: String, Codable, CaseIterable, Sendable, Identifiable {
    case system
    case light
    case dark

    var id: String { rawValue }

    var label: String {
        switch self {
        case .system: return "Hệ thống"
        case .light: return "Giấy ấm"
        case .dark: return "Than ấm"
        }
    }

    var colorScheme: ColorScheme? {
        switch self {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
        }
    }
}

struct AppSettings: Equatable, Sendable {
    static let defaultAPIBaseURL = "https://nuance-api.thanhdong200425.workers.dev"

    var baseURLString: String
    var dailyCardCap: Int
    var reminderEnabled: Bool
    var reminderHour: Int
    var reminderMinute: Int
    var preferredAccent: NuanceAccent
    var themeMode: AppThemeMode
    var hotkey: HotkeyBinding

    static let `default` = AppSettings(
        baseURLString: defaultAPIBaseURL,
        dailyCardCap: DailyReviewQueue.defaultDailyCap,
        reminderEnabled: true,
        reminderHour: 7,
        reminderMinute: 0,
        preferredAccent: .us,
        themeMode: .system,
        hotkey: .default
    )
}

enum SettingsStore {
    private static var defaults: UserDefaults { .standard }
    private static let baseURLKey = "nuance.baseURL"
    private static let dailyCapKey = "nuance.dailyCardCap"
    private static let reminderEnabledKey = "nuance.reminderEnabled"
    private static let reminderHourKey = "nuance.reminderHour"
    private static let reminderMinuteKey = "nuance.reminderMinute"
    private static let accentKey = "nuance.preferredAccent"
    private static let themeModeKey = "nuance.themeMode"
    private static let hotkeyKey = "nuance.hotkey"

    static func load() -> AppSettings {
        var settings = AppSettings.default
        if let url = defaults.string(forKey: baseURLKey), !url.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            settings.baseURLString = url
        }
        let cap = defaults.object(forKey: dailyCapKey) as? Int
        if let cap, cap > 0 {
            settings.dailyCardCap = cap
        }
        if defaults.object(forKey: reminderEnabledKey) != nil {
            settings.reminderEnabled = defaults.bool(forKey: reminderEnabledKey)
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
        if let raw = defaults.string(forKey: themeModeKey), let mode = AppThemeMode(rawValue: raw) {
            settings.themeMode = mode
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
        defaults.set(settings.reminderEnabled, forKey: reminderEnabledKey)
        defaults.set(settings.reminderHour, forKey: reminderHourKey)
        defaults.set(settings.reminderMinute, forKey: reminderMinuteKey)
        defaults.set(settings.preferredAccent.rawValue, forKey: accentKey)
        defaults.set(settings.themeMode.rawValue, forKey: themeModeKey)
        if let data = try? JSONEncoder().encode(settings.hotkey) {
            defaults.set(data, forKey: hotkeyKey)
        }
    }
}
