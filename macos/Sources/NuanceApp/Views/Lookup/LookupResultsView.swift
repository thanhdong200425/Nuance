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
                Text("Đang phân tích sắc thái…")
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
                Text("Một ô tìm kiếm, ba chiều tra cứu")
                    .font(WarmEditorialTheme.headwordFont(size: 18))
                    .foregroundStyle(WarmEditorialTheme.ink)
                Text("Hỏi khái niệm tiếng Việt, mô tả tình huống giao tiếp, hoặc dán cụm từ tiếng Anh vừa bắt gặp.")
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

            if !result.comparisonNoteVi.isEmpty {
                EditorialCard {
                    VStack(alignment: .leading, spacing: 6) {
                        Text("SO SÁNH SẮC THÁI")
                            .font(WarmEditorialTheme.bodyFont(size: 11, weight: .semibold))
                            .foregroundStyle(WarmEditorialTheme.accent)
                        Text(result.comparisonNoteVi)
                            .font(WarmEditorialTheme.bodyFont(size: 13))
                            .foregroundStyle(WarmEditorialTheme.ink)
                    }
                }
            }

            ForEach(result.candidates) { candidate in
                CandidateCardView(
                    candidate: candidate,
                    saved: session.isSaved(candidate),
                    onSave: { session.saveCandidate(candidate) }
                )
            }
        }
    }

    private func modeLabel(_ mode: LookupMode) -> String {
        switch mode {
        case .viConcept: return "KHÁI NIỆM VIỆT → ANH"
        case .viSituation: return "TÌNH HUỐNG GIAO TIẾP"
        case .enExplain: return "GIẢI THÍCH CỤM ANH"
        }
    }
}
