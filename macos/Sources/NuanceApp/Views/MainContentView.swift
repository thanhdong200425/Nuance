import SwiftData
import SwiftUI

enum NuanceTab: String, CaseIterable, Identifiable {
    case lookup = "Tra cứu"
    case review = "Ôn tập"
    case library = "Kho từ"
    case settings = "Cài đặt"

    var id: String { rawValue }

    var symbolName: String {
        switch self {
        case .lookup: return "magnifyingglass"
        case .review: return "rectangle.stack"
        case .library: return "books.vertical"
        case .settings: return "gearshape"
        }
    }
}

struct MainContentView: View {
    @State private var selectedTab: NuanceTab = .lookup
    @State private var queryText = ""
    @State private var serverBaseURL = "http://localhost:8787"
    @State private var reminderTime: Date = {
        var components = DateComponents()
        components.hour = 7
        components.minute = 0
        return Calendar.current.date(from: components) ?? .now
    }()
    @State private var dailyCardCap = 15

    @Query private var savedCards: [CardEntity]

    var body: some View {
        NavigationSplitView {
            List(NuanceTab.allCases, selection: $selectedTab) { tab in
                Label(tab.rawValue, systemImage: tab.symbolName)
                    .tag(tab)
            }
            .listStyle(.sidebar)
            .navigationTitle("Nuance")
        } detail: {
            ZStack {
                WarmEditorialTheme.background.ignoresSafeArea()
                switch selectedTab {
                case .lookup:
                    lookupPlaceholder
                case .review:
                    reviewPlaceholder
                case .library:
                    libraryPlaceholder
                case .settings:
                    settingsView
                }
            }
        }
        .tint(WarmEditorialTheme.accent)
        .frame(minWidth: 760, minHeight: 520)
    }

    private var lookupPlaceholder: some View {
        VStack(alignment: .leading, spacing: 20) {
            VStack(alignment: .leading, spacing: 6) {
                Text("Tra cứu theo ngữ cảnh")
                    .font(WarmEditorialTheme.headwordFont(size: 28))
                    .foregroundStyle(WarmEditorialTheme.ink)
                Text("Hỏi khái niệm Việt → Anh, tình huống giao tiếp, hoặc dán cụm từ tiếng Anh vừa bắt gặp.")
                    .font(WarmEditorialTheme.bodyFont(size: 13))
                    .foregroundStyle(WarmEditorialTheme.muted)
            }

            HStack(spacing: 10) {
                Image(systemName: "magnifyingglass")
                    .foregroundStyle(WarmEditorialTheme.accent)
                TextField("Ví dụ: sự tiện lợi trong tiếng anh là gì…", text: $queryText)
                    .textFieldStyle(.plain)
                    .font(WarmEditorialTheme.bodyFont(size: 15))
                Text("⌘⇧Space")
                    .font(WarmEditorialTheme.monoFont(size: 11))
                    .foregroundStyle(WarmEditorialTheme.muted)
                    .padding(.horizontal, 6)
                    .padding(.vertical, 3)
                    .background(WarmEditorialTheme.surfaceSecondary)
                    .clipShape(RoundedRectangle(cornerRadius: 6))
            }
            .padding(14)
            .background(WarmEditorialTheme.surface)
            .overlay(
                RoundedRectangle(cornerRadius: WarmEditorialTheme.cardCornerRadius)
                    .stroke(WarmEditorialTheme.border, lineWidth: 1)
            )
            .clipShape(RoundedRectangle(cornerRadius: WarmEditorialTheme.cardCornerRadius))

            VStack(alignment: .leading, spacing: 8) {
                Text("hassle-free")
                    .font(WarmEditorialTheme.headwordFont(size: 22))
                    .foregroundStyle(WarmEditorialTheme.ink)
                Text("/ˈhæs.əl friː/ · adj · Tự nhiên / Gọn nhẹ")
                    .font(WarmEditorialTheme.monoFont(size: 12))
                    .foregroundStyle(WarmEditorialTheme.muted)
                Text("Thẻ mẫu minh họa — kết nối Cloudflare Workers backend để tra cứu trực tiếp bằng Gemini API / Claude Haiku.")
                    .font(WarmEditorialTheme.bodyFont(size: 13))
                    .foregroundStyle(WarmEditorialTheme.ink)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(16)
            .background(WarmEditorialTheme.surface)
            .overlay(
                RoundedRectangle(cornerRadius: WarmEditorialTheme.cardCornerRadius)
                    .stroke(WarmEditorialTheme.border, lineWidth: 1)
            )
            .clipShape(RoundedRectangle(cornerRadius: WarmEditorialTheme.cardCornerRadius))

            Spacer()
        }
        .padding(28)
    }

    private var reviewPlaceholder: some View {
        VStack(spacing: 12) {
            Text("Ôn tập FSRS (Tầng 1 & Apply)")
                .font(WarmEditorialTheme.headwordFont(size: 24))
                .foregroundStyle(WarmEditorialTheme.ink)
            Text("Giới hạn nhẹ nhàng: tối đa \(dailyCardCap) thẻ/ngày · Offline-first với SwiftData.")
                .font(WarmEditorialTheme.bodyFont(size: 13))
                .foregroundStyle(WarmEditorialTheme.muted)
        }
        .padding(28)
    }

    private var libraryPlaceholder: some View {
        VStack(spacing: 12) {
            Text("Kho từ đã lưu (\(savedCards.count))")
                .font(WarmEditorialTheme.headwordFont(size: 24))
                .foregroundStyle(WarmEditorialTheme.ink)
            Text("Lưu 1 chạm không cần Deck — AI tự gắn tag #Work, #Casual, #Idiom…")
                .font(WarmEditorialTheme.bodyFont(size: 13))
                .foregroundStyle(WarmEditorialTheme.muted)
        }
        .padding(28)
    }

    private var settingsView: some View {
        Form {
            Section("Nhịp ôn tập hàng ngày") {
                DatePicker("Giờ nhắc ôn (mặc định 07:00 AM)", selection: $reminderTime, displayedComponents: .hourAndMinute)
                Stepper("Tối đa \(dailyCardCap) thẻ / ngày", value: $dailyCardCap, in: 5...50, step: 5)
            }

            Section("Kết nối Backend") {
                TextField("API Base URL", text: $serverBaseURL)
                Text("Personal Bearer Token sẽ được lưu an toàn trong macOS Keychain ở bước triển khai.")
                    .font(WarmEditorialTheme.bodyFont(size: 12))
                    .foregroundStyle(WarmEditorialTheme.muted)
            }
        }
        .formStyle(.grouped)
        .padding()
    }
}
