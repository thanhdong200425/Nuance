import NuanceCore
import SwiftUI

/// Says in words what a level means: its name and who to use the expression with.
struct LevelNote: View {
    let level: RegisterLevel?
    /// The AI's own label. Shown when the backend gave no level.
    let fallback: String

    var body: some View {
        if level != nil || !fallback.isEmpty {
            HStack(alignment: .firstTextBaseline, spacing: 11) {
                Text(level?.label ?? fallback)
                    .fontWeight(.bold)
                    .foregroundStyle(level == nil ? WarmEditorialTheme.muted : WarmEditorialTheme.levelColor(level))
                    .fixedSize(horizontal: level != nil, vertical: false)
                if let level {
                    Text(level.usageNote)
                        .foregroundStyle(WarmEditorialTheme.ink)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 0)
            }
            .font(WarmEditorialTheme.bodyFont(size: 13.5))
            .padding(.horizontal, 15)
            .padding(.vertical, 9)
            .background(
                WarmEditorialTheme.levelColor(level).opacity(level == nil ? 0.06 : 0.13),
                in: RoundedRectangle(cornerRadius: WarmEditorialTheme.controlCornerRadius, style: .continuous)
            )
            .accessibilityElement(children: .combine)
        }
    }
}

struct LevelDot: View {
    let level: RegisterLevel?

    var body: some View {
        Circle()
            .fill(level == nil ? WarmEditorialTheme.muted : WarmEditorialTheme.levelColor(level))
            .frame(width: 9, height: 9)
            .accessibilityHidden(true)
    }
}

/// The register scale: five steps from very casual to formal, with each candidate above its step.
struct RegisterScale: View {
    let candidates: [LookupCandidate]
    let selected: LookupCandidate
    var onSelect: (LookupCandidate) -> Void

    @State private var explainedLevel: RegisterLevel?

    var body: some View {
        HStack(alignment: .bottom, spacing: 6) {
            ForEach(RegisterLevel.allCases) { level in
                column(level)
            }
        }
        .accessibilityElement(children: .contain)
        .accessibilityLabel("Thang sắc thái, từ rất thân mật đến trang trọng")
    }

    private func column(_ level: RegisterLevel) -> some View {
        let terms = candidates.filter { $0.level == level }
        let isCurrent = selected.level == level
        let color = WarmEditorialTheme.levelColor(level)

        return VStack(spacing: 0) {
            VStack(spacing: 3) {
                ForEach(terms) { candidate in
                    CandidateChip(candidate: candidate, isSelected: candidate == selected) { onSelect(candidate) }
                }
            }
            .padding(.bottom, 9)

            Capsule()
                .fill(color)
                .opacity(isCurrent ? 1 : terms.isEmpty ? 0.2 : 0.55)
                .frame(height: isCurrent ? 13 : 9)
                .frame(height: 13, alignment: .bottom)

            Button { explainedLevel = level } label: {
                Text(level.label)
                    .font(WarmEditorialTheme.bodyFont(size: 12.5, weight: isCurrent ? .semibold : .regular))
                    .foregroundStyle(isCurrent ? color : WarmEditorialTheme.muted)
                    .padding(.top, 7)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .help(level.usageNote)
            .accessibilityHint(level.usageNote)
            .popover(
                isPresented: Binding(
                    get: { explainedLevel == level },
                    set: { if !$0 { explainedLevel = nil } }
                ),
                arrowEdge: .bottom
            ) {
                Text(level.usageNote)
                    .font(WarmEditorialTheme.bodyFont(size: 13))
                    .fixedSize(horizontal: false, vertical: true)
                    .frame(width: 220, alignment: .leading)
                    .padding(14)
            }
        }
        .frame(maxWidth: .infinity)
    }
}

struct CandidateChip: View {
    let candidate: LookupCandidate
    let isSelected: Bool
    var action: () -> Void

    @State private var isHovered = false

    var body: some View {
        Button(action: action) {
            Text(candidate.term)
                .font(WarmEditorialTheme.englishFont(size: 15.5, weight: .semibold))
                .multilineTextAlignment(.center)
                .foregroundStyle(isSelected ? WarmEditorialTheme.onStrong : WarmEditorialTheme.ink)
                .padding(.horizontal, 13)
                .padding(.vertical, 7)
                .background(
                    isSelected
                        ? WarmEditorialTheme.levelColor(candidate.level)
                        : WarmEditorialTheme.ink.opacity(isHovered ? 0.08 : 0),
                    in: RoundedRectangle(cornerRadius: 18, style: .continuous)
                )
                .contentShape(Rectangle())
        }
        .buttonStyle(PressableStyle())
        .onHover { isHovered = $0 }
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}
