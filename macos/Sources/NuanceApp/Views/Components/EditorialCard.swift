import SwiftUI

struct EditorialCard<Content: View>: View {
    @ViewBuilder var content: Content

    var body: some View {
        content
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(16)
            .background(WarmEditorialTheme.surface)
            .overlay(
                RoundedRectangle(cornerRadius: WarmEditorialTheme.cardCornerRadius)
                    .stroke(WarmEditorialTheme.border, lineWidth: 1)
            )
            .clipShape(RoundedRectangle(cornerRadius: WarmEditorialTheme.cardCornerRadius))
    }
}
