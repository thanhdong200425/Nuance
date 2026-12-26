import Foundation
import Testing
@testable import NuanceCore

struct ApplyFeedbackParserTests {
    @Test func parsesStructuredFeedbackAndHighlightsDiffPhrases() throws {
        let json = """
        {
          "score": 6.5,
          "verdict": "Hiểu ý, chưa tự nhiên",
          "diffBefore": "come in handy yesterday",
          "diffAfter": "came in handy yesterday",
          "explanationVi": "Cần chia quá khứ came.",
          "polishedEn": "This tool came in handy yesterday.",
          "recommendedRating": 2
        }
        """.data(using: .utf8)!

        let parsed = try ApplyFeedbackParser.parse(
            data: json,
            userSentence: "This tool come in handy yesterday."
        )
        #expect(parsed.response.score == 6.5)
        #expect(parsed.recommendedRating == .hard)
        #expect(parsed.userHighlights.contains(where: { $0.isHighlighted && $0.text == "come in handy yesterday" }))
        #expect(parsed.polishedHighlights.contains(where: { $0.isHighlighted && $0.text == "came in handy yesterday" }))
    }

    @Test func rejectsOutOfRangeScoreAndRating() {
        let badScore = ApplyEvaluateResponse(
            score: 11,
            verdict: "Too high",
            diffBefore: "x",
            diffAfter: "y",
            explanationVi: "Nope",
            polishedEn: "Nope",
            recommendedRating: 3
        )
        #expect(throws: ApplyFeedbackParserError.invalidScore) {
            try ApplyFeedbackParser.parse(response: badScore, userSentence: "x")
        }

        let badRating = ApplyEvaluateResponse(
            score: 5,
            verdict: "OK",
            diffBefore: "x",
            diffAfter: "y",
            explanationVi: "Nope",
            polishedEn: "Nope",
            recommendedRating: 9
        )
        #expect(throws: ApplyFeedbackParserError.invalidRating) {
            try ApplyFeedbackParser.parse(response: badRating, userSentence: "x")
        }
    }

    @Test func invalidJSONThrowsParserError() {
        #expect(throws: ApplyFeedbackParserError.invalidJSON) {
            try ApplyFeedbackParser.parse(data: Data("not-json".utf8), userSentence: "Hello")
        }
    }

    @Test func unmatchedDiffLeavesOriginalSentenceUnhighlighted() {
        let parts = ApplyFeedbackParser.highlight(phrase: "missing phrase", in: "This tool came in handy.")
        #expect(parts == [TextHighlight(text: "This tool came in handy.", isHighlighted: false)])
    }

    @Test func encodedFeedbackRoundTripsThroughParser() throws {
        let response = ApplyEvaluateResponse(
            score: 8,
            verdict: "Tự nhiên",
            diffBefore: "cách dùng hiện tại",
            diffAfter: "came in handy",
            explanationVi: "Ổn.",
            polishedEn: "This came in handy.",
            recommendedRating: 3
        )
        let json = try ApplyFeedbackParser.encode(response)
        let parsed = try ApplyFeedbackParser.parse(data: Data(json.utf8), userSentence: "This came in handy.")
        #expect(parsed.recommendedRating == .good)
        #expect(parsed.response.polishedEn == "This came in handy.")
    }
}
