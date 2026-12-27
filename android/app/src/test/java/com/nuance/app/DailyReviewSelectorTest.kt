package com.nuance.app

import com.nuance.app.data.fsrs.FsrsScheduler
import com.nuance.app.data.learn.DailyReviewSelector
import com.nuance.app.data.local.CardEntity
import com.nuance.app.data.local.CardWithFsrs
import com.nuance.app.data.local.FsrsStateEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant

class DailyReviewSelectorTest {
    private val now = Instant.parse("2026-12-27T00:00:00Z")

    private fun card(id: String, state: Int, dueAt: Instant): CardWithFsrs = CardWithFsrs(
        card = CardEntity(
            id = id,
            term = id,
            ipa = "/test/",
            partOfSpeech = "noun",
            register = "Tự nhiên",
            nuanceVi = "test",
            exampleEn = "example",
            exampleVi = "ví dụ",
            clozePrompt = "______",
            cueVi = "cue",
            createdAt = now.toString(),
            updatedAt = now.toString(),
        ),
        fsrsState = FsrsStateEntity(
            cardId = id,
            dueAt = dueAt.toString(),
            state = state,
            updatedAt = now.toString(),
        ),
    )

    @Test
    fun prioritizesLearningThenReviewThenNewAndCapsBatchAtFive() {
        val cards = listOf(
            card("new-1", FsrsScheduler.STATE_NEW, now.minus(Duration.ofMinutes(1))),
            card("new-2", FsrsScheduler.STATE_NEW, now.minus(Duration.ofMinutes(2))),
            card("rev-1", FsrsScheduler.STATE_REVIEW, now.minus(Duration.ofHours(3))),
            card("rev-2", FsrsScheduler.STATE_REVIEW, now.minus(Duration.ofHours(1))),
            card("learn-1", FsrsScheduler.STATE_LEARNING, now.minus(Duration.ofMinutes(5))),
            card("relearn-1", FsrsScheduler.STATE_RELEARNING, now.minus(Duration.ofMinutes(10))),
            card("future", FsrsScheduler.STATE_REVIEW, now.plus(Duration.ofDays(2))),
        )
        val selection = DailyReviewSelector.select(
            cards = cards,
            reviewedTodayCardIds = emptySet(),
            dailyCap = 15,
            now = now,
        )
        assertEquals(6, selection.totalDueCount)
        assertEquals(5, selection.nextBatch.size)
        assertEquals(
            listOf("relearn-1", "learn-1", "rev-1", "rev-2", "new-2"),
            selection.nextBatch.map { it.card.id },
        )
    }

    @Test
    fun respectsDailyCapWhileStillReturningDueLearningCards() {
        val cards = listOf(
            card("learn-due", FsrsScheduler.STATE_LEARNING, now.minus(Duration.ofMinutes(5))),
            card("rev-due", FsrsScheduler.STATE_REVIEW, now.minus(Duration.ofHours(2))),
        )
        val selection = DailyReviewSelector.select(
            cards = cards,
            reviewedTodayCardIds = setOf("a", "b", "c"),
            dailyCap = 3,
            now = now,
        )
        assertEquals(0, selection.remainingDailySlots)
        assertEquals(listOf("learn-due"), selection.dueCardsForToday.map { it.card.id })
    }
}
