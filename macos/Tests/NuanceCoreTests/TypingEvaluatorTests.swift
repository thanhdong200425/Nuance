import Testing
@testable import NuanceCore

struct TypingEvaluatorTests {
    @Test func checkAcceptsExactAndNormalizedAnswers() {
        #expect(
            TypingEvaluator.check(
                userInput: "  Pushed   Back! ",
                expectedAnswer: "pushed back",
                acceptedAnswers: ["pushed back"],
                baseTerm: "push back"
            ) == .exactMatch
        )
        #expect(
            TypingEvaluator.check(
                userInput: "can\u{2019}t make it",
                expectedAnswer: "can't make it",
                acceptedAnswers: [],
                baseTerm: "can't make it"
            ) == .exactMatch
        )
        #expect(
            TypingEvaluator.check(
                userInput: "\u{00A0}\u{201C}Pushed   back!\u{201D}\u{00A0}",
                expectedAnswer: "pushed back",
                acceptedAnswers: [],
                baseTerm: "push back"
            ) == .exactMatch
        )
    }

    @Test func checkDetectsMissingInflection() {
        #expect(
            TypingEvaluator.check(
                userInput: "push back",
                expectedAnswer: "pushed back",
                acceptedAnswers: ["pushed back"],
                baseTerm: "push back"
            ) == .needsInflection
        )
        #expect(
            TypingEvaluator.check(
                userInput: "put off",
                expectedAnswer: "pushed back",
                acceptedAnswers: ["pushed back"],
                baseTerm: "push back"
            ) == .incorrect
        )
    }

    @Test func buildGuidedMaskShowsWordStartsAndExtraLetters() {
        #expect(TypingEvaluator.buildGuidedMask(expectedAnswer: "pushed back", extraRevealedLetters: 0) == "p_____ b___")
        #expect(TypingEvaluator.buildGuidedMask(expectedAnswer: "pushed back", extraRevealedLetters: 1) == "pu____ b___")
        #expect(TypingEvaluator.buildGuidedMask(expectedAnswer: "hassle-free", extraRevealedLetters: 0) == "h_____-f___")
    }

    @Test func autoGradePrioritizesApplyScoreAndMapsHintsStrictly() {
        #expect(TypingEvaluator.autoGrade(exerciseType: .typingCloze, isCorrect: true) == .good)
        #expect(TypingEvaluator.autoGrade(exerciseType: .listenType, isCorrect: true) == .good)
        #expect(TypingEvaluator.autoGrade(exerciseType: .typingCloze, isCorrect: true, neededGrammarRetry: true) == .hard)
        #expect(TypingEvaluator.autoGrade(exerciseType: .typingCloze, isCorrect: true, hintsUsed: 1) == .hard)
        #expect(TypingEvaluator.autoGrade(exerciseType: .typingCloze, isCorrect: true, hintsUsed: 2) == .hard)
        #expect(TypingEvaluator.autoGrade(exerciseType: .listenChoice, isCorrect: false) == .again)

        #expect(TypingEvaluator.autoGrade(exerciseType: .contextualApply, applyScore: 9.6, aiRecommendedRating: .hard) == .easy)
        #expect(TypingEvaluator.autoGrade(exerciseType: .contextualApply, applyScore: 9.2, aiRecommendedRating: .hard) == .good)
        #expect(TypingEvaluator.autoGrade(exerciseType: .contextualApply, applyScore: 8.4, aiRecommendedRating: .hard) == .good)
        #expect(TypingEvaluator.autoGrade(exerciseType: .contextualApply, applyScore: 4.5, aiRecommendedRating: .good) == .again)
        #expect(TypingEvaluator.autoGrade(exerciseType: .contextualApply, applyScore: nil, aiRecommendedRating: .hard) == .hard)
        #expect(TypingEvaluator.autoGrade(exerciseType: .frameCloze, isCorrect: true, hintsUsed: 0) == .good)
        #expect(TypingEvaluator.autoGrade(exerciseType: .blindFrameApply, applyScore: 9.5, usedFramePeek: true) == .hard)
        #expect(TypingEvaluator.autoGrade(exerciseType: .blindFrameApply, applyScore: 4.0, usedFramePeek: true) == .again)
    }

    @Test func retryAndMuteMappersReturnExpectedTypes() {
        #expect(TypingEvaluator.toRetryExerciseType(.contextualApply) == .typingCloze)
        #expect(TypingEvaluator.toRetryExerciseType(.typingCloze) == .guidedCloze)
        #expect(TypingEvaluator.toRetryExerciseType(.blindFrameApply) == .guidedFrameApply)
        #expect(TypingEvaluator.toRetryExerciseType(.guidedFrameApply) == .frameCloze)
        #expect(TypingEvaluator.toRetryExerciseType(.frameCloze) == .frameCloze)
        #expect(TypingEvaluator.toMutedExerciseType(.listenChoice) == .guidedCloze)
        #expect(TypingEvaluator.toMutedExerciseType(.listenType) == .typingCloze)
        #expect(TypingEvaluator.toMutedExerciseType(.frameCloze) == .frameCloze)
    }
}
