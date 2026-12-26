import SwiftUI

struct LookupView: View {
    @Environment(AppSession.self) private var session

    var body: some View {
        @Bindable var session = session
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                VStack(alignment: .leading, spacing: 6) {
                    Text("Tra cứu theo ngữ cảnh")
                        .font(WarmEditorialTheme.headwordFont(size: 28))
                        .foregroundStyle(WarmEditorialTheme.ink)
                    Text("Hỏi khái niệm Việt → Anh, tình huống giao tiếp, hoặc dán cụm từ tiếng Anh vừa bắt gặp.")
                        .font(WarmEditorialTheme.bodyFont(size: 13))
                        .foregroundStyle(WarmEditorialTheme.muted)
                }

                SearchBar(
                    text: $session.queryText,
                    placeholder: "Ví dụ: sự tiện lợi trong tiếng anh là gì…",
                    hotkeyHint: session.settings.hotkey.display,
                    isLoading: session.lookupPhase == .loading
                ) {
                    Task { await session.performLookup() }
                }

                LookupResultsView()
            }
            .padding(28)
        }
        .onAppear {
            consumePendingQuery()
        }
        .onChange(of: session.pendingHandoffQuery) { _, _ in
            consumePendingQuery()
        }
    }

    private func consumePendingQuery() {
        guard let query = session.pendingHandoffQuery else { return }
        session.pendingHandoffQuery = nil
        if session.lookupResult?.query == query {
            return
        }
        Task { await session.performLookup(query: query) }
    }
}
