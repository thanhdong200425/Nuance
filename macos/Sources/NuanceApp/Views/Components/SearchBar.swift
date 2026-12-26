import SwiftUI

struct SearchBar: View {
    @Binding var text: String
    var hint: String?
    var isLoading: Bool
    var focus: FocusState<Bool>.Binding
    var onSubmit: () -> Void

    private var isEmpty: Bool { text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: "magnifyingglass")
                .font(.system(size: 16, weight: .medium))
                .foregroundStyle(WarmEditorialTheme.ink)
            TextField("Tra cứu", text: $text, prompt: Text("Gõ tiếng Việt, một tình huống, hoặc cụm tiếng Anh"))
                .textFieldStyle(.plain)
                .labelsHidden()
                .font(WarmEditorialTheme.bodyFont(size: 16.5))
                .focused(focus)
                .onSubmit(onSubmit)
            if let hint {
                Text(hint)
                    .font(WarmEditorialTheme.bodyFont(size: 12.5))
                    .foregroundStyle(WarmEditorialTheme.muted)
                    .fixedSize()
            }
            Button(action: onSubmit) {
                Group {
                    if isLoading {
                        ProgressView().controlSize(.small)
                    } else {
                        Image(systemName: "arrow.up").font(.system(size: 15, weight: .bold))
                    }
                }
                .foregroundStyle(WarmEditorialTheme.background)
                .frame(width: 38, height: 38)
                .background(isLoading ? WarmEditorialTheme.sunk : WarmEditorialTheme.ink, in: Circle())
                .contentShape(Circle())
            }
            .buttonStyle(PressableStyle())
            .disabled(isEmpty || isLoading)
            .opacity(isEmpty ? 0.4 : 1)
            .accessibilityLabel("Tra cứu")
        }
        .padding(.leading, 20)
        .padding(.trailing, 8)
        .frame(height: 54)
        .cardSurface(cornerRadius: 27)
        .overlay {
            Capsule()
                .strokeBorder(WarmEditorialTheme.ink.opacity(focus.wrappedValue ? 0.4 : 0), lineWidth: 2)
        }
    }
}
