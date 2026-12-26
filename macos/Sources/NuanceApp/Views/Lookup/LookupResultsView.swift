import NuanceCore
import SwiftUI

struct LookupResultsView: View {
    @Environment(AppSession.self) private var session

    var body: some View {
        switch session.lookupPhase {
        case .idle:
            emptyState
        case .loading:
            VStack(spacing: 10) {
                ProgressView()
                Text("Listening for nuance…")
                    .font(WarmEditorialTheme.bodyFont(size: 13))
                    .foregroundStyle(WarmEditorialTheme.muted)
            }
            .frame(maxWidth: .infinity, minHeight: 160)
        case .failed(let message):
            EditorialCard {
                Text(message)
                    .font(WarmEditorialTheme.bodyFont(size: 13))
                    .foregroundStyle(WarmEditorialTheme.accent)
            }
        case .loaded:
            if let result = session.lookupResult {
                results(result)
            }
        }
    }

    private var emptyState: some View {
        EditorialCard {
            VStack(alignment: .leading, spacing: 6) {
                Text("One search bar, three directions")
                    .font(WarmEditorialTheme.headwordFont(size: 18))
                    .foregroundStyle(WarmEditorialTheme.ink)
                Text("Ask a Vietnamese concept, describe a situation, or paste an English phrase you just met.")
                    .font(WarmEditorialTheme.bodyFont(size: 13))
                    .foregroundStyle(WarmEditorialTheme.muted)
            }
        }
    }

    @ViewBuilder
    private func results(_ result: LookupResponse) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            Text(modeLabel(result.mode))
                .font(WarmEditorialTheme.bodyFont(size: 12, weight: .semibold))
                .foregroundStyle(WarmEditorialTheme.saved)

            if let sentences = result.situationSentences, !sentences.isEmpty {
                ForEach(sentences) { sentence in
                    SituationSentenceView(sentence: sentence)
                }
            }

            ForEach(result.candidates) { candidate in
                CandidateCardView(
                    candidate: candidate,
                    saved: session.isSaved(candidate),
                    onSave: { session.saveCandidate(candidate) }
                )
            }

            if !result.comparisonNoteVi.isEmpty {
                EditorialCard {
                    VStack(alignment: .leading, spacing: 6) {
                        Text("Nuance comparison")
                            .font(WarmEditorialTheme.bodyFont(size: 12, weight: .semibold))
                            .foregroundStyle(WarmEditorialTheme.muted)
                        Text(result.comparisonNoteVi)
                            .font(WarmEditorialTheme.bodyFont(size: 13))
                            .foregroundStyle(WarmEditorialTheme.ink)
                    }
                }
            }
        }
    }

    private func modeLabel(_ mode: LookupMode) -> String {
        switch mode {
        case .viConcept: return "Vietnamese concept → English alternatives"
        case .viSituation: return "Situation → natural English"
        case .enExplain: return "English phrase → deep explanation"
        }
    }
}
