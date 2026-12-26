import Foundation

public struct TextHighlight: Equatable, Sendable {
    public var text: String
    public var isHighlighted: Bool

    public init(text: String, isHighlighted: Bool) {
        self.text = text
        self.isHighlighted = isHighlighted
    }
}

public struct ParsedApplyFeedback: Equatable, Sendable {
    public var response: ApplyEvaluateResponse
    public var recommendedRating: FsrsRating
    public var userHighlights: [TextHighlight]
    public var polishedHighlights: [TextHighlight]

    public init(
        response: ApplyEvaluateResponse,
        recommendedRating: FsrsRating,
        userHighlights: [TextHighlight],
        polishedHighlights: [TextHighlight]
    ) {
        self.response = response
        self.recommendedRating = recommendedRating
        self.userHighlights = userHighlights
        self.polishedHighlights = polishedHighlights
    }
}

public enum ApplyFeedbackParserError: Error, Equatable, LocalizedError {
    case invalidJSON
    case invalidScore
    case invalidRating
    case emptyField(String)

    public var errorDescription: String? {
        switch self {
        case .invalidJSON:
            return "Apply feedback JSON could not be decoded."
        case .invalidScore:
            return "Apply score must be between 0 and 10."
        case .invalidRating:
            return "Recommended rating must be 1...4."
        case .emptyField(let name):
            return "Apply feedback is missing \(name)."
        }
    }
}

public enum ApplyFeedbackParser {
    public static func parse(data: Data, userSentence: String) throws -> ParsedApplyFeedback {
        let decoder = NuanceJSONCoding.makeDecoder()
        let response: ApplyEvaluateResponse
        do {
            response = try decoder.decode(ApplyEvaluateResponse.self, from: data)
        } catch {
            throw ApplyFeedbackParserError.invalidJSON
        }
        return try parse(response: response, userSentence: userSentence)
    }

    public static func parse(response: ApplyEvaluateResponse, userSentence: String) throws -> ParsedApplyFeedback {
        guard (0...10).contains(response.score) else {
            throw ApplyFeedbackParserError.invalidScore
        }
        guard let rating = FsrsRating(rawValue: response.recommendedRating) else {
            throw ApplyFeedbackParserError.invalidRating
        }
        if response.verdict.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            throw ApplyFeedbackParserError.emptyField("verdict")
        }
        if response.explanationVi.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            throw ApplyFeedbackParserError.emptyField("explanationVi")
        }
        if response.polishedEn.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            throw ApplyFeedbackParserError.emptyField("polishedEn")
        }

        return ParsedApplyFeedback(
            response: response,
            recommendedRating: rating,
            userHighlights: highlight(phrase: response.diffBefore, in: userSentence),
            polishedHighlights: highlight(phrase: response.diffAfter, in: response.polishedEn)
        )
    }

    public static func highlight(phrase: String, in text: String) -> [TextHighlight] {
        let needle = phrase.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !needle.isEmpty, !text.isEmpty else {
            return [TextHighlight(text: text, isHighlighted: false)]
        }

        let source = text as NSString
        let range = source.range(of: needle, options: [.caseInsensitive, .diacriticInsensitive])
        guard range.location != NSNotFound else {
            return [TextHighlight(text: text, isHighlighted: false)]
        }

        var parts: [TextHighlight] = []
        if range.location > 0 {
            parts.append(TextHighlight(text: source.substring(to: range.location), isHighlighted: false))
        }
        parts.append(TextHighlight(text: source.substring(with: range), isHighlighted: true))
        let end = range.location + range.length
        if end < source.length {
            parts.append(TextHighlight(text: source.substring(from: end), isHighlighted: false))
        }
        return parts
    }

    public static func encode(_ response: ApplyEvaluateResponse) throws -> String {
        let data = try NuanceJSONCoding.makeEncoder().encode(response)
        return String(decoding: data, as: UTF8.self)
    }
}
