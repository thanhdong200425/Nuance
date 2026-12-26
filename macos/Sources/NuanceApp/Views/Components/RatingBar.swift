import NuanceCore
import SwiftUI

struct RatingBar: View {
    var intervals: [FsrsRating: String] = [:]
    var recommendedRating: FsrsRating? = nil
    var onRate: (FsrsRating) -> Void

    var body: some View {
        HStack(spacing: 8) {
            ForEach(FsrsRating.allCases) { rating in
                let isRecommended = recommendedRating == rating
                Button {
                    onRate(rating)
                } label: {
                    VStack(spacing: 3) {
                        Text(isRecommended ? "★ \(label(for: rating))" : label(for: rating))
                            .font(WarmEditorialTheme.bodyFont(size: 13, weight: .semibold))
                            .foregroundStyle(textColor(for: rating, isRecommended: isRecommended))
                        if let interval = intervals[rating] {
                            Text(interval)
                                .font(WarmEditorialTheme.bodyFont(size: 11))
                                .foregroundStyle(WarmEditorialTheme.muted)
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 9)
                    .background(background(for: rating, isRecommended: isRecommended))
                    .overlay(
                        RoundedRectangle(cornerRadius: WarmEditorialTheme.controlCornerRadius)
                            .stroke(
                                isRecommended ? WarmEditorialTheme.saved : WarmEditorialTheme.border,
                                lineWidth: isRecommended ? 1.5 : 1
                            )
                    )
                    .clipShape(RoundedRectangle(cornerRadius: WarmEditorialTheme.controlCornerRadius))
                }
                .buttonStyle(.plain)
            }
        }
    }

    private func label(for rating: FsrsRating) -> String {
        switch rating {
        case .again: return "Quên"
        case .hard: return "Khó"
        case .good: return "Tốt"
        case .easy: return "Dễ"
        }
    }

    private func textColor(for rating: FsrsRating, isRecommended: Bool) -> Color {
        if isRecommended { return WarmEditorialTheme.saved }
        switch rating {
        case .again: return WarmEditorialTheme.accent
        case .hard: return WarmEditorialTheme.ink
        case .good: return WarmEditorialTheme.saved
        case .easy: return WarmEditorialTheme.ink
        }
    }

    private func background(for rating: FsrsRating, isRecommended: Bool) -> Color {
        if isRecommended { return WarmEditorialTheme.saved.opacity(0.18) }
        switch rating {
        case .again: return WarmEditorialTheme.surfaceSecondary
        case .hard: return WarmEditorialTheme.backgroundSubtle
        case .good: return WarmEditorialTheme.saved.opacity(0.10)
        case .easy: return WarmEditorialTheme.surface
        }
    }
}
