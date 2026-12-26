import NuanceCore
import SwiftUI

struct SituationSentenceView: View {
    let sentence: SituationSentence

    var body: some View {
        EditorialCard {
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Text(sentence.tone.capitalized)
                        .font(WarmEditorialTheme.bodyFont(size: 11, weight: .semibold))
                        .foregroundStyle(WarmEditorialTheme.accent)
                    Spacer()
                    AudioPlayButton(text: sentence.sentenceEn)
                }
                HighlightedText(
                    parts: HighlightedText.phrases(sentence.highlightedPhrases, in: sentence.sentenceEn),
                    font: WarmEditorialTheme.headwordFont(size: 16, weight: .regular)
                )
                Text(sentence.sentenceVi)
                    .font(WarmEditorialTheme.bodyFont(size: 12))
                    .foregroundStyle(WarmEditorialTheme.muted)
            }
        }
    }
}
