import NuanceCore
import SwiftData
import SwiftUI

struct ReviewView: View {
    @Environment(AppSession.self) private var session
    @Query private var cards: [CardEntity]
    @Query private var states: [FsrsStateEntity]

    @State private var revealed = false

    var body: some View {
        @Bindable var session = session
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                header

                Picker("Chế độ ôn tập", selection: $session.reviewMode) {
                    ForEach(ReviewPracticeMode.allCases) { mode in
                        Text(mode.label).tag(mode)
                    }
                }
                .pickerStyle(.segmented)
                .labelsHidden()

                switch session.reviewMode {
                case .cloze:
                    if let current = currentCard, let state = state(for: current.id) {
                        reviewCard(current, state: state)
                    } else {
                        emptyState
                    }
                case .apply:
                    if let target = applyTargetCard {
                        ApplyModeView(
                            card: target,
                            fsrsState: state(for: target.id)
                        ) {
                            session.applyTargetCardId = nil
                            revealed = false
                            session.refreshReviewQueue()
                        }
                        .id(target.id)
                    } else {
                        emptyState
                    }
                }
            }
            .padding(28)
        }
        .onAppear { session.refreshReviewQueue() }
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("Ôn tập nhẹ nhàng")
                .font(WarmEditorialTheme.headwordFont(size: 28))
                .foregroundStyle(WarmEditorialTheme.ink)
            Text("Đã ôn \(session.reviewedTodayCount) · Còn \(session.remainingSlots) / \(session.settings.dailyCardCap) thẻ hôm nay · Không áp lực streak.")
                .font(WarmEditorialTheme.bodyFont(size: 13))
                .foregroundStyle(WarmEditorialTheme.muted)
        }
    }

    private var emptyState: some View {
        EditorialCard {
            VStack(alignment: .leading, spacing: 6) {
                Text("Hôm nay nhẹ nhàng vậy là đủ")
                    .font(WarmEditorialTheme.headwordFont(size: 20))
                    .foregroundStyle(WarmEditorialTheme.ink)
                Text("Không còn thẻ đến hạn trong giới hạn hôm nay. Tra và lưu thêm cụm từ mới ở tab Tra cứu bất cứ khi nào bạn gặp nhé.")
                    .font(WarmEditorialTheme.bodyFont(size: 13))
                    .foregroundStyle(WarmEditorialTheme.muted)
            }
        }
    }

    private var currentCard: CardEntity? {
        guard let id = session.reviewQueue.first?.id else { return nil }
        return cards.first { $0.id == id && $0.deletedAt == nil }
    }

    private var applyTargetCard: CardEntity? {
        if let targetId = session.applyTargetCardId,
           let match = cards.first(where: { $0.id == targetId && $0.deletedAt == nil }) {
            return match
        }
        return currentCard
    }

    private func state(for cardId: String) -> FsrsStateEntity? {
        states.first { $0.cardId == cardId }
    }

    @ViewBuilder
    private func reviewCard(_ card: CardEntity, state: FsrsStateEntity) -> some View {
        EditorialCard {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    Text("TẦNG 1 · NHỚ NHANH / CLOZE")
                        .font(WarmEditorialTheme.bodyFont(size: 11, weight: .semibold))
                        .foregroundStyle(WarmEditorialTheme.muted)
                    Spacer()
                    if state.reps > 0 {
                        Text("Đã ôn \(state.reps) lần")
                            .font(WarmEditorialTheme.bodyFont(size: 11))
                            .foregroundStyle(WarmEditorialTheme.muted)
                    }
                }

                Text(card.cueVi)
                    .font(WarmEditorialTheme.bodyFont(size: 16, weight: .medium))
                    .foregroundStyle(WarmEditorialTheme.ink)

                Text(card.clozePrompt)
                    .font(WarmEditorialTheme.headwordFont(size: 18, weight: .regular))
                    .italic()
                    .foregroundStyle(WarmEditorialTheme.ink)
                    .padding(12)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(WarmEditorialTheme.backgroundSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: WarmEditorialTheme.controlCornerRadius))

                if !card.tags.isEmpty {
                    FlowTagLayout {
                        ForEach(card.tags, id: \.self) { tag in
                            TagChip(text: tag)
                        }
                    }
                }

                if revealed {
                    Divider()

                    HStack(alignment: .firstTextBaseline, spacing: 8) {
                        Text(card.term)
                            .font(WarmEditorialTheme.headwordFont(size: 26))
                            .foregroundStyle(WarmEditorialTheme.accent)
                        Spacer()
                        AudioPlayButton(text: card.term, accent: .us, cardId: card.id)
                        AudioPlayButton(text: card.term, accent: .uk, cardId: card.id)
                    }
                    Text("\(card.ipa) · \(card.partOfSpeech) · \(card.register)")
                        .font(WarmEditorialTheme.bodyFont(size: 12))
                        .foregroundStyle(WarmEditorialTheme.muted)
                    Text(card.nuanceVi)
                        .font(WarmEditorialTheme.bodyFont(size: 13))
                        .foregroundStyle(WarmEditorialTheme.ink)
                    VStack(alignment: .leading, spacing: 3) {
                        Text("“\(card.exampleEn)”")
                            .font(WarmEditorialTheme.headwordFont(size: 15, weight: .regular))
                            .italic()
                            .foregroundStyle(WarmEditorialTheme.ink)
                        Text(card.exampleVi)
                            .font(WarmEditorialTheme.bodyFont(size: 12))
                            .foregroundStyle(WarmEditorialTheme.muted)
                    }
                    .padding(10)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(WarmEditorialTheme.saved.opacity(0.08))
                    .clipShape(RoundedRectangle(cornerRadius: WarmEditorialTheme.controlCornerRadius))

                    Text("CHỌN NHỊP ÔN FSRS")
                        .font(WarmEditorialTheme.bodyFont(size: 11, weight: .semibold))
                        .foregroundStyle(WarmEditorialTheme.muted)
                        .padding(.top, 4)

                    RatingBar(intervals: FSRSScheduler().previewIntervals(for: state.fsrsCard, now: .now)) { rating in
                        session.rate(cardId: card.id, rating: rating, mode: .cloze)
                        revealed = false
                    }
                } else {
                    HStack(spacing: 10) {
                        Button("Hiện đáp án") { revealed = true }
                            .buttonStyle(.borderedProminent)
                            .tint(WarmEditorialTheme.accent)
                        Button("Tự đặt câu (Apply)") {
                            session.applyTargetCardId = card.id
                            session.reviewMode = .apply
                        }
                        .buttonStyle(.bordered)
                    }
                }
            }
        }
    }
}
