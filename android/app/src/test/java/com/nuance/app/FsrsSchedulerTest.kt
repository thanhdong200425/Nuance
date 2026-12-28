package com.nuance.app

import com.nuance.app.data.fsrs.FsrsScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class FsrsSchedulerTest {
    private val baseTime = Instant.parse("2026-12-26T00:00:00Z")

    @Test
    fun newCardStartsDueImmediatelyWithZeroStats() {
        val state = FsrsScheduler.newState("card-1", baseTime)
        assertEquals(FsrsScheduler.STATE_NEW, state.state)
        assertEquals(0, state.reps)
        assertEquals(0, state.lapses)
        assertEquals(baseTime.toString(), state.dueAt)
    }

    @Test
    fun firstReviewTransitionsUseStrictSameDayLearningSteps() {
        val fresh = FsrsScheduler.newState("card-1", baseTime)

        val again = FsrsScheduler.schedule(fresh, FsrsScheduler.RATING_AGAIN, baseTime)
        assertEquals(FsrsScheduler.STATE_LEARNING, again.state)
        assertEquals(1, again.reps)
        assertEquals(0, again.scheduledDays)
        assertEquals(10L, Duration.between(baseTime, Instant.parse(again.dueAt)).toMinutes())

        val hard = FsrsScheduler.schedule(fresh, FsrsScheduler.RATING_HARD, baseTime)
        assertEquals(FsrsScheduler.STATE_LEARNING, hard.state)
        assertEquals(0, hard.scheduledDays)
        assertEquals(1L, Duration.between(baseTime, Instant.parse(hard.dueAt)).toHours())

        val good = FsrsScheduler.schedule(fresh, FsrsScheduler.RATING_GOOD, baseTime)
        assertEquals(FsrsScheduler.STATE_LEARNING, good.state)
        assertEquals(0, good.scheduledDays)
        assertEquals(4L, Duration.between(baseTime, Instant.parse(good.dueAt)).toHours())

        val easy = FsrsScheduler.schedule(fresh, FsrsScheduler.RATING_EASY, baseTime)
        assertEquals(FsrsScheduler.STATE_REVIEW, easy.state)
        assertEquals(4, easy.scheduledDays)
    }

    @Test
    fun strictRepeatedGoodSequenceMatchesHighRetentionSchedule() {
        var state = FsrsScheduler.newState("card-1", baseTime)
        var now = baseTime
        val history = mutableListOf<Int>()

        repeat(8) {
            state = FsrsScheduler.schedule(state, FsrsScheduler.RATING_GOOD, now)
            history.add(state.scheduledDays)
            assertTrue("Difficulty out of bounds: ${state.difficulty}", state.difficulty in 1.0..10.0)
            now = Instant.parse(state.dueAt)
        }

        assertEquals(listOf(0, 1, 2, 3, 5, 8, 13, 19), history)
    }

    @Test
    fun reviewCardAgainIncrementsLapseAndHardInRelearningPreservesState() {
        val fresh = FsrsScheduler.newState("card-1", baseTime)
        val afterGood1 = FsrsScheduler.schedule(fresh, FsrsScheduler.RATING_GOOD, baseTime)
        val afterGood2 = FsrsScheduler.schedule(afterGood1, FsrsScheduler.RATING_GOOD, Instant.parse(afterGood1.dueAt))
        val later = Instant.parse(afterGood2.dueAt)

        val afterForget = FsrsScheduler.schedule(afterGood2, FsrsScheduler.RATING_AGAIN, later)
        assertEquals(FsrsScheduler.STATE_RELEARNING, afterForget.state)
        assertEquals(1, afterForget.lapses)
        assertEquals(3, afterForget.reps)
        assertEquals(10L, Duration.between(later, Instant.parse(afterForget.dueAt)).toMinutes())

        val relearnHard = FsrsScheduler.schedule(afterForget, FsrsScheduler.RATING_HARD, later.plus(Duration.ofMinutes(10)))
        assertEquals(FsrsScheduler.STATE_RELEARNING, relearnHard.state)
        assertEquals(2L, Duration.between(later.plus(Duration.ofMinutes(10)), Instant.parse(relearnHard.dueAt)).toHours())
    }

    @Test
    fun reviewRatingsMaintainStrictOrdering() {
        var state = FsrsScheduler.newState("card-1", baseTime)
        state = FsrsScheduler.schedule(state, FsrsScheduler.RATING_GOOD, baseTime)
        state = FsrsScheduler.schedule(state, FsrsScheduler.RATING_GOOD, Instant.parse(state.dueAt))
        val now = Instant.parse(state.dueAt)

        val hard = FsrsScheduler.schedule(state, FsrsScheduler.RATING_HARD, now)
        val good = FsrsScheduler.schedule(state, FsrsScheduler.RATING_GOOD, now)
        val easy = FsrsScheduler.schedule(state, FsrsScheduler.RATING_EASY, now)

        assertTrue(hard.scheduledDays < good.scheduledDays)
        assertTrue(good.scheduledDays < easy.scheduledDays)
        assertEquals(FsrsScheduler.STATE_REVIEW, hard.state)
        assertEquals(FsrsScheduler.STATE_REVIEW, good.state)
        assertEquals(FsrsScheduler.STATE_REVIEW, easy.state)
    }

    @Test
    fun matureCardsNeverExceedMaximumInterval() {
        val mature = FsrsScheduler.newState("card-1", baseTime).copy(
            stability = 900.0,
            difficulty = 3.0,
            reps = 12,
            lastReviewAt = baseTime.toString(),
        )
        val now = baseTime.plus(Duration.ofDays(170))
        for (state in listOf(FsrsScheduler.STATE_REVIEW, FsrsScheduler.STATE_RELEARNING)) {
            for (rating in listOf(FsrsScheduler.RATING_GOOD, FsrsScheduler.RATING_EASY)) {
                val next = FsrsScheduler.schedule(mature.copy(state = state), rating, now)
                assertEquals(FsrsScheduler.MAXIMUM_INTERVAL, next.scheduledDays)
            }
        }
    }

    @Test
    fun previewIntervalsReturnsVietnameseLabelsForAllFourRatings() {
        val fresh = FsrsScheduler.newState("card-1", baseTime)
        val previews = FsrsScheduler.previewIntervals(fresh, baseTime)
        assertEquals(4, previews.size)
        assertEquals("10 phút", previews[FsrsScheduler.RATING_AGAIN])
        assertEquals("1 giờ", previews[FsrsScheduler.RATING_HARD])
        assertEquals("4 giờ", previews[FsrsScheduler.RATING_GOOD])
        assertEquals("4 ngày", previews[FsrsScheduler.RATING_EASY])
    }
}
