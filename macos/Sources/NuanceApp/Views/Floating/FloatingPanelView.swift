import SwiftUI

struct FloatingPanelView: View {
    @Environment(AppSession.self) private var session
    @Environment(\.openWindow) private var openWindow
    @FocusState private var isSearchFocused: Bool

    var body: some View {
        @Bindable var session = session
        VStack(alignment: .leading, spacing: 14) {
            HStack {
                Text("Nuance")
                    .font(WarmEditorialTheme.headwordFont(size: 20))
                    .foregroundStyle(WarmEditorialTheme.ink)
                Spacer()
                Text(session.settings.hotkey.display)
                    .font(WarmEditorialTheme.monoFont(size: 11))
                    .foregroundStyle(WarmEditorialTheme.muted)
            }

            SearchBar(
                text: $session.queryText,
                placeholder: "Tra nhanh cụm từ hoặc tình huống…",
                hotkeyHint: nil,
                isLoading: session.lookupPhase == .loading,
                focusBinding: $isSearchFocused
            ) {
                Task { await session.performLookup() }
            }

            ScrollView {
                LookupResultsView()
            }

            HStack {
                Text("Nhấn Esc để đóng")
                    .font(WarmEditorialTheme.bodyFont(size: 11))
                    .foregroundStyle(WarmEditorialTheme.muted)
                Spacer()
                Button("Mở trong Nuance") {
                    let query = session.queryText
                    session.dismissFloatingPanel()
                    openWindow(id: "nuance-main")
                    session.openMainWindow(tab: .lookup, query: query)
                }
                .buttonStyle(.borderedProminent)
                .tint(WarmEditorialTheme.accent)
            }
        }
        .padding(18)
        .background(WarmEditorialTheme.background)
        .preferredColorScheme(session.settings.themeMode.colorScheme)
        .frame(minWidth: 520, minHeight: 460)
        .onAppear {
            DispatchQueue.main.async {
                isSearchFocused = true
            }
        }
        .onChange(of: session.floatingPanelActivationCount) { _, _ in
            DispatchQueue.main.async {
                isSearchFocused = true
            }
        }
    }
}
