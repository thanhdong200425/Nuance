import NuanceCore
import SwiftData
import SwiftUI

struct ReviewView: View {
    @Environment(AppSession.self) private var session
    @Query private var cards: [CardEntity]
    @Query private var states: [FsrsStateEntity]

    var body: some View {
        VStack(spacing: 12) {
            HStack(spacing: 14) {
                ReviewProgress(done: session.reviewedTodayCount, left: session.reviewQueue.count)
                Menu {
                    modeMenuButton("Learn · Từ vựng", mode: .learn)
                    modeMenuButton("Writing · Khung câu", mode: .writing)
                    Divider()
                    modeMenuButton("Flashcard · Ôn nhanh", mode: .flashcard)
                    modeMenuButton("Apply · Tự đặt câu", mode: .apply)
                } label: {
                    Image(systemName: "ellipsis.circle")
                        .font(.system(size: 16, weight: .medium))
                        .foregroundStyle(WarmEditorialTheme.muted)
                }
                .menuStyle(.borderlessButton)
                .fixedSize()
                .help("Chuyển chế độ ôn")
                .accessibilityLabel("Chuyển chế độ ôn")
            }
            .frame(maxWidth: 620)

            HStack(spacing: 10) {
                ReviewTrackSwitcher(
                    isWriting: session.reviewMode.isWritingTrack,
                    vocabDueCount: session.vocabReviewQueue.count,
                    writingDueCount: session.writingReviewQueue.count
                ) { isWriting in
                    session.setReviewMode(isWriting ? .writing : .learn)
                }
                Spacer()
                if session.reviewMode == .flashcard || session.reviewMode == .apply {
                    HStack(spacing: 8) {
                        Text(session.reviewMode == .flashcard ? "Chế độ Flashcard" : "Chế độ Apply")
                            .font(WarmEditorialTheme.bodyFont(size: 12, weight: .semibold))
                            .foregroundStyle(WarmEditorialTheme.muted)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 4)
                            .background(
                                WarmEditorialTheme.sunk,
                                in: RoundedRectangle(cornerRadius: 8, style: .continuous)
                            )
                        Button("Về Learn") {
                            session.setReviewMode(.learn)
                        }
                        .buttonStyle(.plain)
                        .font(WarmEditorialTheme.bodyFont(size: 13, weight: .semibold))
                        .foregroundStyle(WarmEditorialTheme.saved)
                    }
                } else if session.reviewMode == .writing {
                    Button {
                        session.isAddWritingSheetPresented = true
                    } label: {
                        HStack(spacing: 5) {
                            Image(systemName: "plus")
                                .font(.system(size: 11, weight: .bold))
                            Text("Thêm khung câu")
                        }
                        .font(WarmEditorialTheme.bodyFont(size: 12.5, weight: .semibold))
                        .foregroundStyle(WarmEditorialTheme.saved)
                    }
                    .buttonStyle(.plain)
                }
            }
            .frame(maxWidth: 620)

            switch session.reviewMode {
            case .learn, .writing:
                LearnModeView()
            case .apply:
                if let target = applyTargetCard ?? currentCard {
                    let targetState = state(for: target.id)
                    ApplyModeView(
                        card: target,
                        fsrsState: targetState,
                        onCancel: session.applyTargetCardId != nil ? { session.cancelManualApply() } : nil,
                        onRated: { session.finishManualApplyRating() }
                    )
                    .id("\(target.id)-\(targetState?.reps ?? 0)-\(targetState?.lapses ?? 0)")
                } else {
                    ReviewDoneView(hasReviewed: session.reviewedTodayCount > 0)
                }
            case .flashcard:
                if let card = currentCard, let state = state(for: card.id) {
                    FlashCardView(card: card, state: state, hasMore: session.reviewQueue.count > 1) {
                        session.practiceCardInApply(cardId: card.id)
                    }
                    // `reps` is part of the identity: a card in learning can come back right after itself.
                    .id("\(card.id)-\(state.reps)-\(state.lapses)")
                } else {
                    ReviewDoneView(hasReviewed: session.reviewedTodayCount > 0)
                }
            }
        }
        .padding(.horizontal, 40)
        .padding(.top, 18)
        .padding(.bottom, 24)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .onAppear { session.onReviewTabAppear() }
        .onDisappear { session.onReviewTabDisappear() }
        .sheet(isPresented: Bindable(session).isAddWritingSheetPresented) {
            AddWritingFrameSheet()
                .environment(session)
        }
    }

    private func modeMenuButton(_ title: String, mode: ReviewPracticeMode) -> some View {
        Button {
            session.setReviewMode(mode)
        } label: {
            if session.reviewMode == mode {
                Label(title, systemImage: "checkmark")
            } else {
                Text(title)
            }
        }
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

private struct ReviewTrackSwitcher: View {
    let isWriting: Bool
    let vocabDueCount: Int
    let writingDueCount: Int
    var onSelectWriting: (Bool) -> Void

    var body: some View {
        HStack(spacing: 2) {
            pillButton(title: "Từ vựng", count: vocabDueCount, isSelected: !isWriting) {
                onSelectWriting(false)
            }
            pillButton(title: "Writing", count: writingDueCount, isSelected: isWriting) {
                onSelectWriting(true)
            }
        }
        .padding(3)
        .background(WarmEditorialTheme.sunk, in: Capsule())
    }

    private func pillButton(title: String, count: Int, isSelected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 5) {
                Text(title)
                if count > 0 {
                    Text("\(count)")
                        .font(WarmEditorialTheme.bodyFont(size: 11, weight: .bold))
                        .foregroundStyle(isSelected ? WarmEditorialTheme.background : WarmEditorialTheme.muted)
                        .padding(.horizontal, 5)
                        .padding(.vertical, 1)
                        .background(
                            isSelected ? WarmEditorialTheme.background.opacity(0.22) : WarmEditorialTheme.ink.opacity(0.08),
                            in: Capsule()
                        )
                }
            }
            .font(WarmEditorialTheme.bodyFont(size: 12.5, weight: isSelected ? .semibold : .medium))
            .foregroundStyle(isSelected ? WarmEditorialTheme.background : WarmEditorialTheme.muted)
            .padding(.horizontal, 12)
            .frame(height: 27)
            .background(isSelected ? WarmEditorialTheme.ink : .clear, in: Capsule())
            .contentShape(Capsule())
        }
        .buttonStyle(PressableStyle())
        .accessibilityAddTraits(isSelected ? .isSelected : [])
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
        ScrollView(.vertical) {
            ZStack {
                if hasMore { DeckEdges() }
                face
                    .cardSurface(cornerRadius: 28)
                    // Move the card as one layer. Without it, the answer word can move on its own.
                    .geometryGroup()
                    .offset(x: exit * 760, y: exit == 0 ? 0 : -20)
                    // Swift 6.1 (Xcode 16.4, used by CI) needs the Double conversion.
                    .rotationEffect(.degrees(Double(exit) * 9))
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
            HStack {
                MasteryStageBadge(stage: state.stage, streak: state.stageStreak)
                Spacer()
                if state.reps > 0 {
                    Text("Đã ôn \(state.reps) lần")
                        .font(WarmEditorialTheme.bodyFont(size: 12))
                        .foregroundStyle(WarmEditorialTheme.muted)
                }
            }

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
        let save = {
            session.rate(
                cardId: card.id,
                rating: rating,
                mode: .cloze,
                exerciseType: "flashcard",
                source: .flashcard
            )
        }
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

struct ReviewDoneView: View {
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
