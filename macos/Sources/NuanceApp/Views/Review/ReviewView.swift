import NuanceCore
import SwiftData
import SwiftUI

struct ReviewView: View {
    @Environment(AppSession.self) private var session
    @Query private var cards: [CardEntity]
    @Query private var states: [FsrsStateEntity]

    var body: some View {
        VStack(spacing: 0) {
            if let target = applyTargetCard {
                ReviewProgress(done: session.reviewedTodayCount, left: session.reviewQueue.count)
                ApplyModeView(card: target, fsrsState: state(for: target.id), onFinished: leaveApply)
                    .id(target.id)
            } else if let card = currentCard, let state = state(for: card.id) {
                ReviewProgress(done: session.reviewedTodayCount, left: session.reviewQueue.count)
                FlashCardView(card: card, state: state, hasMore: session.reviewQueue.count > 1) {
                    session.practiceCardInApply(cardId: card.id)
                }
                // `reps` is part of the identity: a card in learning can come back right after itself.
                .id("\(card.id)-\(state.reps)-\(state.lapses)")
            } else {
                ReviewDoneView(hasReviewed: session.reviewedTodayCount > 0)
            }
        }
        .padding(.horizontal, 40)
        .padding(.top, 18)
        .padding(.bottom, 24)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .onAppear { session.refreshReviewQueue() }
    }

    private func leaveApply() {
        session.applyTargetCardId = nil
        session.reviewMode = .cloze
        session.refreshReviewQueue()
    }

    private var currentCard: CardEntity? {
        guard let id = session.reviewQueue.first?.id else { return nil }
        return cards.first { $0.id == id && $0.deletedAt == nil }
    }

    private var applyTargetCard: CardEntity? {
        guard session.reviewMode == .apply, let targetId = session.applyTargetCardId else { return nil }
        return cards.first { $0.id == targetId && $0.deletedAt == nil }
    }

    private func state(for cardId: String) -> FsrsStateEntity? {
        states.first { $0.cardId == cardId }
    }
}

private struct ReviewProgress: View {
    let done: Int
    let left: Int

    var body: some View {
        let total = done + left
        HStack(spacing: 14) {
            GeometryReader { proxy in
                Capsule()
                    .fill(WarmEditorialTheme.sunk)
                    .overlay(alignment: .leading) {
                        Capsule()
                            .fill(WarmEditorialTheme.saved)
                            .frame(width: total == 0 ? 0 : proxy.size.width * CGFloat(done) / CGFloat(total))
                    }
            }
            .frame(height: 12)
            Text("\(done) / \(total) thẻ")
                .font(WarmEditorialTheme.bodyFont(size: 14))
                .monospacedDigit()
                .foregroundStyle(WarmEditorialTheme.muted)
        }
        .frame(maxWidth: 600)
        .animation(WarmEditorialTheme.spring, value: done)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Đã ôn \(done) trên \(total) thẻ hôm nay")
    }
}

private struct FlashCardView: View {
    let card: CardEntity
    let state: FsrsStateEntity
    let hasMore: Bool
    var onApply: () -> Void

    @Environment(AppSession.self) private var session
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var isRevealed = false
    @State private var isShown = false
    /// -1 leaves to the left (forgotten), 1 to the right, 0 stays.
    @State private var exit: CGFloat = 0

    private var entry: EntryContent { EntryContent(card) }

    var body: some View {
        // Swift 6.1 (Xcode 16.4, used by CI) cannot choose an init here without `showsIndicators`.
        ScrollView(.vertical, showsIndicators: true) {
            ZStack {
                if hasMore { DeckEdges() }
                face
                    .cardSurface(cornerRadius: 28)
                    // Move the card as one layer. Without it, the answer word can move on its own.
                    .geometryGroup()
                    .offset(x: exit * 760, y: exit == 0 ? 0 : -20)
                    .rotationEffect(.degrees(exit * 9))
                    .opacity(exit == 0 ? 1 : 0)
            }
            .frame(maxWidth: 600)
            .scaleEffect(isShown || reduceMotion ? 1 : 0.95)
            .padding(.vertical, 30)
            .frame(maxWidth: .infinity)
        }
        .scrollBounceBehavior(.basedOnSize)
        .scrollClipDisabled()
        .defaultScrollAnchor(.center)
        .safeAreaInset(edge: .bottom) { dock }
        .onAppear {
            withAnimation(WarmEditorialTheme.spring) { isShown = true }
        }
    }

    private var face: some View {
        let color = WarmEditorialTheme.levelColor(entry.level)
        return VStack(alignment: .leading, spacing: 14) {
            Text(card.cueVi)
                .font(WarmEditorialTheme.bodyFont(size: 16))
                .foregroundStyle(WarmEditorialTheme.muted)
                .fixedSize(horizontal: false, vertical: true)

            SentenceFlow(
                tokens: ClozeText.tokens(prompt: card.clozePrompt, answer: entry.termInExample),
                size: 25,
                weight: .medium
            ) { token in
                Text(token.text)
                    .fontWeight(.bold)
                    .foregroundStyle(isRevealed ? color : .clear)
                    .padding(.horizontal, 11)
                    .background(
                        isRevealed ? color.opacity(0.16) : WarmEditorialTheme.sunk,
                        in: RoundedRectangle(cornerRadius: 12, style: .continuous)
                    )
                    .accessibilityLabel(isRevealed ? token.text : "chỗ trống")
            }

            if isRevealed {
                VStack(alignment: .leading, spacing: 14) {
                    HStack(alignment: .top, spacing: 14) {
                        VStack(alignment: .leading, spacing: 5) {
                            // The sentence shows the inflected form, so show the saved form too when it differs.
                            if !LibraryStore.isSameTerm(card.term, entry.termInExample) {
                                Text(card.term)
                                    .font(WarmEditorialTheme.englishFont(size: 20, weight: .bold))
                                    .foregroundStyle(color)
                            }
                            EntryMeta(ipa: card.ipa, partOfSpeech: card.partOfSpeech)
                            Text(card.nuanceVi)
                                .font(WarmEditorialTheme.bodyFont(size: 15.5))
                                .lineSpacing(3)
                                .foregroundStyle(WarmEditorialTheme.ink)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        Spacer(minLength: 0)
                        AudioPlayButton(text: card.term, cardId: card.id, tint: color)
                    }
                    LevelNote(level: entry.level, fallback: entry.register)
                }
                .padding(.top, 4)
                .transition(.opacity)
            }
        }
        .padding(32)
        .frame(maxWidth: .infinity, minHeight: 230, alignment: .leading)
    }

    @ViewBuilder
    private var dock: some View {
        if isRevealed {
            RatingDock(intervals: FSRSScheduler().previewIntervals(for: state.fsrsCard, now: .now), onRate: rate)
        } else {
            HStack(spacing: 6) {
                Button("Tự đặt câu", action: onApply)
                    .buttonStyle(PillButtonStyle(fill: nil))
                Button {
                    withAnimation(reduceMotion ? nil : WarmEditorialTheme.spring) { isRevealed = true }
                } label: {
                    HStack(spacing: 9) {
                        Text("Hiện đáp án")
                        KeyHint("Space")
                    }
                }
                .buttonStyle(PillButtonStyle(fill: WarmEditorialTheme.ink))
                .keyboardShortcut(.space, modifiers: [])
            }
            .padding(7)
            .glassSurface(in: Capsule())
        }
    }

    private func rate(_ rating: FsrsRating) {
        // A second key press during the exit animation must not rate the card twice.
        guard exit == 0 else { return }
        let save = { session.rate(cardId: card.id, rating: rating, mode: .cloze) }
        guard !reduceMotion else {
            exit = 1
            save()
            return
        }
        withAnimation(.easeIn(duration: 0.26)) {
            exit = rating == .again ? -1 : 1
        } completion: {
            save()
        }
    }
}

/// Two card edges under the current card, to show that more cards follow.
private struct DeckEdges: View {
    var body: some View {
        VStack(spacing: -70) {
            Spacer()
            edge(inset: 20).zIndex(1)
            edge(inset: 42).opacity(0.5)
        }
        .offset(y: 21)
        .accessibilityHidden(true)
    }

    private func edge(inset: CGFloat) -> some View {
        let shape = RoundedRectangle(cornerRadius: 26, style: .continuous)
        return shape
            .fill(WarmEditorialTheme.surface)
            .overlay(shape.strokeBorder(WarmEditorialTheme.border))
            .frame(height: 80)
            .padding(.horizontal, inset)
    }
}

private struct ReviewDoneView: View {
    let hasReviewed: Bool

    @Environment(AppSession.self) private var session
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var isShown = false

    var body: some View {
        VStack(spacing: 8) {
            Image(systemName: hasReviewed ? "checkmark" : "rectangle.stack")
                .font(.system(size: 36, weight: .bold))
                .foregroundStyle(WarmEditorialTheme.onStrong)
                .frame(width: 88, height: 88)
                .background(
                    WarmEditorialTheme.saved.shadow(.inner(color: .black.opacity(0.16), radius: 0, y: -5)),
                    in: Circle()
                )
                .scaleEffect(isShown || reduceMotion ? 1 : 0.4)
                .padding(.bottom, 14)
            Text(hasReviewed ? "Xong phần hôm nay" : "Hôm nay không có thẻ đến hạn")
                .font(WarmEditorialTheme.bodyFont(size: 27, weight: .bold))
                .foregroundStyle(WarmEditorialTheme.ink)
            Text(hasReviewed
                ? "Bạn đã ôn \(session.reviewedTodayCount) thẻ."
                : "Tra và lưu một từ, thẻ đầu tiên sẽ xuất hiện ở đây.")
                .font(WarmEditorialTheme.bodyFont(size: 16))
                .foregroundStyle(WarmEditorialTheme.muted)
                .padding(.bottom, 16)
            Button("Tra từ mới") { session.selectedTab = .lookup }
                .buttonStyle(PillButtonStyle(fill: WarmEditorialTheme.ink))
        }
        .frame(maxHeight: .infinity)
        .onAppear {
            withAnimation(.spring(response: 0.5, dampingFraction: 0.55)) { isShown = true }
        }
    }
}
