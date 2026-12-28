import NuanceCore
import SwiftData
import SwiftUI

struct LibraryView: View {
    @Environment(AppSession.self) private var session
    @Query(
        filter: #Predicate<CardEntity> { $0.deletedAt == nil },
        sort: \CardEntity.updatedAt,
        order: .reverse
    ) private var cards: [CardEntity]
    @Query private var states: [FsrsStateEntity]

    @State private var searchText = ""
    @State private var selectedTag: String?
    @State private var selectedTypeFilter: CardType?
    @State private var showsDueOnly = false
    @State private var selectedID: String?
    @State private var cardToDelete: CardEntity?
    @FocusState private var isListFocused: Bool

    var body: some View {
        let stateByID = Dictionary(states.map { ($0.cardId, $0) }, uniquingKeysWith: { first, _ in first })
        let rows = filtered(stateByID)
        let selected = rows.first { $0.id == selectedID } ?? rows.first

        Group {
            if cards.isEmpty {
                emptyLibrary
            } else {
                HStack(spacing: 0) {
                    sidebar(rows: rows, selected: selected, stateByID: stateByID)
                        .frame(width: 330)
                    Divider().ignoresSafeArea()
                    if let selected {
                        detail(selected, state: stateByID[selected.id])
                    } else {
                        Color.clear
                    }
                }
            }
        }
        .confirmationDialog(
            "Xóa “\(cardToDelete?.term ?? "")” khỏi kho từ?",
            isPresented: Binding(get: { cardToDelete != nil }, set: { if !$0 { cardToDelete = nil } }),
            presenting: cardToDelete
        ) { card in
            Button("Xóa thẻ", role: .destructive) { session.deleteCard(card) }
            Button("Giữ lại", role: .cancel) {}
        } message: { _ in
            Text("Lịch ôn của thẻ cũng bị xóa.")
        }
        .sheet(isPresented: Bindable(session).isAddWritingSheetPresented) {
            AddWritingFrameSheet()
                .environment(session)
        }
    }

    private func sidebar(rows: [CardEntity], selected: CardEntity?, stateByID: [String: FsrsStateEntity]) -> some View {
        VStack(spacing: 9) {
            HStack(spacing: 8) {
                HStack(spacing: 9) {
                    Image(systemName: "magnifyingglass").foregroundStyle(WarmEditorialTheme.muted)
                    TextField("Tìm trong kho từ", text: $searchText)
                        .textFieldStyle(.plain)
                        .font(WarmEditorialTheme.bodyFont(size: 14))
                    if !searchText.isEmpty {
                        Button { searchText = "" } label: { Image(systemName: "xmark.circle.fill") }
                            .buttonStyle(.plain)
                            .foregroundStyle(WarmEditorialTheme.muted)
                            .accessibilityLabel("Xóa từ khóa")
                    }
                }
                .padding(.horizontal, 14)
                .frame(height: 38)
                .background(WarmEditorialTheme.sunk, in: Capsule())

                Button {
                    session.isAddWritingSheetPresented = true
                } label: {
                    HStack(spacing: 4) {
                        Image(systemName: "plus")
                            .font(.system(size: 12, weight: .bold))
                        Text("Writing")
                            .font(WarmEditorialTheme.bodyFont(size: 12.5, weight: .semibold))
                    }
                    .foregroundStyle(WarmEditorialTheme.ink)
                    .padding(.horizontal, 11)
                    .frame(height: 38)
                    .background(WarmEditorialTheme.sunk, in: Capsule())
                }
                .buttonStyle(PressableStyle())
                .help("Thêm câu hay / khung câu Writing")
            }
            .padding(.horizontal, 14)

            HStack(spacing: 4) {
                filterButton("Tất cả", isOn: selectedTypeFilter == nil) { selectedTypeFilter = nil }
                filterButton("Từ vựng", isOn: selectedTypeFilter == .vocab) { selectedTypeFilter = .vocab }
                filterButton("Writing", isOn: selectedTypeFilter == .frame) { selectedTypeFilter = .frame }
                Spacer()
            }
            .padding(.horizontal, 14)

            HStack(spacing: 4) {
                filterButton("Mọi hạn", isOn: !showsDueOnly) { showsDueOnly = false }
                filterButton("Đến hạn", isOn: showsDueOnly) { showsDueOnly = true }
                Spacer()
                Picker("Tag", selection: $selectedTag) {
                    Text("Mọi tag").tag(String?.none)
                    ForEach(allTags, id: \.self) { Text("#\($0)").tag(String?.some($0)) }
                }
                .labelsHidden()
                .fixedSize()
            }
            .padding(.horizontal, 14)

            if rows.isEmpty {
                Text("Không có từ nào khớp. Thử bỏ bớt bộ lọc.")
                    .font(WarmEditorialTheme.bodyFont(size: 14))
                    .foregroundStyle(WarmEditorialTheme.muted)
                    .multilineTextAlignment(.center)
                    .padding(.top, 40)
                Spacer()
            } else {
                list(rows: rows, selected: selected, stateByID: stateByID)
            }
        }
        .padding(.top, 12)
    }

    private func list(rows: [CardEntity], selected: CardEntity?, stateByID: [String: FsrsStateEntity]) -> some View {
        ScrollViewReader { proxy in
            ScrollView {
                LazyVStack(spacing: 2) {
                    ForEach(rows, id: \.id) { card in
                        LibraryRow(
                            card: card,
                            due: DueStatus(stateByID[card.id]),
                            isSelected: card.id == selected?.id
                        ) {
                            selectedID = card.id
                            isListFocused = true
                        }
                        .id(card.id)
                        .contextMenu {
                            Button("Tự đặt câu") { session.practiceCardInApply(cardId: card.id) }
                            Button("Xóa thẻ", role: .destructive) { cardToDelete = card }
                        }
                    }
                }
                // Inside the scroll view, so the shadow of the selected row is not cut off.
                .padding(.horizontal, 14)
                .padding(.bottom, 16)
            }
            .focusable()
            .focused($isListFocused)
            .focusEffectDisabled()
            .onKeyPress(.upArrow) { move(-1, in: rows, from: selected, proxy) }
            .onKeyPress(.downArrow) { move(1, in: rows, from: selected, proxy) }
            .onAppear { isListFocused = true }
        }
    }

    private func move(
        _ step: Int,
        in rows: [CardEntity],
        from selected: CardEntity?,
        _ proxy: ScrollViewProxy
    ) -> KeyPress.Result {
        guard let selected, let index = rows.firstIndex(where: { $0.id == selected.id }),
              rows.indices.contains(index + step) else { return .ignored }
        selectedID = rows[index + step].id
        proxy.scrollTo(rows[index + step].id)
        return .handled
    }

    private func detail(_ card: CardEntity, state: FsrsStateEntity?) -> some View {
        let entry = EntryContent(card)
        return ScrollView {
            EntryDetail(entry: entry) {
                VStack(alignment: .leading, spacing: 18) {
                    TagLine(tags: card.tags)
                    Divider()
                    HStack(spacing: 12) {
                        VStack(alignment: .leading, spacing: 5) {
                            HStack(spacing: 8) {
                                Text(DueStatus(state).sentence)
                                    .font(WarmEditorialTheme.bodyFont(size: 14))
                                    .foregroundStyle(WarmEditorialTheme.ink)
                                MasteryStageBadge(
                                    stage: state?.stage ?? .passive,
                                    streak: state?.stageStreak ?? 0
                                )
                            }
                            Text((state?.reps ?? 0) > 0 ? "Đã ôn \(state?.reps ?? 0) lần" : "Chưa ôn lần nào")
                                .font(WarmEditorialTheme.bodyFont(size: 13))
                                .foregroundStyle(WarmEditorialTheme.muted)
                        }
                        Spacer()
                        Button { cardToDelete = card } label: {
                            Image(systemName: "trash")
                                .font(.system(size: 14, weight: .medium))
                                .foregroundStyle(WarmEditorialTheme.ink)
                                .frame(width: 40, height: 40)
                                .background(WarmEditorialTheme.sunk, in: Circle())
                                .contentShape(Circle())
                        }
                        .buttonStyle(PressableStyle())
                        .help("Xóa thẻ")
                        .accessibilityLabel("Xóa thẻ")
                        Button("Tự đặt câu") { session.practiceCardInApply(cardId: card.id) }
                            .buttonStyle(PillButtonStyle(fill: WarmEditorialTheme.levelColor(entry.level)))
                    }
                }
            }
            .frame(maxWidth: 680, alignment: .leading)
            .padding(.horizontal, 36)
            .padding(.vertical, 26)
            .frame(maxWidth: .infinity)
        }
        .id(card.id)
    }

    private var emptyLibrary: some View {
        VStack(spacing: 8) {
            Text("Kho từ đang trống")
                .font(WarmEditorialTheme.bodyFont(size: 27, weight: .bold))
                .foregroundStyle(WarmEditorialTheme.ink)
            Text("Tra một từ rồi bấm Lưu vào kho. Từ đó sẽ nằm ở đây và vào lịch ôn.")
                .font(WarmEditorialTheme.bodyFont(size: 16))
                .foregroundStyle(WarmEditorialTheme.muted)
                .multilineTextAlignment(.center)
                .padding(.bottom, 16)
            HStack(spacing: 10) {
                Button("Tra từ đầu tiên") { session.selectedTab = .lookup }
                    .buttonStyle(PillButtonStyle(fill: WarmEditorialTheme.ink))
                Button("Thêm khung Writing") { session.isAddWritingSheetPresented = true }
                    .buttonStyle(PillButtonStyle(fill: nil))
            }
        }
        .padding(40)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private func filterButton(_ title: String, isOn: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(WarmEditorialTheme.bodyFont(size: 13, weight: isOn ? .semibold : .regular))
                .foregroundStyle(isOn ? WarmEditorialTheme.background : WarmEditorialTheme.muted)
                .padding(.horizontal, 13)
                .frame(height: 29)
                .background(isOn ? WarmEditorialTheme.ink : .clear, in: Capsule())
                .contentShape(Capsule())
        }
        .buttonStyle(PressableStyle())
        .accessibilityAddTraits(isOn ? .isSelected : [])
    }

    private func filtered(_ stateByID: [String: FsrsStateEntity]) -> [CardEntity] {
        let needle = searchText.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        return cards.filter { card in
            if let selectedTypeFilter, card.kind != selectedTypeFilter { return false }
            if showsDueOnly, !DueStatus(stateByID[card.id]).isDue { return false }
            if let selectedTag, !card.tags.contains(where: { $0.caseInsensitiveCompare(selectedTag) == .orderedSame }) {
                return false
            }
            guard !needle.isEmpty else { return true }
            return [card.term, card.nuanceVi, card.exampleEn, card.cueVi].contains { $0.lowercased().contains(needle) }
                || card.tags.contains { $0.lowercased().contains(needle) }
        }
    }

    private var allTags: [String] {
        Array(Set(cards.flatMap(\.tags))).sorted()
    }
}

private struct DueStatus {
    /// Nil when the card is due now.
    let timeLeft: String?

    init(_ state: FsrsStateEntity?, now: Date = .now) {
        guard let state, state.dueAt > now else {
            timeLeft = nil
            return
        }
        timeLeft = FSRSScheduler.formatInterval(from: now, to: state.dueAt)
    }

    var isDue: Bool { timeLeft == nil }
    var label: String { timeLeft.map { "\($0) nữa" } ?? "Đến hạn" }
    var sentence: String { timeLeft.map { "Ôn lại sau \($0)" } ?? "Đến hạn ôn hôm nay" }
}

private struct LibraryRow: View {
    let card: CardEntity
    let due: DueStatus
    let isSelected: Bool
    var action: () -> Void

    @State private var isHovered = false

    var body: some View {
        let level = RegisterLevel(level: card.registerLevel)
        let isFrame = card.kind == .frame
        Button(action: action) {
            VStack(alignment: .leading, spacing: 3) {
                HStack(alignment: isFrame ? .top : .center, spacing: 11) {
                    LevelDot(level: level)
                        .padding(.top, isFrame ? 5 : 0)
                    Text(card.term)
                        .font(WarmEditorialTheme.englishFont(size: isFrame ? 14 : 16.5, weight: .semibold))
                        .foregroundStyle(WarmEditorialTheme.ink)
                        .lineLimit(isFrame ? 2 : 1)
                    Spacer(minLength: 6)
                    Text(due.label)
                        .font(WarmEditorialTheme.bodyFont(size: 12, weight: due.isDue ? .semibold : .regular))
                        .foregroundStyle(due.isDue ? WarmEditorialTheme.accent : WarmEditorialTheme.muted)
                        .fixedSize()
                }
                HStack(spacing: 6) {
                    if isFrame {
                        Text("Writing")
                            .font(WarmEditorialTheme.bodyFont(size: 10.5, weight: .bold))
                            .foregroundStyle(WarmEditorialTheme.levelColor(level))
                            .padding(.horizontal, 6)
                            .padding(.vertical, 1.5)
                            .background(WarmEditorialTheme.levelColor(level).opacity(0.14), in: Capsule())
                        Text(card.cueVi)
                            .font(WarmEditorialTheme.bodyFont(size: 12.5))
                            .foregroundStyle(WarmEditorialTheme.muted)
                            .lineLimit(1)
                    } else {
                        (
                            Text(level?.label ?? card.register)
                                .fontWeight(.semibold)
                                .foregroundStyle(level == nil ? WarmEditorialTheme.muted : WarmEditorialTheme.levelColor(level))
                            + Text("  \(card.nuanceVi)").foregroundStyle(WarmEditorialTheme.muted)
                        )
                        .font(WarmEditorialTheme.bodyFont(size: 13))
                        .lineLimit(1)
                    }
                }
                .padding(.leading, 20)
            }
            .padding(.horizontal, 13)
            .padding(.vertical, 10)
            .background {
                let shape = RoundedRectangle(cornerRadius: 18, style: .continuous)
                if isSelected {
                    shape
                        .fill(WarmEditorialTheme.surface)
                        .overlay(shape.strokeBorder(WarmEditorialTheme.border))
                        .shadow(color: .black.opacity(0.06), radius: 8, y: 3)
                } else {
                    shape.fill(WarmEditorialTheme.ink.opacity(isHovered ? 0.06 : 0))
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(PressableStyle())
        .onHover { isHovered = $0 }
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}
