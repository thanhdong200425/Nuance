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
    fun firstReviewTransitionsByRating() {
        val fresh = FsrsScheduler.newState("card-1", baseTime)

        val again = FsrsScheduler.schedule(fresh, FsrsScheduler.RATING_AGAIN, baseTime)
        assertEquals(FsrsScheduler.STATE_LEARNING, again.state)
        assertEquals(1, again.reps)
        assertEquals(10L, Duration.between(baseTime, Instant.parse(again.dueAt)).toMinutes())

        val hard = FsrsScheduler.schedule(fresh, FsrsScheduler.RATING_HARD, baseTime)
        assertEquals(FsrsScheduler.STATE_LEARNING, hard.state)
        assertEquals(12L, Duration.between(baseTime, Instant.parse(hard.dueAt)).toHours())

        val good = FsrsScheduler.schedule(fresh, FsrsScheduler.RATING_GOOD, baseTime)
        assertEquals(FsrsScheduler.STATE_REVIEW, good.state)
        assertTrue(good.scheduledDays >= 1)

        val easy = FsrsScheduler.schedule(fresh, FsrsScheduler.RATING_EASY, baseTime)
        assertEquals(FsrsScheduler.STATE_REVIEW, easy.state)
        assertTrue(easy.scheduledDays >= 4)
        assertTrue(easy.scheduledDays > good.scheduledDays)
    }

    @Test
    fun reviewCardAgainIncrementsLapseAndMovesToRelearning() {
        val fresh = FsrsScheduler.newState("card-1", baseTime)
        val afterGood = FsrsScheduler.schedule(fresh, FsrsScheduler.RATING_GOOD, baseTime)
        val later = baseTime.plus(Duration.ofDays(afterGood.scheduledDays.toLong()))

        val afterForget = FsrsScheduler.schedule(afterGood, FsrsScheduler.RATING_AGAIN, later)
        assertEquals(FsrsScheduler.STATE_RELEARNING, afterForget.state)
        assertEquals(1, afterForget.lapses)
        assertEquals(2, afterForget.reps)
        assertEquals(10L, Duration.between(later, Instant.parse(afterForget.dueAt)).toMinutes())
    }

    @Test
    fun repeatedGoodReviewsGrowStabilityAndClampDifficulty() {
        var state = FsrsScheduler.newState("card-1", baseTime)
        var now = baseTime
        var prevStability = 0.0

        repeat(4) {
            state = FsrsScheduler.schedule(state, FsrsScheduler.RATING_GOOD, now)
            assertTrue("Expected stability to grow", state.stability > prevStability)
            assertTrue("Difficulty out of bounds: ${state.difficulty}", state.difficulty in 1.0..10.0)
            prevStability = state.stability
            now = Instant.parse(state.dueAt)
        }
        assertTrue(state.scheduledDays >= 10)
    }

    @Test
    fun previewIntervalsReturnsVietnameseLabelsForAllFourRatings() {
        val fresh = FsrsScheduler.newState("card-1", baseTime)
        val previews = FsrsScheduler.previewIntervals(fresh, baseTime)
        assertEquals(4, previews.size)
        assertEquals("10 phút", previews[FsrsScheduler.RATING_AGAIN])
        assertEquals("12 giờ", previews[FsrsScheduler.RATING_HARD])
        assertTrue(previews[FsrsScheduler.RATING_GOOD]!!.contains("ngày"))
        assertTrue(previews[FsrsScheduler.RATING_EASY]!!.contains("ngày"))
    }
}
