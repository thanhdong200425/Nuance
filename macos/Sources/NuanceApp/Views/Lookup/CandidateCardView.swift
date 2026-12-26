import NuanceCore
import SwiftUI

struct CandidateCardView: View {
    let candidate: LookupCandidate
    var saved: Bool
    var onSave: () -> Void

    var body: some View {
        EditorialCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    Text(candidate.term)
                        .font(WarmEditorialTheme.headwordFont(size: 23))
                        .foregroundStyle(WarmEditorialTheme.ink)
                    Spacer()
                    Button(saved ? "Đã lưu" : "Lưu") {
                        onSave()
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(saved ? WarmEditorialTheme.saved : WarmEditorialTheme.accent)
                    .disabled(saved)
                }

                HStack(spacing: 8) {
                    Text("\(candidate.ipa) · \(candidate.partOfSpeech) · \(candidate.register)")
                        .font(WarmEditorialTheme.bodyFont(size: 12))
                        .foregroundStyle(WarmEditorialTheme.muted)
                        .lineLimit(2)
                    Spacer()
                    AudioPlayButton(text: candidate.term, accent: .us)
                    AudioPlayButton(text: candidate.term, accent: .uk)
                }

                Text(candidate.nuanceVi)
                    .font(WarmEditorialTheme.bodyFont(size: 13))
                    .foregroundStyle(WarmEditorialTheme.ink)

                VStack(alignment: .leading, spacing: 4) {
                    HStack(alignment: .top, spacing: 8) {
                        Text("“\(candidate.exampleEn)”")
                            .font(WarmEditorialTheme.headwordFont(size: 15, weight: .regular))
                            .italic()
                            .foregroundStyle(WarmEditorialTheme.ink)
                        Spacer()
                        AudioPlayButton(text: candidate.exampleEn)
                    }
                    Text(candidate.exampleVi)
                        .font(WarmEditorialTheme.bodyFont(size: 12))
                        .foregroundStyle(WarmEditorialTheme.muted)
                }
                .padding(10)
                .background(WarmEditorialTheme.backgroundSubtle)
                .clipShape(RoundedRectangle(cornerRadius: WarmEditorialTheme.controlCornerRadius))

                if !candidate.suggestedTags.isEmpty {
                    FlowTagLayout {
                        ForEach(candidate.suggestedTags, id: \.self) { tag in
                            TagChip(text: tag, emphasized: saved)
                        }
                    }
                }
            }
        }
    }
}
