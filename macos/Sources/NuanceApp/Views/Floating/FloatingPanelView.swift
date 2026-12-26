import SwiftUI

struct FloatingPanelView: View {
    @Environment(AppSession.self) private var session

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
                placeholder: "Look up a phrase…",
                hotkeyHint: nil,
                isLoading: session.lookupPhase == .loading
            ) {
                Task { await session.performLookup() }
            }

            ScrollView {
                LookupResultsView()
            }

            HStack {
                Spacer()
                Button("Open in Nuance") {
                    session.openMainWindow(tab: .lookup, query: session.queryText)
                }
                .buttonStyle(.borderedProminent)
                .tint(WarmEditorialTheme.accent)
            }
        }
        .padding(18)
        .background(WarmEditorialTheme.background)
        .frame(minWidth: 520, minHeight: 460)
    }
}
