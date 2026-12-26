import NuanceCore
import SwiftData
import SwiftUI

struct LibraryView: View {
    @Environment(AppSession.self) private var session
    @Query(sort: \CardEntity.updatedAt, order: .reverse) private var cards: [CardEntity]
    @Query private var states: [FsrsStateEntity]

    @State private var searchText = ""
    @State private var selectedTag: String?
    @State private var selectedCard: CardEntity?

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            VStack(alignment: .leading, spacing: 4) {
                Text("Kho từ đã lưu")
                    .font(WarmEditorialTheme.headwordFont(size: 28))
                    .foregroundStyle(WarmEditorialTheme.ink)
                Text("\(activeCards.count) thẻ đã lưu · \(dueCount) đến hạn ôn hôm nay · Lưu 1 chạm với tag AI.")
                    .font(WarmEditorialTheme.bodyFont(size: 13))
                    .foregroundStyle(WarmEditorialTheme.muted)
            }

            HStack(spacing: 8) {
                Image(systemName: "magnifyingglass")
                    .foregroundStyle(WarmEditorialTheme.muted)
                TextField("Lọc theo từ khóa, sắc thái, ví dụ…", text: $searchText)
                    .textFieldStyle(.plain)
                    .font(WarmEditorialTheme.bodyFont(size: 14))
                if !searchText.isEmpty {
                    Button {
                        searchText = ""
                    } label: {
                        Image(systemName: "xmark.circle.fill")
                            .foregroundStyle(WarmEditorialTheme.muted)
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(11)
            .background(WarmEditorialTheme.surface)
            .overlay(
                RoundedRectangle(cornerRadius: WarmEditorialTheme.controlCornerRadius)
                    .stroke(WarmEditorialTheme.border, lineWidth: 1)
            )
            .clipShape(RoundedRectangle(cornerRadius: WarmEditorialTheme.controlCornerRadius))

            if !allTags.isEmpty {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        tagButton("Tất cả", selected: selectedTag == nil) { selectedTag = nil }
                        ForEach(allTags, id: \.self) { tag in
                            tagButton("#\(tag)", selected: selectedTag == tag) { selectedTag = tag }
                        }
                    }
                }
            }

            if filtered.isEmpty {
                EditorialCard {
                    Text(activeCards.isEmpty
                        ? "Kho từ chưa có thẻ nào. Tra cứu ở tab Tra cứu rồi nhấn Lưu để thêm vào kho."
                        : "Không tìm thấy thẻ phù hợp với bộ lọc hiện tại.")
                        .font(WarmEditorialTheme.bodyFont(size: 13))
                        .foregroundStyle(WarmEditorialTheme.muted)
                }
            } else {
                List(filtered, id: \.id) { card in
                    Button {
                        selectedCard = card
                    } label: {
                        VStack(alignment: .leading, spacing: 6) {
                            HStack(alignment: .firstTextBaseline, spacing: 8) {
                                Text(card.term)
                                    .font(WarmEditorialTheme.headwordFont(size: 18))
                                    .foregroundStyle(WarmEditorialTheme.ink)
                                dueBadge(for: card.id)
                                Spacer()
                                AudioPlayButton(text: card.term, cardId: card.id)
                            }
                            Text("\(card.ipa) · \(card.register)")
                                .font(WarmEditorialTheme.bodyFont(size: 11.5))
                                .foregroundStyle(WarmEditorialTheme.muted)
                                .lineLimit(1)
                            Text(card.nuanceVi)
                                .font(WarmEditorialTheme.bodyFont(size: 12.5))
                                .foregroundStyle(WarmEditorialTheme.ink)
                                .lineLimit(2)
                            if !card.tags.isEmpty {
                                FlowTagLayout {
                                    ForEach(card.tags, id: \.self) { TagChip(text: $0) }
                                }
                            }
                        }
                        .padding(.vertical, 6)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .listRowBackground(WarmEditorialTheme.surface)
                    .contextMenu {
                        Button("Luyện Apply") {
                            session.practiceCardInApply(cardId: card.id)
                        }
                        Button("Xóa thẻ", role: .destructive) {
                            session.deleteCard(card)
                        }
                    }
                }
                .scrollContentBackground(.hidden)
            }
        }
        .padding(28)
        .sheet(item: $selectedCard) { card in
            cardDetailSheet(card)
        }
    }

    private func cardDetailSheet(_ card: CardEntity) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(alignment: .top) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(card.term)
                        .font(WarmEditorialTheme.headwordFont(size: 26))
                        .foregroundStyle(WarmEditorialTheme.ink)
                    Text("\(card.ipa) · \(card.partOfSpeech) · \(card.register)")
                        .font(WarmEditorialTheme.bodyFont(size: 12))
                        .foregroundStyle(WarmEditorialTheme.muted)
                }
                Spacer()
                dueBadge(for: card.id)
            }

            HStack(spacing: 8) {
                AudioPlayButton(text: card.term, accent: .us, cardId: card.id)
                AudioPlayButton(text: card.term, accent: .uk, cardId: card.id)
            }

            Text(card.nuanceVi)
                .font(WarmEditorialTheme.bodyFont(size: 13.5))
                .foregroundStyle(WarmEditorialTheme.ink)

            VStack(alignment: .leading, spacing: 4) {
                Text("“\(card.exampleEn)”")
                    .font(WarmEditorialTheme.headwordFont(size: 15, weight: .regular))
                    .italic()
                    .foregroundStyle(WarmEditorialTheme.ink)
                Text(card.exampleVi)
                    .font(WarmEditorialTheme.bodyFont(size: 12))
                    .foregroundStyle(WarmEditorialTheme.muted)
            }
            .padding(12)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(WarmEditorialTheme.backgroundSubtle)
            .clipShape(RoundedRectangle(cornerRadius: WarmEditorialTheme.controlCornerRadius))

            Text("Gợi nhớ: \(card.cueVi)")
                .font(WarmEditorialTheme.bodyFont(size: 12))
                .foregroundStyle(WarmEditorialTheme.muted)

            if !card.tags.isEmpty {
                FlowTagLayout {
                    ForEach(card.tags, id: \.self) { TagChip(text: $0) }
                }
            }

            Divider()

            HStack {
                Button("Luyện Apply") {
                    selectedCard = nil
                    session.practiceCardInApply(cardId: card.id)
                }
                .buttonStyle(.borderedProminent)
                .tint(WarmEditorialTheme.accent)

                Button("Xóa thẻ", role: .destructive) {
                    session.deleteCard(card)
                    selectedCard = nil
                }
                .buttonStyle(.bordered)

                Spacer()

                Button("Đóng") {
                    selectedCard = nil
                }
                .buttonStyle(.bordered)
            }
        }
        .padding(24)
        .frame(width: 480)
        .background(WarmEditorialTheme.background)
        .preferredColorScheme(session.settings.themeMode.colorScheme)
    }

    private func dueBadge(for cardId: String) -> some View {
        let now = Date.now
        let state = states.first { $0.cardId == cardId }
        let isDue = state == nil || state!.dueAt <= now
        let label: String = {
            if isDue { return "Đến hạn" }
            let days = max(1, Int(ceil(state!.dueAt.timeIntervalSince(now) / 86_400)))
            return "Còn \(days) ngày"
        }()
        let tint = isDue ? WarmEditorialTheme.accent : WarmEditorialTheme.saved
        return Text(label)
            .font(WarmEditorialTheme.bodyFont(size: 11, weight: .semibold))
            .foregroundStyle(tint)
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .background(tint.opacity(0.14))
            .clipShape(Capsule())
    }

    private var activeCards: [CardEntity] {
        cards.filter { $0.deletedAt == nil }
    }

    private var dueCount: Int {
        let now = Date.now
        return activeCards.filter { card in
            let state = states.first { $0.cardId == card.id }
            return state == nil || state!.dueAt <= now
        }.count
    }

    private var filtered: [CardEntity] {
        let needle = searchText.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        return activeCards.filter { card in
            let matchesTag = selectedTag == nil || card.tags.contains {
                $0.caseInsensitiveCompare(selectedTag!) == .orderedSame
            }
            guard matchesTag else { return false }
            guard !needle.isEmpty else { return true }
            return card.term.lowercased().contains(needle)
                || card.nuanceVi.lowercased().contains(needle)
                || card.exampleEn.lowercased().contains(needle)
                || card.cueVi.lowercased().contains(needle)
                || card.tags.contains { $0.lowercased().contains(needle) }
        }
    }

    private var allTags: [String] {
        Array(Set(activeCards.flatMap(\.tags))).sorted()
    }

    private func tagButton(_ title: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(title, action: action)
            .buttonStyle(.bordered)
            .tint(selected ? WarmEditorialTheme.saved : WarmEditorialTheme.muted)
    }
}
