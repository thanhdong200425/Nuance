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
    @Environment(AppSession.self) private var session

    var body: some View {
        @Bindable var session = session
        NavigationSplitView {
            List(NuanceTab.allCases, selection: $session.selectedTab) { tab in
                Label(tab.rawValue, systemImage: tab.symbolName)
                    .tag(tab)
            }
            .listStyle(.sidebar)
            .navigationTitle("Nuance")
        } detail: {
            ZStack {
                WarmEditorialTheme.background.ignoresSafeArea()
                switch session.selectedTab {
                case .lookup:
                    LookupView()
                case .review:
                    ReviewView()
                case .library:
                    LibraryView()
                case .settings:
                    SettingsView()
                }
            }
        }
        .tint(WarmEditorialTheme.accent)
        .frame(minWidth: 760, minHeight: 520)
    }
}
