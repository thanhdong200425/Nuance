import NuanceCore
import SwiftData
import SwiftUI

struct ReviewView: View {
    @Environment(AppSession.self) private var session
    @Query private var cards: [CardEntity]
    @Query private var states: [FsrsStateEntity]

    @State private var revealed = false
    @State private var showApply = false
    @State private var applyCard: CardEntity?

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                header
                if showApply, let applyCard {
                    ApplyModeView(card: applyCard) {
                        showApply = false
                        self.applyCard = nil
                        revealed = false
                        session.refreshReviewQueue()
                    }
                } else if let current = currentCard, let state = currentState {
                    reviewCard(current, state: state)
                } else {
                    emptyState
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
            Text("\(session.reviewedTodayCount) reviewed today · \(session.remainingSlots) slots left of \(session.settings.dailyCardCap)")
                .font(WarmEditorialTheme.bodyFont(size: 13))
                .foregroundStyle(WarmEditorialTheme.muted)
        }
    }

    private var emptyState: some View {
        EditorialCard {
            VStack(alignment: .leading, spacing: 6) {
                Text("You’re caught up")
                    .font(WarmEditorialTheme.headwordFont(size: 20))
                Text("No due cards in today’s gentle cap. Save a phrase from Lookup whenever you meet one.")
                    .font(WarmEditorialTheme.bodyFont(size: 13))
                    .foregroundStyle(WarmEditorialTheme.muted)
            }
        }
    }

    private var currentCard: CardEntity? {
        guard let id = session.reviewQueue.first?.id else { return nil }
        return cards.first { $0.id == id && $0.deletedAt == nil }
    }

    private var currentState: FsrsStateEntity? {
        guard let id = currentCard?.id else { return nil }
        return states.first { $0.cardId == id }
    }

    @ViewBuilder
    private func reviewCard(_ card: CardEntity, state: FsrsStateEntity) -> some View {
        EditorialCard {
            VStack(alignment: .leading, spacing: 12) {
                Text(card.cueVi)
                    .font(WarmEditorialTheme.bodyFont(size: 16))
                    .foregroundStyle(WarmEditorialTheme.ink)
                Text(card.clozePrompt)
                    .font(WarmEditorialTheme.headwordFont(size: 18, weight: .regular))
                    .foregroundStyle(WarmEditorialTheme.ink)

                if revealed {
                    HStack(alignment: .firstTextBaseline) {
                        Text(card.term)
                            .font(WarmEditorialTheme.headwordFont(size: 26))
                        Spacer()
                        AudioPlayButton(text: card.term)
                    }
                    Text("\(card.ipa) · \(card.partOfSpeech)")
                        .font(WarmEditorialTheme.monoFont(size: 12))
                        .foregroundStyle(WarmEditorialTheme.muted)
                    Text(card.nuanceVi)
                        .font(WarmEditorialTheme.bodyFont(size: 13))
                    Text(card.exampleEn)
                        .font(WarmEditorialTheme.headwordFont(size: 15, weight: .regular))
                    RatingBar(intervals: FSRSScheduler().previewIntervals(for: state.fsrsCard, now: .now)) { rating in
                        session.rate(cardId: card.id, rating: rating, mode: .cloze)
                        applyCard = card
                        showApply = rating != .again
                        revealed = false
                    }
                } else {
                    Button("Reveal") { revealed = true }
                        .buttonStyle(.borderedProminent)
                        .tint(WarmEditorialTheme.accent)
                }
            }
        }
    }
}
