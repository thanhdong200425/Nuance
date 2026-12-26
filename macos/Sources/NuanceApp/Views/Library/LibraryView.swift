import SwiftData
import SwiftUI

struct LibraryView: View {
    @Environment(AppSession.self) private var session
    @Query(sort: \CardEntity.updatedAt, order: .reverse) private var cards: [CardEntity]
    @State private var selectedTag: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text("Kho từ đã lưu")
                .font(WarmEditorialTheme.headwordFont(size: 28))
                .foregroundStyle(WarmEditorialTheme.ink)
            Text("Lưu 1 chạm — AI tự gắn tag ngữ cảnh.")
                .font(WarmEditorialTheme.bodyFont(size: 13))
                .foregroundStyle(WarmEditorialTheme.muted)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack {
                    tagButton("All", selected: selectedTag == nil) { selectedTag = nil }
                    ForEach(allTags, id: \.self) { tag in
                        tagButton("#\(tag)", selected: selectedTag == tag) { selectedTag = tag }
                    }
                }
            }

            if filtered.isEmpty {
                EditorialCard {
                    Text("No saved phrases yet. Look something up and tap Save.")
                        .font(WarmEditorialTheme.bodyFont(size: 13))
                        .foregroundStyle(WarmEditorialTheme.muted)
                }
            } else {
                List(filtered, id: \.id) { card in
                    VStack(alignment: .leading, spacing: 6) {
                        HStack {
                            Text(card.term)
                                .font(WarmEditorialTheme.headwordFont(size: 18))
                            Spacer()
                            AudioPlayButton(text: card.term)
                        }
                        Text(card.nuanceVi)
                            .font(WarmEditorialTheme.bodyFont(size: 12))
                            .foregroundStyle(WarmEditorialTheme.muted)
                        HStack {
                            ForEach(card.tags, id: \.self) { TagChip(text: $0) }
                        }
                    }
                    .padding(.vertical, 6)
                    .listRowBackground(WarmEditorialTheme.surface)
                    .contextMenu {
                        Button("Delete", role: .destructive) {
                            try? LibraryStore.softDelete(card, context: session.context)
                            session.refreshReviewQueue()
                        }
                    }
                }
                .scrollContentBackground(.hidden)
            }
        }
        .padding(28)
    }

    private var activeCards: [CardEntity] {
        cards.filter { $0.deletedAt == nil }
    }

    private var filtered: [CardEntity] {
        guard let selectedTag else { return activeCards }
        return activeCards.filter { $0.tags.contains(where: { $0.caseInsensitiveCompare(selectedTag) == .orderedSame }) }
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
