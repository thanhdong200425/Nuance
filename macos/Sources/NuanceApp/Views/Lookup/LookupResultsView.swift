import NuanceCore
import SwiftUI

/// Results in the main window. The floating panel has its own compact list.
struct LookupResultsView: View {
    var onRetry: () -> Void

    @Environment(AppSession.self) private var session

    var body: some View {
        switch session.lookupPhase {
        case .idle:
            EmptyView()
        case .loading:
            LookupLoadingView()
                .padding(.top, 120)
        case .failed(let message):
            LookupFailureView(message: message, needsToken: !session.hasStoredToken, onRetry: onRetry)
                .padding(.top, 12)
        case .loaded:
            if let result = session.lookupResult {
                if let sentences = result.situationSentences, !sentences.isEmpty {
                    SituationResultView(result: result, sentences: sentences)
                } else {
                    ConceptResultView(result: result)
                }
            }
        }
    }
}

struct LookupLoadingView: View {
    var body: some View {
        VStack(spacing: 12) {
            ProgressView()
            Text("Đang tìm cách nói hợp nhất…")
                .font(WarmEditorialTheme.bodyFont(size: 14))
                .foregroundStyle(WarmEditorialTheme.muted)
        }
        .frame(maxWidth: .infinity)
    }
}

struct LookupFailureView: View {
    let message: String
    let needsToken: Bool
    var onRetry: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text(needsToken ? "Chưa có token để kết nối máy chủ" : "Không tra được từ này")
                .font(WarmEditorialTheme.bodyFont(size: 17, weight: .semibold))
                .foregroundStyle(WarmEditorialTheme.ink)
            Text(needsToken ? "Mở Cài đặt, dán Personal Bearer Token rồi tra lại." : message)
                .font(WarmEditorialTheme.bodyFont(size: 14))
                .foregroundStyle(WarmEditorialTheme.muted)
                .textSelection(.enabled)
            HStack(spacing: 10) {
                if needsToken {
                    SettingsLink { Text("Mở Cài đặt") }
                        .buttonStyle(PillButtonStyle(fill: WarmEditorialTheme.ink))
                    Button("Tra lại", action: onRetry)
                        .buttonStyle(PillButtonStyle())
                } else {
                    Button("Tra lại", action: onRetry)
                        .buttonStyle(PillButtonStyle(fill: WarmEditorialTheme.ink))
                }
            }
        }
        .padding(24)
        .frame(maxWidth: .infinity, alignment: .leading)
        .cardSurface()
    }
}

/// Concept and explain results: the scale on top, one open candidate below it.
private struct ConceptResultView: View {
    let result: LookupResponse

    @Environment(AppSession.self) private var session
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @FocusState private var isScaleFocused: Bool

    private var candidates: [LookupCandidate] { result.candidates.sortedByLevel }

    var body: some View {
        if let selected = session.selectedCandidate {
            let withoutLevel = candidates.filter { $0.level == nil }

            VStack(spacing: 13) {
                VStack(spacing: 10) {
                    if withoutLevel.count < candidates.count {
                        RegisterScale(candidates: candidates, selected: selected, onSelect: select)
                    }
                    if !withoutLevel.isEmpty, candidates.count > 1 {
                        FlowLayout(spacing: 6) {
                            ForEach(withoutLevel) { candidate in
                                CandidateChip(candidate: candidate, isSelected: candidate == selected) {
                                    select(candidate)
                                }
                            }
                        }
                    }
                }

                EntryDetail(entry: EntryContent(selected)) {
                    HStack(spacing: 12) {
                        TagLine(tags: selected.suggestedTags)
                        Spacer(minLength: 0)
                        SaveButton(candidate: selected)
                    }
                }
                .padding(.horizontal, 27)
                .padding(.vertical, 24)
                .cardSurface()
                .id(selected.id)
                .transition(.opacity)

                ComparisonNote(text: result.comparisonNoteVi)
            }
            .focusable()
            .focused($isScaleFocused)
            .focusEffectDisabled()
            .onKeyPress(.leftArrow) { move(-1) }
            .onKeyPress(.rightArrow) { move(1) }
            .onAppear { isScaleFocused = true }
            .onChange(of: result.id) { _, _ in isScaleFocused = true }
        }
    }

    private func select(_ candidate: LookupCandidate) {
        withAnimation(reduceMotion ? nil : WarmEditorialTheme.spring) {
            session.selectedCandidateID = candidate.id
        }
    }

    private func move(_ step: Int) -> KeyPress.Result {
        guard let selected = session.selectedCandidate,
              let index = candidates.firstIndex(of: selected),
              candidates.indices.contains(index + step) else { return .ignored }
        select(candidates[index + step])
        return .handled
    }
}

private struct ComparisonNote: View {
    let text: String

    var body: some View {
        if !text.isEmpty {
            Text(text)
                .font(WarmEditorialTheme.bodyFont(size: 14))
                .lineSpacing(3)
                .foregroundStyle(WarmEditorialTheme.muted)
                .textSelection(.enabled)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 6)
        }
    }
}

/// Situation results: full sentences. Phrases that can be saved are buttons inside the sentence.
private struct SituationResultView: View {
    let result: LookupResponse
    let sentences: [SituationSentence]

    private var otherCandidates: [LookupCandidate] {
        let linked = sentences
            .flatMap(\.highlightedPhrases)
            .compactMap { result.candidates.matching(phrase: $0)?.id }
        return result.candidates.sortedByLevel.filter { !linked.contains($0.id) }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            VStack(spacing: 0) {
                ForEach(Array(sentences.enumerated()), id: \.element.id) { index, sentence in
                    if index > 0 { Divider().padding(.horizontal, 20) }
                    SituationRow(sentence: sentence, candidates: result.candidates)
                }
            }
            .padding(.vertical, 6)
            .cardSurface()

            if !otherCandidates.isEmpty {
                FlowLayout(spacing: 8, lineSpacing: 8) {
                    Text("Cụm khác")
                        .font(WarmEditorialTheme.bodyFont(size: 14))
                        .foregroundStyle(WarmEditorialTheme.muted)
                    ForEach(otherCandidates) { candidate in
                        PhraseButton(text: candidate.term, candidate: candidate, size: 15)
                    }
                }
                .padding(.horizontal, 6)
            }

            ComparisonNote(text: result.comparisonNoteVi)
        }
        .padding(.top, 8)
    }
}

private struct SituationRow: View {
    let sentence: SituationSentence
    let candidates: [LookupCandidate]

    private var level: RegisterLevel? { RegisterLevel(tone: sentence.tone) }

    private var toneLabel: String {
        switch sentence.tone.lowercased() {
        case "casual": return "Thân mật"
        case "work": return "Công việc"
        case "concise": return "Ngắn gọn"
        default: return sentence.tone
        }
    }

    var body: some View {
        HStack(alignment: .top, spacing: 16) {
            HStack(spacing: 9) {
                LevelDot(level: level)
                Text(toneLabel)
                    .font(WarmEditorialTheme.bodyFont(size: 13, weight: .semibold))
                    .foregroundStyle(WarmEditorialTheme.ink)
            }
            .frame(width: 98, alignment: .leading)
            .padding(.top, 5)
            .help(level?.usageNote ?? "")

            VStack(alignment: .leading, spacing: 6) {
                SentenceFlow(
                    tokens: SentenceTokens.tokens(of: sentence.sentenceEn, phrases: sentence.highlightedPhrases),
                    size: 19
                ) { token in
                    PhraseButton(text: token.text, candidate: candidates.matching(phrase: token.text), size: 19)
                }
                .accessibilityElement(children: .contain)
                Text(sentence.sentenceVi)
                    .font(WarmEditorialTheme.bodyFont(size: 14))
                    .foregroundStyle(WarmEditorialTheme.muted)
                    .fixedSize(horizontal: false, vertical: true)
                    .textSelection(.enabled)
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            AudioPlayButton(text: sentence.sentenceEn, tint: WarmEditorialTheme.levelColor(level))
        }
        .padding(.horizontal, 20)
        .padding(.vertical, 17)
    }
}

/// A phrase inside a sentence. It opens a popover with the meaning and the save button.
/// Without a matching candidate there is nothing to save, so it is only bold text.
private struct PhraseButton: View {
    let text: String
    let candidate: LookupCandidate?
    let size: CGFloat

    @State private var isOpen = false
    @State private var isHovered = false

    var body: some View {
        if let candidate {
            let color = WarmEditorialTheme.levelColor(candidate.level)
            let isActive = isOpen || isHovered
            Button { isOpen = true } label: {
                Text(text)
                    .font(WarmEditorialTheme.englishFont(size: size, weight: .semibold))
                    .foregroundStyle(isActive ? WarmEditorialTheme.onStrong : color)
                    .padding(.horizontal, 7)
                    .padding(.vertical, 1)
                    .background(
                        color.opacity(isActive ? 1 : 0.15),
                        in: RoundedRectangle(cornerRadius: 9, style: .continuous)
                    )
            }
            .buttonStyle(PressableStyle())
            .onHover { isHovered = $0 }
            .accessibilityHint("Mở nghĩa và lưu cụm này")
            .popover(isPresented: $isOpen, arrowEdge: .bottom) {
                PhrasePopover(candidate: candidate)
            }
        } else {
            Text(text).fontWeight(.semibold)
        }
    }
}

private struct PhrasePopover: View {
    let candidate: LookupCandidate

    var body: some View {
        VStack(alignment: .leading, spacing: 11) {
            HStack(alignment: .top) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(candidate.term)
                        .font(WarmEditorialTheme.englishFont(size: 20, weight: .bold))
                        .foregroundStyle(WarmEditorialTheme.levelColor(candidate.level))
                    EntryMeta(ipa: candidate.ipa, partOfSpeech: candidate.partOfSpeech)
                }
                Spacer(minLength: 8)
                AudioPlayButton(text: candidate.term, tint: WarmEditorialTheme.levelColor(candidate.level))
            }
            Text(candidate.nuanceVi)
                .font(WarmEditorialTheme.bodyFont(size: 14))
                .lineSpacing(2)
                .fixedSize(horizontal: false, vertical: true)
            LevelNote(level: candidate.level, fallback: candidate.register)
            SaveButton(candidate: candidate)
        }
        .padding(18)
        .frame(width: 340, alignment: .leading)
    }
}
