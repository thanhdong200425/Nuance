import NuanceCore
import SwiftUI

/// The fields that a lookup candidate and a saved card have in common.
struct EntryContent {
    var term: String
    var cardType: CardType
    var cueVi: String
    var ipa: String
    var partOfSpeech: String
    var register: String
    var level: RegisterLevel?
    var nuanceVi: String
    var exampleEn: String
    var exampleVi: String
    var clozePrompt: String
    var tags: [String]
    var cardId: String?

    /// The term as it is written in the example, for example "bit the bullet".
    var termInExample: String {
        ClozeText.answer(prompt: clozePrompt, example: exampleEn, term: term)
    }

    init(_ candidate: LookupCandidate) {
        term = candidate.term
        cardType = .vocab
        cueVi = candidate.cueVi
        ipa = candidate.ipa
        partOfSpeech = candidate.partOfSpeech
        register = candidate.register
        level = candidate.level
        nuanceVi = candidate.nuanceVi
        exampleEn = candidate.exampleEn
        exampleVi = candidate.exampleVi
        clozePrompt = candidate.clozePrompt
        tags = candidate.suggestedTags
    }

    init(_ card: CardEntity) {
        term = card.term
        cardType = card.kind
        cueVi = card.cueVi
        ipa = card.ipa
        partOfSpeech = card.partOfSpeech
        register = card.register
        level = RegisterLevel(level: card.registerLevel)
        nuanceVi = card.nuanceVi
        exampleEn = card.exampleEn
        exampleVi = card.exampleVi
        clozePrompt = card.clozePrompt
        tags = card.tags
        cardId = card.id
    }
}

struct EntryDetail<Footer: View>: View {
    let entry: EntryContent
    @ViewBuilder var footer: Footer

    private var color: Color { WarmEditorialTheme.levelColor(entry.level) }
    private var isFrame: Bool { entry.cardType == .frame }

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(alignment: .top, spacing: 14) {
                VStack(alignment: .leading, spacing: 5) {
                    if isFrame {
                        HStack(spacing: 8) {
                            Text("WRITING FRAME")
                                .font(WarmEditorialTheme.bodyFont(size: 11, weight: .bold))
                                .foregroundStyle(color)
                                .padding(.horizontal, 8)
                                .padding(.vertical, 3)
                                .background(color.opacity(0.14), in: Capsule())
                            if !entry.cueVi.isEmpty {
                                Text(entry.cueVi)
                                    .font(WarmEditorialTheme.bodyFont(size: 13.5, weight: .semibold))
                                    .foregroundStyle(WarmEditorialTheme.muted)
                            }
                        }
                    }
                    Text(entry.term)
                        .font(WarmEditorialTheme.englishFont(size: isFrame ? 23 : 36, weight: isFrame ? .semibold : .bold))
                        .foregroundStyle(color)
                        .fixedSize(horizontal: false, vertical: true)
                    EntryMeta(ipa: entry.ipa, partOfSpeech: entry.partOfSpeech)
                }
                Spacer(minLength: 0)
                if !isFrame {
                    AudioPlayButton(text: entry.term, cardId: entry.cardId, tint: color)
                }
            }

            LevelNote(level: entry.level, fallback: entry.register)

            Text(entry.nuanceVi)
                .font(WarmEditorialTheme.bodyFont(size: 16))
                .lineSpacing(4)
                .foregroundStyle(WarmEditorialTheme.ink)
                .fixedSize(horizontal: false, vertical: true)

            HStack(alignment: .center, spacing: 12) {
                VStack(alignment: .leading, spacing: 3) {
                    HighlightedText(
                        parts: SentenceTokens.parts(of: entry.exampleEn, phrases: [entry.termInExample]),
                        font: WarmEditorialTheme.englishFont(size: 17),
                        highlightColor: color
                    )
                    Text(entry.exampleVi)
                        .font(WarmEditorialTheme.bodyFont(size: 14))
                        .foregroundStyle(WarmEditorialTheme.muted)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .padding(.leading, 16)
                .overlay(alignment: .leading) { Capsule().fill(color).frame(width: 4) }
                Spacer(minLength: 0)
                AudioPlayButton(text: entry.exampleEn, tint: color)
            }

            footer
        }
        .textSelection(.enabled)
    }
}

struct EntryMeta: View {
    let ipa: String
    let partOfSpeech: String

    var body: some View {
        HStack(spacing: 14) {
            if !ipa.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                Text(ipa)
            }
            if !partOfSpeech.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                Text(partOfSpeech)
            }
        }
        .font(WarmEditorialTheme.bodyFont(size: 14))
        .foregroundStyle(WarmEditorialTheme.muted)
    }
}

struct SaveButton: View {
    let candidate: LookupCandidate
    var showsShortcut = true

    @Environment(AppSession.self) private var session

    var body: some View {
        let color = WarmEditorialTheme.levelColor(candidate.level)
        if session.isSaved(candidate) {
            Label("Đã lưu", systemImage: "checkmark")
                .font(WarmEditorialTheme.bodyFont(size: 14, weight: .semibold))
                .foregroundStyle(color)
                .padding(.horizontal, 19)
                .frame(height: 40)
                .background(color.opacity(0.15), in: Capsule())
                .transition(.scale(scale: 0.85).combined(with: .opacity))
        } else {
            Button {
                withAnimation(WarmEditorialTheme.spring) { session.saveCandidate(candidate) }
            } label: {
                HStack(spacing: 9) {
                    Text("Lưu vào kho")
                    if showsShortcut { KeyHint("⌘S") }
                }
            }
            .buttonStyle(PillButtonStyle(fill: color))
            .keyboardShortcut("s", modifiers: .command)
        }
    }
}

struct TagLine: View {
    let tags: [String]

    var body: some View {
        FlowLayout(spacing: 11, lineSpacing: 3) {
            ForEach(tags, id: \.self) { tag in
                Text(tag.hasPrefix("#") ? tag : "#\(tag)")
            }
        }
        .font(WarmEditorialTheme.bodyFont(size: 12.5))
        .foregroundStyle(WarmEditorialTheme.muted)
    }
}
