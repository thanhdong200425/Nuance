import NuanceCore
import SwiftUI

struct ApplyModeView: View {
    let card: CardEntity
    let fsrsState: FsrsStateEntity?
    var onCancel: (() -> Void)? = nil
    var onRated: () -> Void

    @Environment(AppSession.self) private var session
    @FocusState private var isEditorFocused: Bool
    @State private var sentence = ""
    @State private var isSubmitting = false
    @State private var errorMessage: String?
    @State private var feedback: ParsedApplyFeedback?

    private var color: Color { WarmEditorialTheme.levelColor(RegisterLevel(level: card.registerLevel)) }
    private var trimmedSentence: String { sentence.trimmingCharacters(in: .whitespacesAndNewlines) }

    var body: some View {
        ScrollView {
            Group {
                if let feedback {
                    ApplyFeedbackCard(feedback: feedback, color: color)
                } else {
                    editor
                }
            }
            .padding(28)
            .frame(maxWidth: 600, alignment: .leading)
            .cardSurface(cornerRadius: 28)
            .padding(.vertical, 30)
            .frame(maxWidth: .infinity)
        }
        .scrollBounceBehavior(.basedOnSize)
        .scrollClipDisabled()
        .defaultScrollAnchor(.center)
        .safeAreaInset(edge: .bottom) {
            if let feedback {
                RatingDock(intervals: intervals, recommended: feedback.recommendedRating) { rate($0, feedback) }
            }
        }
    }

    private var editor: some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack(alignment: .top, spacing: 14) {
                VStack(alignment: .leading, spacing: 6) {
                    MasteryStageBadge(
                        stage: fsrsState?.stage ?? .passive,
                        streak: fsrsState?.stageStreak ?? 0
                    )
                    Text(card.cueVi)
                        .font(WarmEditorialTheme.bodyFont(size: 16))
                        .foregroundStyle(WarmEditorialTheme.muted)
                        .fixedSize(horizontal: false, vertical: true)
                    Text(card.term)
                        .font(WarmEditorialTheme.englishFont(size: 29, weight: .bold))
                        .foregroundStyle(color)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 0)
                AudioPlayButton(text: card.term, cardId: card.id, tint: color)
            }

            LevelNote(level: RegisterLevel(level: card.registerLevel), fallback: card.register)

            TextField("Câu của bạn", text: $sentence, prompt: Text("Viết một câu có “\(card.term)”"), axis: .vertical)
                .textFieldStyle(.plain)
                .labelsHidden()
                .lineLimit(3...8)
                .font(WarmEditorialTheme.englishFont(size: 18, weight: .medium))
                .focused($isEditorFocused)
                .padding(16)
                .background(
                    WarmEditorialTheme.sunk,
                    in: RoundedRectangle(cornerRadius: 18, style: .continuous)
                )
                .onAppear { isEditorFocused = true }

            if let errorMessage {
                Text("Chưa chấm được câu này. \(errorMessage)")
                    .font(WarmEditorialTheme.bodyFont(size: 13.5))
                    .foregroundStyle(WarmEditorialTheme.accent)
                    .fixedSize(horizontal: false, vertical: true)
            }

            HStack {
                if let onCancel {
                    Button("Quay lại thẻ", action: onCancel)
                        .buttonStyle(PillButtonStyle())
                }
                Spacer()
                Button {
                    Task { await submit() }
                } label: {
                    HStack(spacing: 9) {
                        Text(isSubmitting ? "Đang chấm…" : "Chấm câu")
                        if !isSubmitting { KeyHint("⌘⏎") }
                    }
                }
                .buttonStyle(PillButtonStyle(fill: color))
                .keyboardShortcut(.return, modifiers: .command)
                .disabled(trimmedSentence.isEmpty || isSubmitting)
            }
        }
    }

    private var intervals: [FsrsRating: String] {
        fsrsState.map { FSRSScheduler().previewIntervals(for: $0.fsrsCard, now: .now) } ?? [:]
    }

    private func rate(_ rating: FsrsRating, _ feedback: ParsedApplyFeedback) {
        session.rate(
            cardId: card.id,
            rating: rating,
            mode: .apply,
            exerciseType: LearnExerciseType.contextualApply.rawValue,
            source: .manualApply,
            applyScore: feedback.response.score,
            userSentence: trimmedSentence,
            feedbackJSON: try? ApplyFeedbackParser.encode(feedback.response)
        )
        onRated()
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
                    userSentence: trimmedSentence,
                    register: card.register,
                    registerLevel: card.registerLevel,
                    nuanceVi: card.nuanceVi
                )
            )
            let parsed = try ApplyFeedbackParser.parse(response: response, userSentence: trimmedSentence)
            withAnimation(WarmEditorialTheme.spring) { feedback = parsed }
        } catch {
            errorMessage = error.localizedDescription
        }
    }
}

struct ApplyFeedbackCard: View {
    let feedback: ParsedApplyFeedback
    let color: Color

    private var response: ApplyEvaluateResponse { feedback.response }

    /// The AI sends a placeholder instead of a quote when the sentence is already good.
    private var hasCorrection: Bool {
        !response.diffAfter.isEmpty
            && response.diffBefore != response.diffAfter
            && feedback.userHighlights.contains(where: \.isHighlighted)
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack(spacing: 14) {
                ScoreRing(score: response.score)
                Text(response.verdict)
                    .font(WarmEditorialTheme.bodyFont(size: 16, weight: .semibold))
                    .foregroundStyle(WarmEditorialTheme.ink)
                    .fixedSize(horizontal: false, vertical: true)
            }

            VStack(alignment: .leading, spacing: 7) {
                correctedSentence
                    .font(WarmEditorialTheme.englishFont(size: 21, weight: .medium))
                    .lineSpacing(5)
                    .fixedSize(horizontal: false, vertical: true)
                Text(response.explanationVi)
                    .font(WarmEditorialTheme.bodyFont(size: 14.5))
                    .lineSpacing(3)
                    .foregroundStyle(WarmEditorialTheme.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }

            VStack(alignment: .leading, spacing: 4) {
                Text("Câu tự nhiên hơn")
                    .font(WarmEditorialTheme.bodyFont(size: 14, weight: .semibold))
                    .foregroundStyle(WarmEditorialTheme.ink)
                HStack(spacing: 14) {
                    HighlightedText(
                        parts: feedback.polishedHighlights,
                        font: WarmEditorialTheme.englishFont(size: 18),
                        highlightColor: WarmEditorialTheme.saved
                    )
                    Spacer(minLength: 0)
                    AudioPlayButton(text: response.polishedEn, tint: WarmEditorialTheme.saved)
                }
            }
        }
        .textSelection(.enabled)
    }

    /// The learner's own sentence, with the wrong part struck through and the fix right after it.
    private var correctedSentence: Text {
        feedback.userHighlights.reduce(Text("")) { result, part in
            guard part.isHighlighted, hasCorrection else {
                return result + Text(part.text).foregroundStyle(WarmEditorialTheme.ink)
            }
            return result
                + Text(part.text)
                    .strikethrough(color: WarmEditorialTheme.accent)
                    .foregroundStyle(WarmEditorialTheme.muted)
                + Text(" \(response.diffAfter)")
                    .foregroundStyle(WarmEditorialTheme.saved)
                    .fontWeight(.bold)
        }
    }
}

private struct ScoreRing: View {
    let score: Double

    var body: some View {
        let color = score >= 8 ? WarmEditorialTheme.saved : WarmEditorialTheme.levelColor(.casual)
        ZStack {
            Circle().stroke(WarmEditorialTheme.sunk, lineWidth: 6)
            Circle()
                .trim(from: 0, to: score / 10)
                .stroke(color, style: StrokeStyle(lineWidth: 6, lineCap: .round))
                .rotationEffect(.degrees(-90))
            Text(score, format: .number.precision(.fractionLength(0...1)))
                .font(WarmEditorialTheme.englishFont(size: 17, weight: .bold))
                .foregroundStyle(WarmEditorialTheme.ink)
        }
        .frame(width: 50, height: 50)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(score.formatted()) trên 10 điểm")
    }
}
