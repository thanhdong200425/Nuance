import NuanceCore
import SwiftUI

struct HighlightedText: View {
    let parts: [TextHighlight]
    var font: Font
    var highlightColor: Color

    var body: some View {
        parts.reduce(Text("")) { partial, part in
            partial + Text(part.text)
                .foregroundStyle(part.isHighlighted ? highlightColor : WarmEditorialTheme.ink)
                .fontWeight(part.isHighlighted ? .bold : .regular)
        }
        .font(font)
        .fixedSize(horizontal: false, vertical: true)
    }
}

/// Lays a sentence out word by word, so a phrase can be a real view (a button or a blank).
struct SentenceFlow<Phrase: View>: View {
    let tokens: [SentenceToken]
    var size: CGFloat
    var weight: Font.Weight = .regular
    @ViewBuilder var phrase: (SentenceToken) -> Phrase

    var body: some View {
        FlowLayout(spacing: size * 0.27, lineSpacing: size * 0.22) {
            ForEach(tokens) { token in
                if token.isPhrase {
                    HStack(spacing: 1) {
                        if !token.prefix.isEmpty { Text(token.prefix) }
                        phrase(token)
                        if !token.suffix.isEmpty { Text(token.suffix) }
                    }
                } else {
                    Text(token.text)
                }
            }
        }
        .font(WarmEditorialTheme.englishFont(size: size, weight: weight))
        .foregroundStyle(WarmEditorialTheme.ink)
    }
}
