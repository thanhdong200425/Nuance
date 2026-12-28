import SwiftUI

enum NuanceTab: String, CaseIterable, Identifiable {
    case lookup = "Tra cứu"
    case review = "Ôn tập"
    case library = "Kho từ"

    var id: String { rawValue }

    var symbolName: String {
        switch self {
        case .lookup: return "magnifyingglass"
        case .review: return "rectangle.stack"
        case .library: return "books.vertical"
        }
    }

    /// ⌘1, ⌘2, ⌘3 in the menu bar.
    var shortcut: KeyEquivalent {
        switch self {
        case .lookup: return "1"
        case .review: return "2"
        case .library: return "3"
        }
    }
}

struct MainContentView: View {
    @Environment(AppSession.self) private var session

    var body: some View {
        ZStack {
            WarmEditorialTheme.background.ignoresSafeArea()
            switch session.selectedTab {
            case .lookup: LookupView()
            case .review: ReviewView()
            case .library: LibraryView()
            }
        }
        .toolbar {
            ToolbarItem(placement: .principal) { NavigationPill() }
            ToolbarItem(placement: .primaryAction) {
                SettingsLink {
                    Label("Cài đặt", systemImage: "slider.horizontal.3")
                }
                .help("Cài đặt")
            }
        }
        .toolbar(removing: .title)
        .toolbarBackground(.hidden, for: .windowToolbar)
        .tint(WarmEditorialTheme.saved)
        .frame(minWidth: 820, minHeight: 600)
    }
}

private struct NavigationPill: View {
    @Environment(AppSession.self) private var session
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Namespace private var thumb

    var body: some View {
        HStack(spacing: 0) {
            ForEach(NuanceTab.allCases) { tab in
                let isCurrent = session.selectedTab == tab
                Button {
                    withAnimation(reduceMotion ? nil : WarmEditorialTheme.spring) { session.selectedTab = tab }
                } label: {
                    HStack(spacing: 7) {
                        Image(systemName: tab.symbolName)
                        Text(tab.rawValue)
                        if tab == .review, session.totalDueBadgeCount > 0 {
                            Text("\(session.totalDueBadgeCount)")
                                .font(WarmEditorialTheme.bodyFont(size: 11.5, weight: .bold))
                                .foregroundStyle(WarmEditorialTheme.onStrong)
                                .padding(.horizontal, 6)
                                .frame(minWidth: 19, minHeight: 18)
                                .background(WarmEditorialTheme.accent, in: Capsule())
                                .accessibilityLabel("\(session.totalDueBadgeCount) thẻ đến hạn")
                        }
                    }
                    .font(WarmEditorialTheme.bodyFont(size: 13.5, weight: isCurrent ? .semibold : .medium))
                    .foregroundStyle(isCurrent ? WarmEditorialTheme.ink : WarmEditorialTheme.muted)
                    .padding(.horizontal, 15)
                    .frame(height: 30)
                    .background {
                        if isCurrent {
                            Capsule()
                                .fill(WarmEditorialTheme.ink.opacity(0.11))
                                .matchedGeometryEffect(id: "thumb", in: thumb)
                        }
                    }
                    .contentShape(Capsule())
                }
                .buttonStyle(PressableStyle())
                .accessibilityAddTraits(isCurrent ? .isSelected : [])
            }
        }
        .padding(3)
        // The toolbar does not measure again when the count appears, so text would be cut to "Ôn…".
        .fixedSize()
        .toolbarSurface(in: Capsule())
    }
}
