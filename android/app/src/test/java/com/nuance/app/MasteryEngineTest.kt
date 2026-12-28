package com.nuance.app

import com.nuance.app.data.fsrs.FsrsScheduler
import com.nuance.app.data.learn.MasteryEngine
import com.nuance.app.data.learn.ReviewSource
import com.nuance.app.data.model.LearnExerciseType
import com.nuance.app.data.model.MasteryStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MasteryEngineTest {

    @Test
    fun passiveRequiresTwoConsecutiveGoodOrEasyToPromote() {
        val first = MasteryEngine.transition(
            currentStage = MasteryStage.PASSIVE,
            currentStreak = 0,
            rating = FsrsScheduler.RATING_GOOD,
            exerciseType = LearnExerciseType.LISTEN_CHOICE,
            source = ReviewSource.LEARN,
        )
        assertEquals(MasteryStage.PASSIVE, first.newStage)
        assertEquals(1, first.newStreak)
        assertFalse(first.promoted)

        val second = MasteryEngine.transition(
            currentStage = first.newStage,
            currentStreak = first.newStreak,
            rating = FsrsScheduler.RATING_EASY,
            exerciseType = LearnExerciseType.GUIDED_CLOZE,
            source = ReviewSource.LEARN,
        )
        assertEquals(MasteryStage.PROMPTED, second.newStage)
        assertEquals(0, second.newStreak)
        assertTrue(second.promoted)
    }

    @Test
    fun promptedRequiresApplyScoreAtLeast8ToPromoteToActive() {
        val afterTyping = MasteryEngine.transition(
            currentStage = MasteryStage.PROMPTED,
            currentStreak = 0,
            rating = FsrsScheduler.RATING_GOOD,
            exerciseType = LearnExerciseType.TYPING_CLOZE,
            source = ReviewSource.LEARN,
        )
        assertEquals(MasteryStage.PROMPTED, afterTyping.newStage)
        assertEquals(1, afterTyping.newStreak)

        // Second typing turn alone cannot promote to Active
        val anotherTyping = MasteryEngine.transition(
            currentStage = afterTyping.newStage,
            currentStreak = afterTyping.newStreak,
            rating = FsrsScheduler.RATING_EASY,
            exerciseType = LearnExerciseType.TYPING_CLOZE,
            source = ReviewSource.LEARN,
        )
        assertEquals(MasteryStage.PROMPTED, anotherTyping.newStage)
        assertEquals(1, anotherTyping.newStreak)
        assertFalse(anotherTyping.promoted)

        // Apply < 8.0 stays at Prompted streak=1
        val weakApply = MasteryEngine.transition(
            currentStage = afterTyping.newStage,
            currentStreak = afterTyping.newStreak,
            rating = FsrsScheduler.RATING_GOOD,
            exerciseType = LearnExerciseType.CONTEXTUAL_APPLY,
            source = ReviewSource.LEARN,
            applyScore = 7.5,
        )
        assertEquals(MasteryStage.PROMPTED, weakApply.newStage)
        assertEquals(1, weakApply.newStreak)

        // Apply >= 8.0 promotes to Active
        val strongApply = MasteryEngine.transition(
            currentStage = afterTyping.newStage,
            currentStreak = afterTyping.newStreak,
            rating = FsrsScheduler.RATING_GOOD,
            exerciseType = LearnExerciseType.CONTEXTUAL_APPLY,
            source = ReviewSource.LEARN,
            applyScore = 8.0,
        )
        assertEquals(MasteryStage.ACTIVE, strongApply.newStage)
        assertEquals(0, strongApply.newStreak)
        assertTrue(strongApply.promoted)
    }

    @Test
    fun againDemotesOneStageAndResetsStreak() {
        val fromActive = MasteryEngine.transition(
            currentStage = MasteryStage.ACTIVE,
            currentStreak = 2,
            rating = FsrsScheduler.RATING_AGAIN,
            exerciseType = LearnExerciseType.CONTEXTUAL_APPLY,
            source = ReviewSource.LEARN,
        )
        assertEquals(MasteryStage.PROMPTED, fromActive.newStage)
        assertEquals(0, fromActive.newStreak)
        assertTrue(fromActive.demoted)

        val fromPrompted = MasteryEngine.transition(
            currentStage = MasteryStage.PROMPTED,
            currentStreak = 1,
            rating = FsrsScheduler.RATING_AGAIN,
            exerciseType = LearnExerciseType.TYPING_CLOZE,
            source = ReviewSource.FLASHCARD,
        )
        assertEquals(MasteryStage.PASSIVE, fromPrompted.newStage)
        assertEquals(0, fromPrompted.newStreak)
        assertTrue(fromPrompted.demoted)

        val fromPassive = MasteryEngine.transition(
            currentStage = MasteryStage.PASSIVE,
            currentStreak = 1,
            rating = FsrsScheduler.RATING_AGAIN,
            exerciseType = LearnExerciseType.GUIDED_CLOZE,
            source = ReviewSource.LEARN,
        )
        assertEquals(MasteryStage.PASSIVE, fromPassive.newStage)
        assertEquals(0, fromPassive.newStreak)
        assertFalse(fromPassive.demoted)
    }

    @Test
    fun hardAndFlashcardGoodNeverPromoteOrIncrementStreak() {
        val hard = MasteryEngine.transition(
            currentStage = MasteryStage.PASSIVE,
            currentStreak = 1,
            rating = FsrsScheduler.RATING_HARD,
            exerciseType = LearnExerciseType.GUIDED_CLOZE,
            source = ReviewSource.LEARN,
        )
        assertEquals(MasteryStage.PASSIVE, hard.newStage)
        assertEquals(1, hard.newStreak)

        val flashcardGood = MasteryEngine.transition(
            currentStage = MasteryStage.PASSIVE,
            currentStreak = 1,
            rating = FsrsScheduler.RATING_EASY,
            exerciseType = null,
            source = ReviewSource.FLASHCARD,
        )
        assertEquals(MasteryStage.PASSIVE, flashcardGood.newStage)
        assertEquals(1, flashcardGood.newStreak)
    }

    @Test
    fun blindFrameApplyPromotesPromptedToActiveWhenScoreMeetsThreshold() {
        val promoted = MasteryEngine.transition(
            currentStage = MasteryStage.PROMPTED,
            currentStreak = 1,
            rating = FsrsScheduler.RATING_GOOD,
            exerciseType = LearnExerciseType.BLIND_FRAME_APPLY,
            source = ReviewSource.LEARN,
            applyScore = 8.5,
        )
        assertEquals(MasteryStage.ACTIVE, promoted.newStage)
        assertEquals(0, promoted.newStreak)
        assertTrue(promoted.promoted)

        val cappedByPeek = MasteryEngine.transition(
            currentStage = MasteryStage.PROMPTED,
            currentStreak = 1,
            rating = FsrsScheduler.RATING_HARD,
            exerciseType = LearnExerciseType.BLIND_FRAME_APPLY,
            source = ReviewSource.LEARN,
            applyScore = 9.0,
        )
        assertEquals(MasteryStage.PROMPTED, cappedByPeek.newStage)
        assertEquals(1, cappedByPeek.newStreak)
    }
}
