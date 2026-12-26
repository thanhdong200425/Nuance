import SwiftUI

struct TagChip: View {
    let text: String
    var emphasized: Bool = false

    var body: some View {
        Text(text.hasPrefix("#") ? text : "#\(text)")
            .font(WarmEditorialTheme.bodyFont(size: 11, weight: .medium))
            .foregroundStyle(emphasized ? WarmEditorialTheme.saved : WarmEditorialTheme.muted)
            .padding(.horizontal, 8)
            .padding(.vertical, 4)
            .background(WarmEditorialTheme.surfaceSecondary)
            .clipShape(Capsule())
    }
}
