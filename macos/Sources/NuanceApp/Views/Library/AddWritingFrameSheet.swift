import NuanceCore
import SwiftUI

private enum AddWritingTab: String, CaseIterable, Identifiable {
    case extract = "Tách tự động (AI)"
    case manual = "Tự nhập tay"

    var id: String { rawValue }
}

private struct DraftFrameItem: Identifiable {
    let id: String
    var isSelected: Bool = true
    var frame: String
    var functionVi: String
    var category: String
    var register: String
    var registerLevel: Int
    var nuanceVi: String
    var exampleEn: String
    var exampleVi: String
    var clozePrompt: String
    var tagsText: String

    init(_ extracted: ExtractedFrame) {
        id = extracted.id
        frame = extracted.frame
        functionVi = extracted.functionVi
        category = extracted.category
        register = extracted.register
        registerLevel = extracted.registerLevel ?? 5
        nuanceVi = extracted.nuanceVi
        exampleEn = extracted.exampleEn
        exampleVi = extracted.exampleVi
        clozePrompt = extracted.clozePrompt
        tagsText = extracted.suggestedTags.joined(separator: ", ")
    }

    func toExtractedFrame() -> ExtractedFrame {
        let tags = tagsText
            .split(separator: ",")
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines).trimmingCharacters(in: CharacterSet(charactersIn: "#")) }
            .filter { !$0.isEmpty }
        return ExtractedFrame(
            id: id,
            frame: frame.trimmingCharacters(in: .whitespacesAndNewlines),
            functionVi: functionVi.trimmingCharacters(in: .whitespacesAndNewlines),
            category: category.trimmingCharacters(in: .whitespacesAndNewlines),
            register: register.trimmingCharacters(in: .whitespacesAndNewlines),
            registerLevel: registerLevel,
            nuanceVi: nuanceVi.trimmingCharacters(in: .whitespacesAndNewlines),
            exampleEn: exampleEn.trimmingCharacters(in: .whitespacesAndNewlines),
            exampleVi: exampleVi.trimmingCharacters(in: .whitespacesAndNewlines),
            clozePrompt: clozePrompt.trimmingCharacters(in: .whitespacesAndNewlines),
            suggestedTags: tags.isEmpty ? ["Writing"] : tags
        )
    }
}

struct AddWritingFrameSheet: View {
    @Environment(AppSession.self) private var session
    @Environment(\.dismiss) private var dismiss

    @State private var tab: AddWritingTab = .extract
    @State private var rawInput = ""
    @State private var contextHint = "IELTS Writing Task 1"
    @State private var isExtracting = false
    @State private var extractError: String?
    @State private var drafts: [DraftFrameItem] = []

    // Manual entry fields
    @State private var manualFrame = ""
    @State private var manualFunction = ""
    @State private var manualCategory = "Task 1 · So sánh"
    @State private var manualNuance = ""
    @State private var manualExampleEn = ""
    @State private var manualExampleVi = ""
    @State private var manualCloze = ""
    @State private var manualTags = "Writing, Task1"

    private var selectedDrafts: [DraftFrameItem] {
        drafts.filter { $0.isSelected && !$0.frame.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            header
            Picker("Chế độ thêm", selection: $tab) {
                ForEach(AddWritingTab.allCases) { item in
                    Text(item.rawValue).tag(item)
                }
            }
            .pickerStyle(.segmented)
            .labelsHidden()

            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    if tab == .extract {
                        extractSection
                    } else {
                        manualSection
                    }
                }
                .padding(.vertical, 4)
            }

            Divider()
            footer
        }
        .padding(24)
        .frame(width: 660, height: 590)
        .background(WarmEditorialTheme.background)
    }

    private var header: some View {
        HStack(alignment: .top) {
            VStack(alignment: .leading, spacing: 4) {
                Text("Thêm câu hay / Khung câu Writing")
                    .font(WarmEditorialTheme.bodyFont(size: 20, weight: .bold))
                    .foregroundStyle(WarmEditorialTheme.ink)
                Text("Dán 1 câu mẫu hoặc cả đoạn ghi chú nhiều khung câu — AI sẽ tự tách, bạn sửa nhanh rồi lưu vào lịch Writing.")
                    .font(WarmEditorialTheme.bodyFont(size: 13.5))
                    .foregroundStyle(WarmEditorialTheme.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer()
            Button { dismiss() } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(WarmEditorialTheme.muted)
                    .frame(width: 28, height: 28)
                    .background(WarmEditorialTheme.sunk, in: Circle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Đóng")
        }
    }

    private var extractSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            VStack(alignment: .leading, spacing: 6) {
                Text("NỘI DUNG GỐC")
                    .font(WarmEditorialTheme.bodyFont(size: 11, weight: .bold))
                    .foregroundStyle(WarmEditorialTheme.muted)
                TextEditor(text: $rawInput)
                    .font(WarmEditorialTheme.bodyFont(size: 14))
                    .scrollContentBackground(.hidden)
                    .padding(10)
                    .frame(minHeight: 130, maxHeight: 170)
                    .background(WarmEditorialTheme.surface, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 14, style: .continuous)
                            .strokeBorder(WarmEditorialTheme.border)
                    )
                    .overlay(alignment: .topLeading) {
                        if rawInput.isEmpty {
                            Text("Ví dụ:\n• Xếp hạng nối tiếp: A ranked first at X%, followed by B (Y%) and C (Z%).\n• Bằng nhau: A, B, and C shared the same figure, at X%.\n(Hoặc dán 1 câu mẫu band 8.0 bất kỳ)")
                                .font(WarmEditorialTheme.bodyFont(size: 13.5))
                                .foregroundStyle(WarmEditorialTheme.muted.opacity(0.65))
                                .padding(.horizontal, 15)
                                .padding(.vertical, 10)
                                .allowsHitTesting(false)
                        }
                    }
            }

            HStack(spacing: 10) {
                TextField("Ngữ cảnh (tùy chọn)", text: $contextHint)
                    .textFieldStyle(.plain)
                    .font(WarmEditorialTheme.bodyFont(size: 13.5))
                    .padding(.horizontal, 12)
                    .frame(height: 36)
                    .background(WarmEditorialTheme.surface, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 10, style: .continuous)
                            .strokeBorder(WarmEditorialTheme.border)
                    )

                Button {
                    Task { await runExtract() }
                } label: {
                    HStack(spacing: 7) {
                        if isExtracting {
                            ProgressView().controlSize(.small)
                            Text("Đang tách…")
                        } else {
                            Image(systemName: "sparkles")
                            Text("Tách khung câu")
                        }
                    }
                }
                .buttonStyle(PillButtonStyle(fill: WarmEditorialTheme.ink))
                .disabled(rawInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || isExtracting)
            }

            if let extractError {
                Text(extractError)
                    .font(WarmEditorialTheme.bodyFont(size: 13))
                    .foregroundStyle(WarmEditorialTheme.accent)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(WarmEditorialTheme.accent.opacity(0.12), in: RoundedRectangle(cornerRadius: 10, style: .continuous))
            }

            if !drafts.isEmpty {
                HStack {
                    Text("ĐÃ TÁCH \(drafts.count) KHUNG CÂU (CÓ THỂ CHỈNH SỬA)")
                        .font(WarmEditorialTheme.bodyFont(size: 11, weight: .bold))
                        .foregroundStyle(WarmEditorialTheme.saved)
                    Spacer()
                }
                .padding(.top, 4)

                ForEach($drafts) { $draft in
                    draftCard($draft)
                }
            }
        }
    }

    private func draftCard(_ draft: Binding<DraftFrameItem>) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 10) {
                Toggle(isOn: draft.isSelected) {
                    EmptyView()
                }
                .toggleStyle(.checkbox)
                .labelsHidden()
                TextField("Chức năng (khi nào dùng)", text: draft.functionVi)
                    .textFieldStyle(.plain)
                    .font(WarmEditorialTheme.bodyFont(size: 14, weight: .semibold))
                    .foregroundStyle(WarmEditorialTheme.ink)
                TextField("Phân loại", text: draft.category)
                    .textFieldStyle(.plain)
                    .font(WarmEditorialTheme.bodyFont(size: 12))
                    .foregroundStyle(WarmEditorialTheme.muted)
                    .frame(width: 140)
                    .multilineTextAlignment(.trailing)
            }

            labeledField("Khung câu xương sống", text: draft.frame, isEnglish: true)
            labeledField("Ghi chú ngữ pháp / bẫy hay sai", text: draft.nuanceVi, isEnglish: false)
            labeledField("Ví dụ hoàn chỉnh", text: draft.exampleEn, isEnglish: true)
            labeledField("Tags (cách nhau dấu phẩy)", text: draft.tagsText, isEnglish: false)
        }
        .padding(14)
        .background(WarmEditorialTheme.surface, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .strokeBorder(draft.wrappedValue.isSelected ? WarmEditorialTheme.saved.opacity(0.5) : WarmEditorialTheme.border)
        )
        .opacity(draft.wrappedValue.isSelected ? 1 : 0.6)
    }

    private var manualSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            labeledField("Khung câu / Câu hay *", text: $manualFrame, isEnglish: true)
            labeledField("Chức năng (khi nào dùng) *", text: $manualFunction, isEnglish: false)
            HStack(spacing: 10) {
                labeledField("Phân loại", text: $manualCategory, isEnglish: false)
                labeledField("Tags", text: $manualTags, isEnglish: false)
            }
            labeledField("Ghi chú ngữ pháp / bẫy hay sai", text: $manualNuance, isEnglish: false)
            labeledField("Ví dụ hoàn chỉnh", text: $manualExampleEn, isEnglish: true)
            labeledField("Dịch ví dụ (tùy chọn)", text: $manualExampleVi, isEnglish: false)
            labeledField("Câu đục lỗ (dùng ______ cho cụm nối, tùy chọn)", text: $manualCloze, isEnglish: true)
        }
        .padding(16)
        .background(WarmEditorialTheme.surface, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .strokeBorder(WarmEditorialTheme.border)
        )
    }

    private func labeledField(_ label: String, text: Binding<String>, isEnglish: Bool) -> some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(label)
                .font(WarmEditorialTheme.bodyFont(size: 11.5, weight: .medium))
                .foregroundStyle(WarmEditorialTheme.muted)
            TextField(label, text: text, axis: .vertical)
                .textFieldStyle(.plain)
                .labelsHidden()
                .font(isEnglish ? WarmEditorialTheme.englishFont(size: 14.5, weight: .medium) : WarmEditorialTheme.bodyFont(size: 13.5))
                .foregroundStyle(WarmEditorialTheme.ink)
                .lineLimit(1...3)
                .padding(.horizontal, 10)
                .padding(.vertical, 7)
                .background(WarmEditorialTheme.background, in: RoundedRectangle(cornerRadius: 9, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 9, style: .continuous)
                        .strokeBorder(WarmEditorialTheme.border)
                )
        }
    }

    private var footer: some View {
        HStack {
            Button("Hủy") { dismiss() }
                .buttonStyle(PillButtonStyle(fill: nil))
            Spacer()
            if tab == .extract {
                Button("Lưu \(selectedDrafts.count) khung câu") {
                    let frames = selectedDrafts.map { $0.toExtractedFrame() }
                    _ = session.saveWritingFrames(frames, sourceQuery: rawInput)
                    dismiss()
                }
                .buttonStyle(PillButtonStyle(fill: WarmEditorialTheme.saved))
                .disabled(selectedDrafts.isEmpty)
            } else {
                let canSave = !manualFrame.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                    && !manualFunction.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                Button("Lưu vào kho") {
                    let tags = manualTags
                        .split(separator: ",")
                        .map { $0.trimmingCharacters(in: .whitespacesAndNewlines).trimmingCharacters(in: CharacterSet(charactersIn: "#")) }
                        .filter { !$0.isEmpty }
                    let frame = ExtractedFrame(
                        frame: manualFrame,
                        functionVi: manualFunction,
                        category: manualCategory.isEmpty ? "Writing" : manualCategory,
                        register: "Học thuật / Writing",
                        registerLevel: 5,
                        nuanceVi: manualNuance.isEmpty ? manualFunction : manualNuance,
                        exampleEn: manualExampleEn.isEmpty ? manualFrame : manualExampleEn,
                        exampleVi: manualExampleVi,
                        clozePrompt: manualCloze,
                        suggestedTags: tags.isEmpty ? ["Writing"] : tags
                    )
                    _ = session.saveWritingFrames([frame], sourceQuery: nil)
                    dismiss()
                }
                .buttonStyle(PillButtonStyle(fill: WarmEditorialTheme.saved))
                .disabled(!canSave)
            }
        }
    }

    private func runExtract() async {
        extractError = nil
        isExtracting = true
        defer { isExtracting = false }
        do {
            let extracted = try await session.extractWritingFrames(input: rawInput, contextHint: contextHint)
            drafts = extracted.map(DraftFrameItem.init)
        } catch {
            extractError = error.localizedDescription
        }
    }
}
