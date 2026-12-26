import NuanceCore
import SwiftUI

struct ApplyModeView: View {
    let card: CardEntity
    let fsrsState: FsrsStateEntity?
    var onFinished: () -> Void

    @Environment(AppSession.self) private var session
    @State private var sentence = ""
    @State private var isSubmitting = false
    @State private var errorMessage: String?
    @State private var feedback: ParsedApplyFeedback?

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            EditorialCard {
                VStack(alignment: .leading, spacing: 12) {
                    HStack {
                        Text("TẦNG 2 · TỰ ĐẶT CÂU (APPLY)")
                            .font(WarmEditorialTheme.bodyFont(size: 11, weight: .semibold))
                            .foregroundStyle(WarmEditorialTheme.accent)
                        Spacer()
                        AudioPlayButton(text: card.term, accent: .us, cardId: card.id)
                        AudioPlayButton(text: card.term, accent: .uk, cardId: card.id)
                    }

                    Text(card.term)
                        .font(WarmEditorialTheme.headwordFont(size: 22))
                        .foregroundStyle(WarmEditorialTheme.ink)
                    Text("Tình huống: \(card.cueVi)")
                        .font(WarmEditorialTheme.bodyFont(size: 13))
                        .foregroundStyle(WarmEditorialTheme.muted)

                    TextEditor(text: $sentence)
                        .font(WarmEditorialTheme.bodyFont(size: 14))
                        .frame(minHeight: 88)
                        .padding(8)
                        .background(WarmEditorialTheme.background)
                        .overlay(
                            RoundedRectangle(cornerRadius: WarmEditorialTheme.controlCornerRadius)
                                .stroke(WarmEditorialTheme.border, lineWidth: 1)
                        )

                    HStack {
                        Button("Bỏ qua") { onFinished() }
                            .buttonStyle(.bordered)
                        Spacer()
                        Button(isSubmitting ? "Đang chấm…" : "Chấm câu với AI") {
                            Task { await submit() }
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(WarmEditorialTheme.accent)
                        .disabled(sentence.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || isSubmitting)
                    }

                    if let errorMessage {
                        Text(errorMessage)
                            .font(WarmEditorialTheme.bodyFont(size: 12))
                            .foregroundStyle(WarmEditorialTheme.accent)
                    }
                }
            }

            if let feedback {
                feedbackCard(feedback)
            }
        }
    }

    @ViewBuilder
    private func feedbackCard(_ feedback: ParsedApplyFeedback) -> some View {
        let previewIntervals = fsrsState.map {
            FSRSScheduler().previewIntervals(for: $0.fsrsCard, now: .now)
        } ?? [:]

        EditorialCard {
            VStack(alignment: .leading, spacing: 12) {
                HStack(spacing: 10) {
                    Text(String(format: "%.1f / 10", feedback.response.score))
                        .font(WarmEditorialTheme.bodyFont(size: 13, weight: .bold))
                        .foregroundStyle(feedback.response.score >= 8 ? WarmEditorialTheme.saved : WarmEditorialTheme.accent)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background((feedback.response.score >= 8 ? WarmEditorialTheme.saved : WarmEditorialTheme.accent).opacity(0.14))
                        .clipShape(Capsule())
                    VStack(alignment: .leading, spacing: 2) {
                        Text(feedback.response.verdict)
                            .font(WarmEditorialTheme.headwordFont(size: 17))
                            .foregroundStyle(WarmEditorialTheme.ink)
                        Text("Gợi ý mức ôn: \(ratingLabelVi(feedback.recommendedRating))")
                            .font(WarmEditorialTheme.bodyFont(size: 11))
                            .foregroundStyle(WarmEditorialTheme.muted)
                    }
                    Spacer()
                }

                if !feedback.response.diffBefore.isEmpty &&
                    !feedback.response.diffAfter.isEmpty &&
                    feedback.response.diffBefore != feedback.response.diffAfter {
                    VStack(alignment: .leading, spacing: 6) {
                        Text("GỢI Ý CHỈNH")
                            .font(WarmEditorialTheme.bodyFont(size: 11, weight: .semibold))
                            .foregroundStyle(WarmEditorialTheme.muted)
                        Text("−  \(feedback.response.diffBefore)")
                            .font(WarmEditorialTheme.bodyFont(size: 12))
                            .strikethrough()
                            .foregroundStyle(WarmEditorialTheme.accent)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 4)
                            .background(WarmEditorialTheme.accent.opacity(0.12))
                            .clipShape(RoundedRectangle(cornerRadius: 6))
                        Text("+  \(feedback.response.diffAfter)")
                            .font(WarmEditorialTheme.bodyFont(size: 12, weight: .semibold))
                            .foregroundStyle(WarmEditorialTheme.saved)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 4)
                            .background(WarmEditorialTheme.saved.opacity(0.14))
                            .clipShape(RoundedRectangle(cornerRadius: 6))
                    }
                    .padding(10)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(WarmEditorialTheme.backgroundSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: WarmEditorialTheme.controlCornerRadius))
                }

                Text(feedback.response.explanationVi)
                    .font(WarmEditorialTheme.bodyFont(size: 13))
                    .foregroundStyle(WarmEditorialTheme.ink)

                VStack(alignment: .leading, spacing: 6) {
                    HStack {
                        Text("CÂU TỰ NHIÊN HƠN")
                            .font(WarmEditorialTheme.bodyFont(size: 11, weight: .semibold))
                            .foregroundStyle(WarmEditorialTheme.saved)
                        Spacer()
                        AudioPlayButton(text: feedback.response.polishedEn)
                    }
                    HighlightedText(
                        parts: feedback.polishedHighlights,
                        font: WarmEditorialTheme.headwordFont(size: 15, weight: .regular),
                        highlightColor: WarmEditorialTheme.saved
                    )
                }
                .padding(10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(WarmEditorialTheme.saved.opacity(0.08))
                .clipShape(RoundedRectangle(cornerRadius: WarmEditorialTheme.controlCornerRadius))

                Text("CHỌN NHỊP ÔN FSRS")
                    .font(WarmEditorialTheme.bodyFont(size: 11, weight: .semibold))
                    .foregroundStyle(WarmEditorialTheme.muted)

                RatingBar(
                    intervals: previewIntervals,
                    recommendedRating: feedback.recommendedRating
                ) { rating in
                    let json = try? ApplyFeedbackParser.encode(feedback.response)
                    session.rate(
                        cardId: card.id,
                        rating: rating,
                        mode: .apply,
                        userSentence: sentence,
                        feedbackJSON: json
                    )
                    onFinished()
                }
            }
        }
    }

    private func ratingLabelVi(_ rating: FsrsRating) -> String {
        switch rating {
        case .again: return "Quên"
        case .hard: return "Khó"
        case .good: return "Tốt"
        case .easy: return "Dễ"
        }
    }

    private func submit() async {
        isSubmitting = true
        errorMessage = nil
        defer { isSubmitting = false }
        do {
            let response = try await session.apiClient.evaluateApply(
                ApplyEvaluateRequest(
                    cardId: card.id,
                    term: card.term,
                    contextPromptVi: card.cueVi,
                    userSentence: sentence
                )
            )
            feedback = try ApplyFeedbackParser.parse(response: response, userSentence: sentence)
        } catch {
            errorMessage = error.localizedDescription
        }
    }
}
