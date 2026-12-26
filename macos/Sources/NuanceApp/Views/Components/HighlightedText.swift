import NuanceCore
import SwiftUI

struct HighlightedText: View {
    let parts: [TextHighlight]
    var font: Font = WarmEditorialTheme.bodyFont(size: 14)
    var highlightColor: Color = WarmEditorialTheme.accent

    var body: some View {
        parts.reduce(Text("")) { partial, part in
            partial + Text(part.text)
                .foregroundStyle(part.isHighlighted ? highlightColor : WarmEditorialTheme.ink)
                .fontWeight(part.isHighlighted ? .semibold : .regular)
        }
        .font(font)
    }

    static func phrases(_ phrases: [String], in sentence: String) -> [TextHighlight] {
        var remaining = sentence
        var parts: [TextHighlight] = []
        let sorted = phrases
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
            .sorted { $0.count > $1.count }

        while !remaining.isEmpty {
            var earliest: Range<String.Index>?
            for phrase in sorted {
                if let range = remaining.range(of: phrase, options: [.caseInsensitive, .diacriticInsensitive]) {
                    if earliest == nil || range.lowerBound < earliest!.lowerBound {
                        earliest = range
                    }
                }
            }
            guard let match = earliest else {
                parts.append(TextHighlight(text: remaining, isHighlighted: false))
                break
            }
            if match.lowerBound > remaining.startIndex {
                parts.append(TextHighlight(text: String(remaining[..<match.lowerBound]), isHighlighted: false))
            }
            parts.append(TextHighlight(text: String(remaining[match]), isHighlighted: true))
            remaining = String(remaining[match.upperBound...])
        }
        return parts.isEmpty ? [TextHighlight(text: sentence, isHighlighted: false)] : parts
    }
}
