import Testing
@testable import NuanceCore

struct MasteryEngineTests {
    @Test func passivePromotesToPromptedAfterTwoConsecutivePasses() {
        let first = MasteryEngine.transition(
            currentStage: .passive,
            currentStreak: 0,
            rating: .good,
            exerciseType: .listenChoice,
            source: .learn
        )
        #expect(first.newStage == .passive)
        #expect(first.newStreak == 1)
        #expect(!first.promoted)

        let second = MasteryEngine.transition(
            currentStage: first.newStage,
            currentStreak: first.newStreak,
            rating: .easy,
            exerciseType: .guidedCloze,
            source: .learn
        )
        #expect(second.newStage == .prompted)
        #expect(second.newStreak == 0)
        #expect(second.promoted)
    }

    @Test func promptedRequiresApplyScoreAtLeast8ToPromoteToActive() {
        let afterTyping = MasteryEngine.transition(
            currentStage: .prompted,
            currentStreak: 0,
            rating: .good,
            exerciseType: .typingCloze,
            source: .learn
        )
        #expect(afterTyping.newStage == .prompted)
        #expect(afterTyping.newStreak == 1)

        // Second typing exercise alone cannot promote to active.
        let secondTyping = MasteryEngine.transition(
            currentStage: afterTyping.newStage,
            currentStreak: afterTyping.newStreak,
            rating: .easy,
            exerciseType: .typingCloze,
            source: .learn
        )
        #expect(secondTyping.newStage == .prompted)
        #expect(secondTyping.newStreak == 1)
        #expect(!secondTyping.promoted)

        // Apply < 8.0 keeps stage at prompted with streak 1.
        let weakApply = MasteryEngine.transition(
            currentStage: afterTyping.newStage,
            currentStreak: afterTyping.newStreak,
            rating: .good,
            exerciseType: .contextualApply,
            source: .learn,
            applyScore: 7.5
        )
        #expect(weakApply.newStage == .prompted)
        #expect(weakApply.newStreak == 1)

        // Apply >= 8.0 promotes to active.
        let strongApply = MasteryEngine.transition(
            currentStage: afterTyping.newStage,
            currentStreak: afterTyping.newStreak,
            rating: .good,
            exerciseType: .contextualApply,
            source: .learn,
            applyScore: 8.0
        )
        #expect(strongApply.newStage == .active)
        #expect(strongApply.newStreak == 0)
        #expect(strongApply.promoted)
    }

    @Test func againDemotesOneStageAndResetsStreak() {
        let fromActive = MasteryEngine.transition(
            currentStage: .active,
            currentStreak: 2,
            rating: .again,
            exerciseType: .contextualApply,
            source: .learn
        )
        #expect(fromActive.newStage == .prompted)
        #expect(fromActive.newStreak == 0)
        #expect(fromActive.demoted)

        let fromPrompted = MasteryEngine.transition(
            currentStage: .prompted,
            currentStreak: 1,
            rating: .again,
            exerciseType: .typingCloze,
            source: .flashcard
        )
        #expect(fromPrompted.newStage == .passive)
        #expect(fromPrompted.newStreak == 0)
        #expect(fromPrompted.demoted)

        let fromPassive = MasteryEngine.transition(
            currentStage: .passive,
            currentStreak: 1,
            rating: .again,
            exerciseType: .guidedCloze,
            source: .learn
        )
        #expect(fromPassive.newStage == .passive)
        #expect(fromPassive.newStreak == 0)
        #expect(!fromPassive.demoted)
    }

    @Test func hardAndFlashcardPreserveStageAndStreak() {
        let hard = MasteryEngine.transition(
            currentStage: .passive,
            currentStreak: 1,
            rating: .hard,
            exerciseType: .guidedCloze,
            source: .learn
        )
        #expect(hard.newStage == .passive)
        #expect(hard.newStreak == 1)

        let flashcardEasy = MasteryEngine.transition(
            currentStage: .passive,
            currentStreak: 1,
            rating: .easy,
            exerciseType: nil,
            source: .flashcard
        )
        #expect(flashcardEasy.newStage == .passive)
        #expect(flashcardEasy.newStreak == 1)
    }

    @Test func frameApplyPromotesPromptedToActiveWhenScoreMeetsThreshold() {
        let promoted = MasteryEngine.transition(
            currentStage: .prompted,
            currentStreak: 1,
            rating: .good,
            exerciseType: .blindFrameApply,
            source: .learn,
            applyScore: 8.5
        )
        #expect(promoted.newStage == .active)
        #expect(promoted.newStreak == 0)
        #expect(promoted.promoted)

        let cappedByPeek = MasteryEngine.transition(
            currentStage: .prompted,
            currentStreak: 1,
            rating: .hard,
            exerciseType: .blindFrameApply,
            source: .learn,
            applyScore: 9.0
        )
        #expect(cappedByPeek.newStage == .prompted)
        #expect(cappedByPeek.newStreak == 1)
    }
}
