import SwiftUI

/// Pill button. `fill` nil gives the quiet style.
struct PillButtonStyle: ButtonStyle {
    var fill: Color?

    @Environment(\.isEnabled) private var isEnabled
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(WarmEditorialTheme.bodyFont(size: 14, weight: .semibold))
            .foregroundStyle(fill == nil ? WarmEditorialTheme.ink : WarmEditorialTheme.onStrong)
            .padding(.horizontal, 19)
            .frame(height: 40)
            .background {
                if let fill {
                    // The dark bottom edge makes the button look like it can be pushed.
                    Capsule().fill(fill.shadow(.inner(color: .black.opacity(0.18), radius: 0, y: -3)))
                } else {
                    Capsule().fill(WarmEditorialTheme.sunk)
                }
            }
            .contentShape(Capsule())
            .opacity(isEnabled ? 1 : 0.45)
            .scaleEffect(configuration.isPressed && !reduceMotion ? 0.96 : 1)
            .animation(WarmEditorialTheme.spring, value: configuration.isPressed)
    }
}

/// Press feedback for custom-drawn buttons (chips, rows, rating buttons).
struct PressableStyle: ButtonStyle {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed && !reduceMotion ? 0.96 : 1)
            .opacity(configuration.isPressed ? 0.85 : 1)
            .animation(WarmEditorialTheme.spring, value: configuration.isPressed)
    }
}

struct KeyHint: View {
    let keys: String

    init(_ keys: String) { self.keys = keys }

    var body: some View {
        Text(keys)
            .font(WarmEditorialTheme.bodyFont(size: 11.5, weight: .medium))
            .padding(.horizontal, 6)
            .frame(minWidth: 21, minHeight: 20)
            .background(.foreground.opacity(0.14), in: RoundedRectangle(cornerRadius: 6))
            .accessibilityHidden(true)
    }
}

/// Solid card for content. Floating layers use `glassSurface` instead.
struct CardSurface: ViewModifier {
    var cornerRadius = WarmEditorialTheme.cardCornerRadius

    func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        content
            .background(WarmEditorialTheme.surface, in: shape)
            .overlay(shape.strokeBorder(WarmEditorialTheme.border))
            .shadow(color: .black.opacity(0.07), radius: 14, y: 6)
    }
}

extension View {
    func cardSurface(cornerRadius: CGFloat = WarmEditorialTheme.cardCornerRadius) -> some View {
        modifier(CardSurface(cornerRadius: cornerRadius))
    }
}

/// Places items left to right and wraps them. Items in a row are centered vertically.
struct FlowLayout: Layout {
    var spacing: CGFloat = 6
    var lineSpacing: CGFloat = 6

    private struct Row {
        var items: [(index: Int, size: CGSize)] = []
        var width: CGFloat = 0
        var height: CGFloat = 0
    }

    private func rows(maxWidth: CGFloat, subviews: Subviews) -> [Row] {
        var rows: [Row] = []
        var row = Row()
        for index in subviews.indices {
            var size = subviews[index].sizeThatFits(.unspecified)
            if size.width > maxWidth {
                size = subviews[index].sizeThatFits(ProposedViewSize(width: maxWidth, height: nil))
            }
            if !row.items.isEmpty, row.width + spacing + size.width > maxWidth {
                rows.append(row)
                row = Row()
            }
            row.width += (row.items.isEmpty ? 0 : spacing) + size.width
            row.height = max(row.height, size.height)
            row.items.append((index, size))
        }
        if !row.items.isEmpty { rows.append(row) }
        return rows
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let rows = rows(maxWidth: proposal.width ?? .infinity, subviews: subviews)
        return CGSize(
            width: rows.map(\.width).max() ?? 0,
            height: rows.map(\.height).reduce(0, +) + lineSpacing * CGFloat(max(0, rows.count - 1))
        )
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var y = bounds.minY
        for row in rows(maxWidth: bounds.width, subviews: subviews) {
            var x = bounds.minX
            for item in row.items {
                subviews[item.index].place(
                    at: CGPoint(x: x, y: y + (row.height - item.size.height) / 2),
                    proposal: ProposedViewSize(item.size)
                )
                x += item.size.width + spacing
            }
            y += row.height + lineSpacing
        }
    }
}
