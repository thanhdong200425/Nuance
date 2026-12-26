import Foundation
import Testing
@testable import NuanceCore

struct LookupPresentationTests {
    private func candidate(_ term: String, level: Int?) -> LookupCandidate {
        LookupCandidate(
            term: term, ipa: "", partOfSpeech: "", register: "", registerLevel: level, nuanceVi: "",
            exampleEn: "", exampleVi: "", clozePrompt: "", cueVi: "", suggestedTags: []
        )
    }

    @Test func levelRejectsMissingAndOutOfRangeValues() {
        #expect(RegisterLevel(level: 1) == .veryCasual)
        #expect(RegisterLevel(level: 5) == .formal)
        #expect(RegisterLevel(level: nil) == nil)
        #expect(RegisterLevel(level: 0) == nil)
        #expect(RegisterLevel(level: 6) == nil)
    }

    @Test func toneMapsToLevel() {
        #expect(RegisterLevel(tone: "casual") == .casual)
        #expect(RegisterLevel(tone: "Work") == .work)
        #expect(RegisterLevel(tone: "concise") == .neutral)
        #expect(RegisterLevel(tone: "other") == nil)
    }

    @Test func sortingIsCasualToFormalAndKeepsOrderForEqualLevels() {
        let list = [candidate("d", level: nil), candidate("c", level: 4), candidate("a", level: 2), candidate("b", level: 2)]
        #expect(list.sortedByLevel.map(\.term) == ["a", "b", "c", "d"])
    }

    @Test func phraseMatchPrefersTheExactTerm() {
        let list = [candidate("push", level: 2), candidate("push the meeting", level: 2)]
        #expect(list.matching(phrase: "Push the meeting")?.term == "push the meeting")
        #expect(list.matching(phrase: "push it back")?.term == "push")
        #expect(list.matching(phrase: "tied up") == nil)
        #expect(list.matching(phrase: " ") == nil)
    }

    @Test func tokensKeepPunctuationWithThePhrase() {
        let tokens = SentenceTokens.tokens(of: "I need “a bit more time”, please.", phrases: ["a bit more time"])
        #expect(tokens.map(\.text) == ["I", "need", "a bit more time", "please."])
        #expect(tokens[2].prefix == "“")
        #expect(tokens[2].suffix == "”,")
        #expect(tokens.map(\.id) == [0, 1, 2, 3])
    }

    @Test func partsRebuildTheSentence() {
        let sentence = "Sorry for the late reply, I was tied up in meetings."
        let parts = SentenceTokens.parts(of: sentence, phrases: ["tied up", "sorry for the late reply", ""])
        #expect(parts.map(\.text).joined() == sentence)
        #expect(parts.filter(\.isHighlighted).map(\.text) == ["Sorry for the late reply", "tied up"])
    }

    @Test func clozeAnswerUsesTheInflectedFormFromTheExample() {
        #expect(ClozeText.answer(
            prompt: "I finally ______ and went to the dentist.",
            example: "I finally bit the bullet and went to the dentist.",
            term: "bite the bullet"
        ) == "bit the bullet")
        #expect(ClozeText.answer(prompt: "Totally ______ text.", example: "Another sentence.", term: "handy") == "handy")
        #expect(ClozeText.answer(prompt: "No blank here", example: "No blank here", term: "handy") == "handy")
    }

    @Test func clozeTokensHandleABlankAtEitherEnd() {
        let start = ClozeText.tokens(prompt: "______, I was in meetings.", answer: "Sorry")
        #expect(start.first?.isPhrase == true)
        #expect(start.first?.suffix == ",")
        let end = ClozeText.tokens(prompt: "This is ____", answer: "handy")
        #expect(end.last?.text == "handy")
    }

    @Test func candidateDecodesWithAndWithoutLevel() throws {
        let base = #""term":"handy","ipa":"","partOfSpeech":"","register":"","nuanceVi":"","exampleEn":"","exampleVi":"","clozePrompt":"","cueVi":"","suggestedTags":[]"#
        let decoder = NuanceJSONCoding.makeDecoder()
        let old = try decoder.decode(LookupCandidate.self, from: Data("{\(base)}".utf8))
        #expect(old.level == nil)
        let new = try decoder.decode(LookupCandidate.self, from: Data(#"{\#(base),"registerLevel":2}"#.utf8))
        #expect(new.level == .casual)
    }

    @Test func intervalTextIsVietnamese() {
        let now = Date(timeIntervalSince1970: 1_700_000_000)
        func text(_ seconds: Double) -> String { FSRSScheduler.formatInterval(from: now, to: now.addingTimeInterval(seconds)) }
        #expect(text(10) == "1 phút")
        #expect(text(600) == "10 phút")
        #expect(text(5 * 3600) == "5 giờ")
        #expect(text(11 * 86_400) == "11 ngày")
    }
}
