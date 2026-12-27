import NuanceCore
import SwiftUI

struct MasteryStageBadge: View {
    let stage: MasteryStage
    let streak: Int
    var showStreakDots: Bool = true

    private var tint: Color {
        switch stage {
        case .passive:
            return WarmEditorialTheme.muted
        case .prompted:
            return WarmEditorialTheme.levelColor(.work)
        case .active:
            return WarmEditorialTheme.saved
        }
    }

    private var backgroundColor: Color {
        switch stage {
        case .passive:
            return WarmEditorialTheme.sunk
        case .prompted:
            return WarmEditorialTheme.levelColor(.work).opacity(0.14)
        case .active:
            return WarmEditorialTheme.saved.opacity(0.15)
        }
    }

    var body: some View {
        let clampedStreak = min(max(0, streak), MasteryEngine.requiredStreak)
        HStack(spacing: 6) {
            Text(stage.labelVi)
                .font(WarmEditorialTheme.bodyFont(size: 12, weight: .semibold))
                .foregroundStyle(tint)
            if showStreakDots && stage != .active {
                HStack(spacing: 3) {
                    ForEach(0..<MasteryEngine.requiredStreak, id: \.self) { index in
                        Circle()
                            .fill(index < clampedStreak ? tint : tint.opacity(0.24))
                            .frame(width: 5, height: 5)
                    }
                }
            }
        }
        .padding(.horizontal, 9)
        .padding(.vertical, 4)
        .background(backgroundColor, in: RoundedRectangle(cornerRadius: 8, style: .continuous))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(
            stage == .active
                ? "Mức thành thạo: \(stage.labelVi)"
                : "Mức thành thạo: \(stage.labelVi), tiến độ \(clampedStreak) trên \(MasteryEngine.requiredStreak)"
        )
    }
}
