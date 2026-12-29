package com.nuance.app

import com.nuance.app.data.fsrs.FsrsScheduler
import com.nuance.app.data.learn.TypingCheckResult
import com.nuance.app.data.learn.TypingEvaluator
import com.nuance.app.data.model.LearnExerciseType
import org.junit.Assert.assertEquals
import org.junit.Test

class TypingEvaluatorTest {

    @Test
    fun checkAcceptsExactAndNormalizedAnswers() {
        assertEquals(
            TypingCheckResult.ExactMatch,
            TypingEvaluator.check(
                userInput = "  Pushed   Back! ",
                expectedAnswer = "pushed back",
                acceptedAnswers = listOf("pushed back"),
                baseTerm = "push back",
            ),
        )
        assertEquals(
            TypingCheckResult.ExactMatch,
            TypingEvaluator.check(
                userInput = "can’t make it",
                expectedAnswer = "can't make it",
                acceptedAnswers = emptyList(),
                baseTerm = "can't make it",
            ),
        )
    }

    @Test
    fun checkDetectsMissingInflectionAndTriggersStrictGrammarRetry() {
        assertEquals(
            TypingCheckResult.NeedsInflection,
            TypingEvaluator.check(
                userInput = "push back",
                expectedAnswer = "pushed back",
                acceptedAnswers = listOf("pushed back"),
                baseTerm = "push back",
            ),
        )
        assertEquals(
            TypingCheckResult.Incorrect,
            TypingEvaluator.check(
                userInput = "put off",
                expectedAnswer = "pushed back",
                acceptedAnswers = listOf("pushed back"),
                baseTerm = "push back",
            ),
        )
    }

    @Test
    fun buildGuidedMaskShowsWordStartsAndExtraLetters() {
        assertEquals("p_____ b___", TypingEvaluator.buildGuidedMask("pushed back", 0))
        assertEquals("pu____ b___", TypingEvaluator.buildGuidedMask("pushed back", 1))
        assertEquals("h_____-f___", TypingEvaluator.buildGuidedMask("hassle-free", 0))
    }

    @Test
    fun autoGradeUsesStrictThresholdsForHintsAndApplyScores() {
        assertEquals(
            FsrsScheduler.RATING_GOOD,
            TypingEvaluator.autoGrade(LearnExerciseType.TYPING_CLOZE, isCorrect = true),
        )
        assertEquals(
            FsrsScheduler.RATING_GOOD,
            TypingEvaluator.autoGrade(LearnExerciseType.LISTEN_TYPE, isCorrect = true),
        )
        assertEquals(
            FsrsScheduler.RATING_GOOD,
            TypingEvaluator.autoGrade(LearnExerciseType.FRAME_CLOZE, isCorrect = true, hintsUsed = 0),
        )
        assertEquals(
            FsrsScheduler.RATING_HARD,
            TypingEvaluator.autoGrade(LearnExerciseType.TYPING_CLOZE, isCorrect = true, neededGrammarRetry = true),
        )
        assertEquals(
            FsrsScheduler.RATING_HARD,
            TypingEvaluator.autoGrade(LearnExerciseType.TYPING_CLOZE, isCorrect = true, hintsUsed = 1),
        )
        assertEquals(
            FsrsScheduler.RATING_HARD,
            TypingEvaluator.autoGrade(LearnExerciseType.TYPING_CLOZE, isCorrect = true, hintsUsed = 2),
        )
        assertEquals(
            FsrsScheduler.RATING_AGAIN,
            TypingEvaluator.autoGrade(LearnExerciseType.LISTEN_CHOICE, isCorrect = false),
        )
        assertEquals(
            FsrsScheduler.RATING_GOOD,
            TypingEvaluator.autoGrade(LearnExerciseType.CONTEXTUAL_APPLY, isCorrect = true, applyScore = 8.4),
        )
        assertEquals(
            FsrsScheduler.RATING_GOOD,
            TypingEvaluator.autoGrade(LearnExerciseType.CONTEXTUAL_APPLY, isCorrect = true, applyScore = 9.2),
        )
        assertEquals(
            FsrsScheduler.RATING_EASY,
            TypingEvaluator.autoGrade(LearnExerciseType.CONTEXTUAL_APPLY, isCorrect = true, applyScore = 9.6),
        )
        assertEquals(
            FsrsScheduler.RATING_GOOD,
            TypingEvaluator.autoGrade(
                LearnExerciseType.CONTEXTUAL_APPLY,
                isCorrect = true,
                applyScore = 8.4,
                aiRecommendedRating = FsrsScheduler.RATING_HARD,
            ),
        )
        assertEquals(
            FsrsScheduler.RATING_AGAIN,
            TypingEvaluator.autoGrade(
                LearnExerciseType.CONTEXTUAL_APPLY,
                isCorrect = false,
                applyScore = 4.5,
                aiRecommendedRating = FsrsScheduler.RATING_GOOD,
            ),
        )
        assertEquals(
            FsrsScheduler.RATING_HARD,
            TypingEvaluator.autoGrade(
                LearnExerciseType.CONTEXTUAL_APPLY,
                isCorrect = true,
                applyScore = null,
                aiRecommendedRating = FsrsScheduler.RATING_HARD,
            ),
        )
        assertEquals(
            FsrsScheduler.RATING_HARD,
            TypingEvaluator.autoGrade(
                LearnExerciseType.BLIND_FRAME_APPLY,
                isCorrect = true,
                applyScore = 9.5,
                usedFramePeek = true,
            ),
        )
        assertEquals(
            FsrsScheduler.RATING_AGAIN,
            TypingEvaluator.autoGrade(
                LearnExerciseType.BLIND_FRAME_APPLY,
                isCorrect = false,
                applyScore = 4.0,
                usedFramePeek = true,
            ),
        )
    }

    @Test
    fun retryAndMuteMappersReturnExpectedExerciseTypes() {
        assertEquals(LearnExerciseType.TYPING_CLOZE, TypingEvaluator.toRetryExerciseType(LearnExerciseType.CONTEXTUAL_APPLY))
        assertEquals(LearnExerciseType.GUIDED_CLOZE, TypingEvaluator.toRetryExerciseType(LearnExerciseType.TYPING_CLOZE))
        assertEquals(LearnExerciseType.GUIDED_FRAME_APPLY, TypingEvaluator.toRetryExerciseType(LearnExerciseType.BLIND_FRAME_APPLY))
        assertEquals(LearnExerciseType.FRAME_CLOZE, TypingEvaluator.toRetryExerciseType(LearnExerciseType.GUIDED_FRAME_APPLY))
        assertEquals(LearnExerciseType.FRAME_CLOZE, TypingEvaluator.toRetryExerciseType(LearnExerciseType.FRAME_CLOZE))
        assertEquals(LearnExerciseType.GUIDED_CLOZE, TypingEvaluator.toMutedExerciseType(LearnExerciseType.LISTEN_CHOICE))
        assertEquals(LearnExerciseType.TYPING_CLOZE, TypingEvaluator.toMutedExerciseType(LearnExerciseType.LISTEN_TYPE))
        assertEquals(LearnExerciseType.FRAME_CLOZE, TypingEvaluator.toMutedExerciseType(LearnExerciseType.FRAME_CLOZE))
    }
}
