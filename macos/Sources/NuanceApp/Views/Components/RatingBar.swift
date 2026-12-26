import NuanceCore
import SwiftUI

struct RatingBar: View {
    var intervals: [FsrsRating: String] = [:]
    var onRate: (FsrsRating) -> Void

    var body: some View {
        HStack(spacing: 8) {
            ForEach(FsrsRating.allCases) { rating in
                Button {
                    onRate(rating)
                } label: {
                    VStack(spacing: 2) {
                        Text(rating.title)
                            .font(WarmEditorialTheme.bodyFont(size: 13, weight: .semibold))
                        if let interval = intervals[rating] {
                            Text(interval)
                                .font(WarmEditorialTheme.monoFont(size: 10))
                                .foregroundStyle(WarmEditorialTheme.muted)
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 8)
                    .background(background(for: rating))
                    .clipShape(RoundedRectangle(cornerRadius: WarmEditorialTheme.controlCornerRadius))
                }
                .buttonStyle(.plain)
            }
        }
    }

    private func background(for rating: FsrsRating) -> Color {
        switch rating {
        case .again: return WarmEditorialTheme.surfaceSecondary
        case .hard: return WarmEditorialTheme.backgroundSubtle
        case .good: return WarmEditorialTheme.saved.opacity(0.16)
        case .easy: return WarmEditorialTheme.accent.opacity(0.14)
        }
    }
}
