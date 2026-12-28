import NuanceCore
import SwiftUI

struct SettingsView: View {
    @Environment(AppSession.self) private var session
    @State private var showsConnection = false

    var body: some View {
        @Bindable var session = session
        Form {
            Section("Ôn tập") {
                Stepper(value: $session.settings.dailyCardCap, in: 1...50) {
                    LabeledContent("Số thẻ tối đa mỗi ngày", value: "\(session.settings.dailyCardCap)")
                }
                Toggle("Nhắc ôn mỗi ngày", isOn: $session.settings.reminderEnabled)
                if session.settings.reminderEnabled {
                    DatePicker("Giờ nhắc", selection: reminderDateBinding, displayedComponents: .hourAndMinute)
                    note("Nhắc hằng ngày và gửi thông báo khi có hơn 5 thẻ đến hạn (Từ vựng + Writing).")
                }
            }

            Section("Giọng đọc và giao diện") {
                Picker("Giọng đọc", selection: $session.settings.preferredAccent) {
                    Text("Mỹ").tag(NuanceAccent.us)
                    Text("Anh").tag(NuanceAccent.uk)
                }
                .pickerStyle(.segmented)
                Picker("Chế độ màu", selection: $session.settings.themeMode) {
                    ForEach(AppThemeMode.allCases) { Text($0.label).tag($0) }
                }
                .pickerStyle(.segmented)
            }

            Section("Panel tra nhanh") {
                LabeledContent("Phím tắt") { HotkeyRecorderView(binding: $session.settings.hotkey) }
                if let hotkeyError = session.hotkeyError {
                    note(hotkeyError, color: WarmEditorialTheme.accent)
                } else {
                    note("Nhấn phím này ở bất kỳ app nào để tra từ.")
                }
            }

            Section("Máy chủ") {
                LabeledContent("Trạng thái") {
                    HStack(spacing: 8) {
                        Circle()
                            .fill(session.hasStoredToken ? WarmEditorialTheme.saved : WarmEditorialTheme.accent)
                            .frame(width: 9, height: 9)
                        Text(statusText)
                    }
                }
                DisclosureGroup("Địa chỉ và token", isExpanded: $showsConnection) {
                    TextField("Địa chỉ API", text: $session.settings.baseURLString)
                    SecureField("Personal Bearer Token", text: $session.tokenDraft)
                    note("Token được lưu trong macOS Keychain.")
                    HStack {
                        Button("Lưu") {
                            Task { await session.persistSettings(tokenInput: session.tokenDraft) }
                        }
                        .buttonStyle(.borderedProminent)
                        Button("Kiểm tra kết nối") {
                            Task { await session.testConnection() }
                        }
                        Spacer()
                        if session.hasStoredToken {
                            Button("Xóa token", role: .destructive) {
                                Task { await session.clearToken() }
                            }
                        }
                    }
                    if let health = session.healthMessage { note(health) }
                }
                Button("Đồng bộ ngay") {
                    Task { await session.syncIfPossible() }
                }
                .disabled(session.isSyncing || !session.hasStoredToken)
            }
        }
        .formStyle(.grouped)
        .scrollContentBackground(.hidden)
        .background(WarmEditorialTheme.background)
        .tint(WarmEditorialTheme.saved)
        .onAppear { showsConnection = !session.hasStoredToken }
        .onChange(of: session.settings.dailyCardCap) { _, _ in session.applyPreferences() }
        .onChange(of: session.settings.reminderEnabled) { _, _ in session.applyPreferences() }
        .onChange(of: session.settings.reminderHour) { _, _ in session.applyPreferences() }
        .onChange(of: session.settings.reminderMinute) { _, _ in session.applyPreferences() }
        .onChange(of: session.settings.preferredAccent) { _, _ in session.applyPreferences() }
        .onChange(of: session.settings.themeMode) { _, _ in session.applyPreferences() }
        .onChange(of: session.settings.hotkey) { _, _ in session.applyPreferences() }
    }

    private var statusText: String {
        if !session.hasStoredToken { return "Chưa có token" }
        if session.isSyncing { return "Đang đồng bộ…" }
        return session.syncMessage ?? "Chưa đồng bộ"
    }

    private func note(_ text: String, color: Color = WarmEditorialTheme.muted) -> some View {
        Text(text)
            .font(WarmEditorialTheme.bodyFont(size: 12.5))
            .foregroundStyle(color)
            .fixedSize(horizontal: false, vertical: true)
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
