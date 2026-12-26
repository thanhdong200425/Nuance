import NuanceCore
import SwiftUI

/// Floating bar with the four FSRS ratings. Keys 1 to 4 also work.
struct RatingDock: View {
    let intervals: [FsrsRating: String]
    var recommended: FsrsRating?
    var onRate: (FsrsRating) -> Void

    var body: some View {
        HStack(spacing: 4) {
            ForEach(FsrsRating.allCases) { rating in
                RatingButton(
                    rating: rating,
                    interval: intervals[rating],
                    isRecommended: rating == recommended
                ) { onRate(rating) }
            }
        }
        .padding(7)
        .glassSurface(in: Capsule())
    }
}

private struct RatingButton: View {
    let rating: FsrsRating
    let interval: String?
    let isRecommended: Bool
    var action: () -> Void

    @State private var isHovered = false

    var body: some View {
        Button(action: action) {
            HStack(spacing: 10) {
                KeyHint("\(rating.rawValue)")
                VStack(alignment: .leading, spacing: 0) {
                    Text(rating.labelVi)
                        .font(WarmEditorialTheme.bodyFont(size: 14, weight: .semibold))
                    if let interval {
                        Text(interval)
                            .font(WarmEditorialTheme.bodyFont(size: 12))
                            .opacity(0.75)
                    }
                }
            }
            .foregroundStyle(isRecommended ? WarmEditorialTheme.onStrong : WarmEditorialTheme.ink)
            .padding(.horizontal, 16)
            .frame(minWidth: 112, minHeight: 50, alignment: .leading)
            .background(
                isRecommended ? WarmEditorialTheme.saved : WarmEditorialTheme.ink.opacity(isHovered ? 0.09 : 0),
                in: Capsule()
            )
            .contentShape(Capsule())
        }
        .buttonStyle(PressableStyle())
        .keyboardShortcut(KeyEquivalent(Character("\(rating.rawValue)")), modifiers: [])
        .onHover { isHovered = $0 }
        .accessibilityLabel("\(rating.labelVi), \(interval ?? "")\(isRecommended ? ", mức gợi ý" : "")")
    }
}

extension FsrsRating {
    var labelVi: String {
        switch self {
        case .again: return "Quên"
        case .hard: return "Khó"
        case .good: return "Tốt"
        case .easy: return "Dễ"
        }
    }
}
