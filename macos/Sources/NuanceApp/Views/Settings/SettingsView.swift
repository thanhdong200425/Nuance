import NuanceCore
import SwiftUI

struct SettingsView: View {
    @Environment(AppSession.self) private var session

    var body: some View {
        @Bindable var session = session
        Form {
            Section("Nhịp ôn tập nhẹ nhàng") {
                Stepper(
                    "Tối đa \(session.settings.dailyCardCap) thẻ / ngày",
                    value: $session.settings.dailyCardCap,
                    in: 1...50
                )
                Toggle("Nhắc ôn mỗi ngày", isOn: $session.settings.reminderEnabled)
                if session.settings.reminderEnabled {
                    DatePicker(
                        "Giờ nhắc",
                        selection: reminderDateBinding,
                        displayedComponents: .hourAndMinute
                    )
                }
                Text("Mặc định 07:00 AM. Chỉ nhắc lịch sự khi còn thẻ đến hạn — không làm streak áp lực.")
                    .font(WarmEditorialTheme.bodyFont(size: 12))
                    .foregroundStyle(WarmEditorialTheme.muted)
            }

            Section("Kết nối Backend (Cloudflare Workers)") {
                TextField("API Base URL", text: $session.settings.baseURLString)
                SecureField("Personal Bearer Token", text: $session.tokenDraft)
                HStack {
                    Text(session.hasStoredToken
                        ? "Token đang được lưu an toàn trong macOS Keychain."
                        : "Token được lưu trong macOS Keychain, không lưu vào UserDefaults.")
                        .font(WarmEditorialTheme.bodyFont(size: 12))
                        .foregroundStyle(WarmEditorialTheme.muted)
                    Spacer()
                    if session.hasStoredToken {
                        Button("Xóa token", role: .destructive) {
                            Task { await session.clearToken() }
                        }
                        .buttonStyle(.borderless)
                    }
                }
                HStack {
                    Button("Lưu cấu hình") {
                        Task {
                            await session.persistSettings(tokenInput: session.tokenDraft)
                        }
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(WarmEditorialTheme.accent)
                    Button("Kiểm tra kết nối") {
                        Task { await session.testConnection() }
                    }
                    Button("Đồng bộ ngay") {
                        Task { await session.syncIfPossible() }
                    }
                    .disabled(session.isSyncing || !session.hasStoredToken)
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

            Section("Phát âm & Giao diện") {
                Picker("Giọng đọc mặc định", selection: $session.settings.preferredAccent) {
                    Text("US · Elara").tag(NuanceAccent.us)
                    Text("UK · Eldrin").tag(NuanceAccent.uk)
                }
                Picker("Chế độ màu", selection: $session.settings.themeMode) {
                    ForEach(AppThemeMode.allCases) { mode in
                        Text(mode.label).tag(mode)
                    }
                }
                .pickerStyle(.segmented)
            }

            Section("Phím tắt toàn cục") {
                HotkeyRecorderView(binding: $session.settings.hotkey)
                if let hotkeyError = session.hotkeyError {
                    Text(hotkeyError)
                        .font(WarmEditorialTheme.bodyFont(size: 12))
                        .foregroundStyle(WarmEditorialTheme.accent)
                } else {
                    Text("Gọi nhanh ô tra cứu nổi từ mọi ứng dụng. Mặc định ⌘⇧Space.")
                        .font(WarmEditorialTheme.bodyFont(size: 12))
                        .foregroundStyle(WarmEditorialTheme.muted)
                }
            }
        }
        .formStyle(.grouped)
        .padding()
        .background(WarmEditorialTheme.background)
        .onChange(of: session.settings.dailyCardCap) { _, _ in session.applyPreferences() }
        .onChange(of: session.settings.reminderEnabled) { _, _ in session.applyPreferences() }
        .onChange(of: session.settings.reminderHour) { _, _ in session.applyPreferences() }
        .onChange(of: session.settings.reminderMinute) { _, _ in session.applyPreferences() }
        .onChange(of: session.settings.preferredAccent) { _, _ in session.applyPreferences() }
        .onChange(of: session.settings.themeMode) { _, _ in session.applyPreferences() }
        .onChange(of: session.settings.hotkey) { _, _ in session.applyPreferences() }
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
