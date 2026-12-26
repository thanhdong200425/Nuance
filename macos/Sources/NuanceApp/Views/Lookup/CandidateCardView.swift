import NuanceCore
import SwiftUI

struct CandidateCardView: View {
    let candidate: LookupCandidate
    var saved: Bool
    var onSave: () -> Void

    var body: some View {
        EditorialCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack(alignment: .firstTextBaseline) {
                    Text(candidate.term)
                        .font(WarmEditorialTheme.headwordFont(size: 24))
                        .foregroundStyle(WarmEditorialTheme.ink)
                    Spacer()
                    AudioPlayButton(text: candidate.term)
                    Button(saved ? "Saved" : "Save") {
                        onSave()
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(saved ? WarmEditorialTheme.saved : WarmEditorialTheme.accent)
                    .disabled(saved)
                }

                Text("\(candidate.ipa) · \(candidate.partOfSpeech) · \(candidate.register)")
                    .font(WarmEditorialTheme.monoFont(size: 12))
                    .foregroundStyle(WarmEditorialTheme.muted)

                Text(candidate.nuanceVi)
                    .font(WarmEditorialTheme.bodyFont(size: 13))
                    .foregroundStyle(WarmEditorialTheme.ink)

                VStack(alignment: .leading, spacing: 4) {
                    HStack(alignment: .top) {
                        Text(candidate.exampleEn)
                            .font(WarmEditorialTheme.headwordFont(size: 15, weight: .regular))
                            .foregroundStyle(WarmEditorialTheme.ink)
                        Spacer()
                        AudioPlayButton(text: candidate.exampleEn)
                    }
                    Text(candidate.exampleVi)
                        .font(WarmEditorialTheme.bodyFont(size: 12))
                        .foregroundStyle(WarmEditorialTheme.muted)
                }

                HStack(spacing: 6) {
                    ForEach(candidate.suggestedTags, id: \.self) { tag in
                        TagChip(text: tag, emphasized: saved)
                    }
                }
            }
        }
    }
}
