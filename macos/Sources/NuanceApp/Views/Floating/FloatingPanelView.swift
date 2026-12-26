import NuanceCore
import SwiftUI

/// Quick lookup from any app. The keyboard focus stays in the search field:
/// arrows choose a result, Return saves it, Command-Return opens the main window.
struct FloatingPanelView: View {
    @Environment(AppSession.self) private var session
    @Environment(\.openWindow) private var openWindow
    @FocusState private var isSearchFocused: Bool

    static let size = CGSize(width: 700, height: 600)

    private var query: String { session.queryText.trimmingCharacters(in: .whitespacesAndNewlines) }

    private var candidates: [LookupCandidate] {
        guard session.lookupPhase == .loaded else { return [] }
        return session.lookupResult?.candidates.sortedByLevel ?? []
    }

    /// True when the results belong to the text in the field. Return saves only then.
    private var showsCurrentResult: Bool {
        !candidates.isEmpty && session.lookupResult?.query == query
    }

    var body: some View {
        @Bindable var session = session
        let shape = RoundedRectangle(cornerRadius: 30, style: .continuous)

        VStack(spacing: 0) {
            HStack(spacing: 14) {
                Image(systemName: "magnifyingglass")
                    .font(.system(size: 19, weight: .medium))
                TextField("Tra nhanh", text: $session.queryText, prompt: Text("Bạn muốn nói gì bằng tiếng Anh?"))
                    .textFieldStyle(.plain)
                    .labelsHidden()
                    .font(WarmEditorialTheme.bodyFont(size: 20))
                    .focused($isSearchFocused)
                    .onSubmit(submit)
                    .onKeyPress(.downArrow) { move(1) }
                    .onKeyPress(.upArrow) { move(-1) }
                if session.lookupPhase == .loading { ProgressView().controlSize(.small) }
            }
            .foregroundStyle(WarmEditorialTheme.ink)
            .padding(.horizontal, 24)
            .frame(height: 64)

            results

            if session.lookupPhase != .idle { footer }
        }
        .frame(width: 640)
        // Liquid Glass alone is too clear for text over a busy app, so tint it with the app background.
        .background(WarmEditorialTheme.background.opacity(0.62), in: shape)
        .glassSurface(in: shape)
        .clipShape(shape)
        .shadow(color: .black.opacity(0.28), radius: 22, y: 12)
        .padding(.top, 14)
        .frame(width: Self.size.width, height: Self.size.height, alignment: .top)
        .preferredColorScheme(session.settings.themeMode.colorScheme)
        .onAppear(perform: focusSearch)
        .onChange(of: session.floatingPanelActivationCount) { _, _ in focusSearch() }
    }

    @ViewBuilder
    private var results: some View {
        switch session.lookupPhase {
        case .idle, .loading:
            EmptyView()
        case .failed(let message):
            Text(session.hasStoredToken ? message : "Chưa có token. Mở Nuance, vào Cài đặt và dán Personal Bearer Token.")
                .font(WarmEditorialTheme.bodyFont(size: 14))
                .foregroundStyle(WarmEditorialTheme.accent)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 24)
                .padding(.bottom, 12)
        case .loaded:
            ScrollViewReader { proxy in
                ScrollView {
                    VStack(spacing: 2) {
                        ForEach(session.lookupResult?.situationSentences ?? []) { PanelSentenceRow(sentence: $0) }
                        ForEach(candidates) { candidate in
                            PanelResultRow(
                                candidate: candidate,
                                isSelected: candidate == session.selectedCandidate,
                                isSaved: session.isSaved(candidate)
                            ) {
                                session.selectedCandidateID = candidate.id
                            }
                            .id(candidate.id)
                        }
                    }
                    .padding(.horizontal, 10)
                }
                .scrollBounceBehavior(.basedOnSize)
                .frame(maxHeight: 440)
                .fixedSize(horizontal: false, vertical: true)
                .onChange(of: session.selectedCandidateID) { _, id in
                    if let id { proxy.scrollTo(id) }
                }
            }
        }
    }

    private var footer: some View {
        HStack(spacing: 20) {
            if showsCurrentResult { hint("⏎", "Lưu") } else { hint("⏎", "Tra") }
            hint("Esc", "Đóng")
            Spacer()
            Button(action: openInMainWindow) { hint("⌘⏎", "Mở trong Nuance") }
                .buttonStyle(.plain)
                .keyboardShortcut(.return, modifiers: .command)
        }
        .font(WarmEditorialTheme.bodyFont(size: 13))
        .foregroundStyle(WarmEditorialTheme.muted)
        .padding(.horizontal, 24)
        .padding(.top, 8)
        .padding(.bottom, 14)
    }

    private func hint(_ keys: String, _ title: String) -> some View {
        HStack(spacing: 7) {
            KeyHint(keys)
            Text(title)
        }
    }

    private func submit() {
        if showsCurrentResult {
            if let candidate = session.selectedCandidate { session.saveCandidate(candidate) }
        } else {
            Task { await session.performLookup() }
        }
        // Submitting ends editing. Take the focus back so the arrow keys keep working.
        focusSearch()
    }

    private func move(_ step: Int) -> KeyPress.Result {
        guard let selected = session.selectedCandidate,
              let index = candidates.firstIndex(of: selected) else { return .ignored }
        if candidates.indices.contains(index + step) {
            session.selectedCandidateID = candidates[index + step].id
        }
        return .handled
    }

    private func openInMainWindow() {
        let query = session.queryText
        session.dismissFloatingPanel()
        openWindow(id: "nuance-main")
        session.openMainWindow(tab: .lookup, query: query)
    }

    private func focusSearch() {
        DispatchQueue.main.async { isSearchFocused = true }
    }
}

private struct PanelSentenceRow: View {
    let sentence: SituationSentence

    var body: some View {
        let level = RegisterLevel(tone: sentence.tone)
        HStack(alignment: .center, spacing: 14) {
            LevelDot(level: level)
            HighlightedText(
                parts: SentenceTokens.parts(of: sentence.sentenceEn, phrases: sentence.highlightedPhrases),
                font: WarmEditorialTheme.englishFont(size: 15.5),
                highlightColor: WarmEditorialTheme.levelColor(level)
            )
            .textSelection(.enabled)
            Spacer(minLength: 0)
            AudioPlayButton(text: sentence.sentenceEn, tint: WarmEditorialTheme.levelColor(level))
        }
        .padding(.horizontal, 15)
        .padding(.vertical, 6)
    }
}

private struct PanelResultRow: View {
    let candidate: LookupCandidate
    let isSelected: Bool
    let isSaved: Bool
    var action: () -> Void

    var body: some View {
        let level = candidate.level
        let color = WarmEditorialTheme.levelColor(level)
        HStack(alignment: .top, spacing: 14) {
            LevelDot(level: level).padding(.top, isSelected ? 11 : 7)
            VStack(alignment: .leading, spacing: 5) {
                HStack(spacing: 10) {
                    Text(candidate.term)
                        .font(WarmEditorialTheme.englishFont(size: isSelected ? 22 : 17, weight: isSelected ? .bold : .semibold))
                        .foregroundStyle(isSelected ? color : WarmEditorialTheme.ink)
                    Spacer(minLength: 0)
                    if isSaved {
                        Text("Đã lưu").foregroundStyle(WarmEditorialTheme.muted)
                    }
                    Text(level?.label ?? candidate.register)
                        .fontWeight(.semibold)
                        .foregroundStyle(level == nil ? WarmEditorialTheme.muted : color)
                }
                .font(WarmEditorialTheme.bodyFont(size: 13))
                if isSelected {
                    HStack(alignment: .top, spacing: 12) {
                        VStack(alignment: .leading, spacing: 5) {
                            Text(candidate.nuanceVi)
                                .foregroundStyle(WarmEditorialTheme.ink)
                            Text(candidate.exampleEn)
                                .font(WarmEditorialTheme.englishFont(size: 14.5))
                                .foregroundStyle(WarmEditorialTheme.muted)
                            if let level {
                                Text(level.usageNote).foregroundStyle(color)
                            }
                        }
                        .fixedSize(horizontal: false, vertical: true)
                        Spacer(minLength: 0)
                        AudioPlayButton(text: candidate.term, tint: color)
                    }
                    .font(WarmEditorialTheme.bodyFont(size: 14))
                }
            }
        }
        .padding(.horizontal, 15)
        .padding(.vertical, 10)
        .background {
            if isSelected {
                let shape = RoundedRectangle(cornerRadius: 20, style: .continuous)
                shape.fill(WarmEditorialTheme.surface).overlay(shape.strokeBorder(WarmEditorialTheme.border))
            }
        }
        .contentShape(Rectangle())
        .onTapGesture(perform: action)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(isSelected ? [.isButton, .isSelected] : .isButton)
    }
}
