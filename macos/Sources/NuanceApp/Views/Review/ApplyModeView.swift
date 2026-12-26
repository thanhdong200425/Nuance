import NuanceCore
import SwiftUI

struct ApplyModeView: View {
    let card: CardEntity
    var onFinished: () -> Void

    @Environment(AppSession.self) private var session
    @State private var sentence = ""
    @State private var isSubmitting = false
    @State private var errorMessage: String?
    @State private var feedback: ParsedApplyFeedback?

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text("Apply")
                .font(WarmEditorialTheme.headwordFont(size: 22))
                .foregroundStyle(WarmEditorialTheme.ink)
            Text(card.cueVi)
                .font(WarmEditorialTheme.bodyFont(size: 14))
                .foregroundStyle(WarmEditorialTheme.muted)

            (
                Text("Write a sentence using ")
                    .font(WarmEditorialTheme.bodyFont(size: 13))
                    .foregroundStyle(WarmEditorialTheme.muted)
                + Text(card.term)
                    .font(WarmEditorialTheme.headwordFont(size: 16))
                    .foregroundStyle(WarmEditorialTheme.ink)
            )

            TextEditor(text: $sentence)
                .font(WarmEditorialTheme.bodyFont(size: 14))
                .frame(minHeight: 90)
                .padding(8)
                .background(WarmEditorialTheme.surface)
                .overlay(
                    RoundedRectangle(cornerRadius: WarmEditorialTheme.controlCornerRadius)
                        .stroke(WarmEditorialTheme.border, lineWidth: 1)
                )

            HStack {
                Button("Skip") { onFinished() }
                    .buttonStyle(.bordered)
                Spacer()
                Button(isSubmitting ? "Checking…" : "Get feedback") {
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

            if let feedback {
                feedbackCard(feedback)
            }
        }
    }

    @ViewBuilder
    private func feedbackCard(_ feedback: ParsedApplyFeedback) -> some View {
        EditorialCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Text(feedback.response.verdict)
                        .font(WarmEditorialTheme.headwordFont(size: 18))
                    Spacer()
                    Text(String(format: "%.1f / 10", feedback.response.score))
                        .font(WarmEditorialTheme.monoFont(size: 12))
                        .foregroundStyle(WarmEditorialTheme.muted)
                }
                HighlightedText(parts: feedback.userHighlights)
                Text(feedback.response.explanationVi)
                    .font(WarmEditorialTheme.bodyFont(size: 13))
                    .foregroundStyle(WarmEditorialTheme.ink)
                VStack(alignment: .leading, spacing: 4) {
                    Text("Natural rewrite")
                        .font(WarmEditorialTheme.bodyFont(size: 11, weight: .semibold))
                        .foregroundStyle(WarmEditorialTheme.muted)
                    HighlightedText(
                        parts: feedback.polishedHighlights,
                        font: WarmEditorialTheme.headwordFont(size: 15, weight: .regular),
                        highlightColor: WarmEditorialTheme.saved
                    )
                }
                RatingBar { rating in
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
                Text("Suggested rating: \(feedback.recommendedRating.title)")
                    .font(WarmEditorialTheme.bodyFont(size: 11))
                    .foregroundStyle(WarmEditorialTheme.muted)
            }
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
