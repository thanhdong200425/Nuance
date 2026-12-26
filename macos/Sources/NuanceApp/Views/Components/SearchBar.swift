import SwiftUI

struct SearchBar: View {
    @Binding var text: String
    var placeholder: String
    var hotkeyHint: String?
    var isLoading: Bool
    var focusBinding: FocusState<Bool>.Binding? = nil
    var onSubmit: () -> Void

    var body: some View {
        HStack(spacing: 10) {
            Image(systemName: "magnifyingglass")
                .foregroundStyle(WarmEditorialTheme.accent)
            if let focusBinding {
                TextField(placeholder, text: $text)
                    .textFieldStyle(.plain)
                    .font(WarmEditorialTheme.bodyFont(size: 15))
                    .focused(focusBinding)
                    .onSubmit(onSubmit)
            } else {
                TextField(placeholder, text: $text)
                    .textFieldStyle(.plain)
                    .font(WarmEditorialTheme.bodyFont(size: 15))
                    .onSubmit(onSubmit)
            }
            if isLoading {
                ProgressView()
                    .controlSize(.small)
            }
            if let hotkeyHint {
                Text(hotkeyHint)
                    .font(WarmEditorialTheme.monoFont(size: 11))
                    .foregroundStyle(WarmEditorialTheme.muted)
                    .padding(.horizontal, 6)
                    .padding(.vertical, 3)
                    .background(WarmEditorialTheme.surfaceSecondary)
                    .clipShape(RoundedRectangle(cornerRadius: 6))
            }
            Button("Tra cứu", action: onSubmit)
                .buttonStyle(.borderedProminent)
                .tint(WarmEditorialTheme.accent)
                .disabled(text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || isLoading)
        }
        .padding(14)
        .background(WarmEditorialTheme.surface)
        .overlay(
            RoundedRectangle(cornerRadius: WarmEditorialTheme.cardCornerRadius)
                .stroke(WarmEditorialTheme.border, lineWidth: 1)
        )
        .clipShape(RoundedRectangle(cornerRadius: WarmEditorialTheme.cardCornerRadius))
    }
}
