import Foundation

/// One item of a sentence that is laid out word by word.
/// `prefix` and `suffix` hold punctuation that touches a phrase, so it never wraps to another line.
public struct SentenceToken: Equatable, Sendable, Identifiable {
    public var id: Int
    public var prefix: String
    public var text: String
    public var suffix: String
    public var isPhrase: Bool

    public init(id: Int, prefix: String = "", text: String, suffix: String = "", isPhrase: Bool) {
        self.id = id
        self.prefix = prefix
        self.text = text
        self.suffix = suffix
        self.isPhrase = isPhrase
    }
}

public enum SentenceTokens {
    /// Splits text into highlighted and plain parts. Longer phrases win when two phrases overlap.
    public static func parts(of sentence: String, phrases: [String]) -> [TextHighlight] {
        let sorted = phrases
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
            .sorted { $0.count > $1.count }
        var remaining = Substring(sentence)
        var parts: [TextHighlight] = []

        while !remaining.isEmpty {
            var earliest: Range<Substring.Index>?
            for phrase in sorted {
                if let range = remaining.range(of: phrase, options: [.caseInsensitive, .diacriticInsensitive]),
                   earliest == nil || range.lowerBound < earliest!.lowerBound {
                    earliest = range
                }
            }
            guard let match = earliest else { break }
            if match.lowerBound > remaining.startIndex {
                parts.append(TextHighlight(text: String(remaining[..<match.lowerBound]), isHighlighted: false))
            }
            parts.append(TextHighlight(text: String(remaining[match]), isHighlighted: true))
            remaining = remaining[match.upperBound...]
        }
        if !remaining.isEmpty {
            parts.append(TextHighlight(text: String(remaining), isHighlighted: false))
        }
        return parts
    }

    public static func tokens(of sentence: String, phrases: [String]) -> [SentenceToken] {
        tokens(from: parts(of: sentence, phrases: phrases))
    }

    public static func tokens(from parts: [TextHighlight]) -> [SentenceToken] {
        var tokens: [SentenceToken] = []
        var pendingPrefix = ""

        for (index, part) in parts.enumerated() {
            if part.isHighlighted {
                tokens.append(
                    SentenceToken(id: tokens.count, prefix: pendingPrefix, text: part.text, isPhrase: true)
                )
                pendingPrefix = ""
                continue
            }

            var words = part.text.split(whereSeparator: \.isWhitespace).map(String.init)
            if let last = tokens.last, last.isPhrase, part.text.first?.isWhitespace == false, !words.isEmpty {
                tokens[tokens.count - 1].suffix = words.removeFirst()
            }
            let touchesNextPhrase = index + 1 < parts.count && part.text.last?.isWhitespace == false
            if touchesNextPhrase, !words.isEmpty {
                pendingPrefix = words.removeLast()
            }
            for word in words {
                tokens.append(SentenceToken(id: tokens.count, text: word, isPhrase: false))
            }
        }
        return tokens
    }
}

public enum ClozeText {
    /// Splits "This app is ______ when you travel." around its blank. Nil when there is no blank.
    public static func split(_ prompt: String) -> (before: String, after: String)? {
        guard let blank = prompt.range(of: "_{2,}", options: .regularExpression) else { return nil }
        return (String(prompt[..<blank.lowerBound]), String(prompt[blank.upperBound...]))
    }

    /// The exact words behind the blank. The example may inflect the term ("bit the bullet"),
    /// so read them from the example and use the term only when the two texts do not line up.
    public static func answer(prompt: String, example: String, term: String) -> String {
        guard let (before, after) = split(prompt),
              example.count > before.count + after.count,
              example.lowercased().hasPrefix(before.lowercased()),
              example.lowercased().hasSuffix(after.lowercased())
        else { return term }
        return String(example.dropFirst(before.count).dropLast(after.count))
    }

    /// The prompt as tokens, with the answer as the phrase.
    public static func tokens(prompt: String, answer: String) -> [SentenceToken] {
        guard let (before, after) = split(prompt) else {
            return SentenceTokens.tokens(of: prompt, phrases: [])
        }
        return SentenceTokens.tokens(from: [
            TextHighlight(text: before, isHighlighted: false),
            TextHighlight(text: answer, isHighlighted: true),
            TextHighlight(text: after, isHighlighted: false)
        ].filter { !$0.text.isEmpty })
    }
}
