import NuanceCore
import SwiftUI

struct SettingsView: View {
    @Environment(AppSession.self) private var session

    var body: some View {
        @Bindable var session = session
        Form {
            Section("Daily rhythm") {
                Stepper("Up to \(session.settings.dailyCardCap) cards / day", value: $session.settings.dailyCardCap, in: 1...50)
                DatePicker(
                    "Reminder",
                    selection: reminderDateBinding,
                    displayedComponents: .hourAndMinute
                )
                Text("Default 07:00 AM. No streak pressure — just a quiet nudge.")
                    .font(WarmEditorialTheme.bodyFont(size: 12))
                    .foregroundStyle(WarmEditorialTheme.muted)
            }

            Section("Backend") {
                TextField("API Base URL", text: $session.settings.baseURLString)
                SecureField("Personal Bearer Token", text: $session.tokenDraft)
                Text(session.hasStoredToken ? "Token is stored in the macOS Keychain." : "Token is saved to the Keychain, never UserDefaults.")
                    .font(WarmEditorialTheme.bodyFont(size: 12))
                    .foregroundStyle(WarmEditorialTheme.muted)
                Picker("Accent", selection: $session.settings.preferredAccent) {
                    Text("US").tag(NuanceAccent.us)
                    Text("UK").tag(NuanceAccent.uk)
                }
                HStack {
                    Button("Save settings") {
                        Task {
                            await session.persistSettings(tokenInput: session.tokenDraft)
                        }
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(WarmEditorialTheme.accent)
                    Button("Test connection") {
                        Task { await session.testConnection() }
                    }
                    Button("Sync now") {
                        Task { await session.syncIfPossible() }
                    }
                }
                if let health = session.healthMessage {
                    Text(health)
                        .font(WarmEditorialTheme.bodyFont(size: 12))
                        .foregroundStyle(WarmEditorialTheme.muted)
                }
                if let sync = session.syncMessage {
                    Text(sync)
                        .font(WarmEditorialTheme.bodyFont(size: 12))
                        .foregroundStyle(WarmEditorialTheme.muted)
                }
            }

            Section("Global hotkey") {
                HotkeyRecorderView(binding: $session.settings.hotkey)
                Text("Summon the floating lookup panel from anywhere. Default ⌘⇧Space.")
                    .font(WarmEditorialTheme.bodyFont(size: 12))
                    .foregroundStyle(WarmEditorialTheme.muted)
            }
        }
        .formStyle(.grouped)
        .padding()
        .background(WarmEditorialTheme.background)
    }

    private var reminderDateBinding: Binding<Date> {
        Binding(
            get: {
                var components = DateComponents()
                components.hour = session.settings.reminderHour
                components.minute = session.settings.reminderMinute
                return Calendar.current.date(from: components) ?? .now
            },
            set: { date in
                let comps = Calendar.current.dateComponents([.hour, .minute], from: date)
                session.settings.reminderHour = comps.hour ?? 7
                session.settings.reminderMinute = comps.minute ?? 0
            }
        )
    }
}
