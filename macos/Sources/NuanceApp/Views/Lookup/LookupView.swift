import NuanceCore
import SwiftUI

struct LookupView: View {
    @Environment(AppSession.self) private var session
    @FocusState private var isSearchFocused: Bool

    private var isIdle: Bool { session.lookupPhase == .idle }

    var body: some View {
        @Bindable var session = session
        ScrollView {
            VStack(spacing: 14) {
                if isIdle {
                    Text("Bạn muốn nói gì bằng tiếng Anh?")
                        .font(WarmEditorialTheme.bodyFont(size: 29, weight: .bold))
                        .foregroundStyle(WarmEditorialTheme.ink)
                        .multilineTextAlignment(.center)
                        .padding(.top, 132)
                        .padding(.bottom, 12)
                }

                SearchBar(
                    text: $session.queryText,
                    hint: hint,
                    isLoading: session.lookupPhase == .loading,
                    focus: $isSearchFocused,
                    onSubmit: search
                )

                if isIdle {
                    LookupExamples { example in
                        session.queryText = example
                        search()
                    }
                } else {
                    LookupResultsView(onRetry: search)
                }
            }
            .frame(maxWidth: 720)
            .padding(.horizontal, 40)
            .padding(.top, 14)
            .padding(.bottom, 28)
            .frame(maxWidth: .infinity)
        }
        .background {
            Button("Tìm từ khác") { isSearchFocused = true }
                .keyboardShortcut("f", modifiers: .command)
                .hidden()
        }
        .onAppear {
            isSearchFocused = isIdle
            consumePendingQuery()
        }
        .onChange(of: session.pendingHandoffQuery) { _, _ in consumePendingQuery() }
    }

    private var hint: String? {
        guard session.lookupPhase == .loaded, let result = session.lookupResult,
              result.query == session.queryText else {
            return isIdle ? session.settings.hotkey.display : nil
        }
        switch result.mode {
        case .viConcept: return "Khái niệm Việt sang Anh"
        case .viSituation: return "Tình huống giao tiếp"
        case .enExplain: return "Giải thích cụm tiếng Anh"
        }
    }

    private func search() {
        // Leaving the text field lets the arrow keys move along the scale.
        isSearchFocused = false
        Task { await session.performLookup() }
    }

    private func consumePendingQuery() {
        guard let query = session.pendingHandoffQuery else { return }
        session.pendingHandoffQuery = nil
        if session.lookupResult?.query == query { return }
        Task { await session.performLookup(query: query) }
    }
}

private struct LookupExamples: View {
    var onPick: (String) -> Void

    private let examples = [
        ("Tìm từ đúng ý", "sự tiện lợi"),
        ("Nói trong tình huống", "xin dời lịch họp sang tuần sau vì chưa chuẩn bị kịp"),
        ("Hiểu cụm tiếng Anh", "bite the bullet")
    ]

    var body: some View {
        VStack(spacing: 0) {
            ForEach(examples, id: \.1) { title, query in
                ExampleRow(title: title, query: query) { onPick(query) }
            }
        }
    }
}

private struct ExampleRow: View {
    let title: String
    let query: String
    var action: () -> Void

    @State private var isHovered = false

    var body: some View {
        Button(action: action) {
            HStack(alignment: .firstTextBaseline, spacing: 14) {
                Text(title)
                    .foregroundStyle(WarmEditorialTheme.muted)
                    .frame(width: 160, alignment: .leading)
                Text(query)
                    .foregroundStyle(WarmEditorialTheme.ink)
                    .multilineTextAlignment(.leading)
                Spacer(minLength: 0)
            }
            .font(WarmEditorialTheme.bodyFont(size: 14))
            .padding(.horizontal, 20)
            .padding(.vertical, 11)
            .background(
                WarmEditorialTheme.ink.opacity(isHovered ? 0.07 : 0),
                in: RoundedRectangle(cornerRadius: 16, style: .continuous)
            )
            .contentShape(Rectangle())
        }
        .buttonStyle(PressableStyle())
        .onHover { isHovered = $0 }
    }
}
