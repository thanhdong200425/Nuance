package com.nuance.app.data.learn

import androidx.compose.runtime.Immutable
import com.nuance.app.data.fsrs.FsrsScheduler
import com.nuance.app.data.local.CardWithFsrs
import java.time.Instant

@Immutable
data class DailySelection(
    val dueCardsForToday: List<CardWithFsrs>,
    val nextBatch: List<CardWithFsrs>,
    val reviewedTodayCount: Int,
    val totalDueCount: Int,
    val remainingDailySlots: Int,
)

object DailyReviewSelector {
    const val LEARN_BATCH_SIZE = 5

    fun select(
        cards: List<CardWithFsrs>,
        reviewedTodayCardIds: Set<String>,
        dailyCap: Int,
        now: Instant,
        batchSize: Int = LEARN_BATCH_SIZE,
    ): DailySelection {
        val cap = dailyCap.coerceAtLeast(1)
        val remaining = (cap - reviewedTodayCardIds.size).coerceAtLeast(0)

        val dueNow = cards.filter { item ->
            val dueAt = item.fsrsState?.dueAt ?: return@filter true
            runCatching { !Instant.parse(dueAt).isAfter(now) }.getOrDefault(true)
        }

        val learningDue = dueNow
            .filter {
                val st = it.fsrsState?.state ?: FsrsScheduler.STATE_NEW
                st == FsrsScheduler.STATE_LEARNING || st == FsrsScheduler.STATE_RELEARNING
            }
            .sortedBy { it.fsrsState?.dueAt ?: "" }

        val reviewDue = dueNow
            .filter {
                val st = it.fsrsState?.state ?: FsrsScheduler.STATE_NEW
                st == FsrsScheduler.STATE_REVIEW && it.card.id !in reviewedTodayCardIds
            }
            .sortedBy { it.fsrsState?.dueAt ?: "" }

        val newDue = dueNow
            .filter {
                val st = it.fsrsState?.state ?: FsrsScheduler.STATE_NEW
                st == FsrsScheduler.STATE_NEW && it.card.id !in reviewedTodayCardIds
            }
            .sortedBy { it.fsrsState?.dueAt ?: "" }

        val selected = mutableListOf<CardWithFsrs>()
        val seen = mutableSetOf<String>()

        for (card in learningDue) {
            if (seen.add(card.card.id)) selected.add(card)
        }

        var slots = remaining
        for (card in reviewDue) {
            if (slots <= 0) break
            if (seen.add(card.card.id)) {
                selected.add(card)
                slots -= 1
            }
        }
        for (card in newDue) {
            if (slots <= 0) break
            if (seen.add(card.card.id)) {
                selected.add(card)
                slots -= 1
            }
        }

        return DailySelection(
            dueCardsForToday = selected,
            nextBatch = selected.take(batchSize.coerceAtLeast(1)),
            reviewedTodayCount = reviewedTodayCardIds.size,
            totalDueCount = dueNow.size,
            remainingDailySlots = remaining,
        )
    }
}
