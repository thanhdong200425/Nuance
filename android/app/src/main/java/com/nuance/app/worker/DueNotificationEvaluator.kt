package com.nuance.app.worker

import com.nuance.app.data.learn.DailyReviewSelector
import com.nuance.app.data.local.CardWithFsrs
import com.nuance.app.data.model.CardType
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

data class DueBreakdown(
    val vocabDue: Int,
    val writingDue: Int,
) {
    val totalDue: Int
        get() = vocabDue + writingDue

    val exceedsThreshold: Boolean
        get() = totalDue > DueNotificationEvaluator.DUE_THRESHOLD
}

data class DueAlertDecision(
    val breakdown: DueBreakdown,
    val shouldNotifyNow: Boolean,
    val nextCheckAt: Instant?,
)

object DueNotificationEvaluator {
    const val DUE_THRESHOLD = 5
    const val COOLDOWN_HOURS = 4L
    const val QUIET_START_HOUR = 22
    const val QUIET_END_HOUR = 7

    /**
     * Counts the cards the Review tab would actually offer at [now]: each track applies its own daily
     * cap, so cards beyond today's quota never trigger an alert the user cannot act on.
     */
    fun countDue(
        cards: List<CardWithFsrs>,
        reviewedTodayCardIds: Set<String>,
        dailyCap: Int,
        now: Instant,
    ): DueBreakdown {
        val (writingCards, vocabCards) = cards
            .filter { it.card.deletedAt == null }
            .partition { CardType.fromApiValue(it.card.cardType) == CardType.FRAME }

        fun offeredCount(track: List<CardWithFsrs>): Int {
            val trackIds = track.mapTo(HashSet()) { it.card.id }
            return DailyReviewSelector.select(
                cards = track,
                reviewedTodayCardIds = reviewedTodayCardIds.filterTo(HashSet()) { it in trackIds },
                dailyCap = dailyCap,
                now = now,
            ).dueCardsForToday.size
        }

        return DueBreakdown(
            vocabDue = offeredCount(vocabCards),
            writingDue = offeredCount(writingCards),
        )
    }

    fun nextThresholdCrossingAt(
        cards: List<CardWithFsrs>,
        reviewedTodayCardIds: Set<String>,
        dailyCap: Int,
        now: Instant,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Instant? {
        val nextMidnight = now.atZone(zoneId).toLocalDate().plusDays(1).atStartOfDay(zoneId).toInstant()

        fun exceedsAt(instant: Instant): Boolean = countDue(
            cards = cards,
            reviewedTodayCardIds = if (instant.isBefore(nextMidnight)) reviewedTodayCardIds else emptySet(),
            dailyCap = dailyCap,
            now = instant,
        ).exceedsThreshold

        // Without new reviews the count only grows between two quota resets, so it can be bisected.
        fun firstExceeding(candidates: List<Instant>): Instant? {
            if (candidates.isEmpty() || !exceedsAt(candidates.last())) return null
            var low = 0
            var high = candidates.lastIndex
            while (low < high) {
                val mid = (low + high) / 2
                if (exceedsAt(candidates[mid])) high = mid else low = mid + 1
            }
            return candidates[low]
        }

        if (exceedsAt(now)) return now
        val (today, later) = cards
            .mapNotNull { item -> item.fsrsState?.dueAt?.let { runCatching { Instant.parse(it) }.getOrNull() } }
            .filter { it.isAfter(now) }
            .distinct()
            .sorted()
            .partition { it.isBefore(nextMidnight) }
        return firstExceeding(today) ?: firstExceeding(listOf(nextMidnight) + later)
    }

    fun adjustForQuietHours(
        target: Instant,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Instant {
        val zoned = target.atZone(zoneId)
        return when {
            zoned.hour >= QUIET_START_HOUR -> zoned.toLocalDate()
                .plusDays(1)
                .atTime(QUIET_END_HOUR, 0)
                .atZone(zoneId)
                .toInstant()
            zoned.hour < QUIET_END_HOUR -> zoned.toLocalDate()
                .atTime(QUIET_END_HOUR, 0)
                .atZone(zoneId)
                .toInstant()
            else -> target
        }
    }

    fun evaluate(
        cards: List<CardWithFsrs>,
        reviewedTodayCardIds: Set<String>,
        dailyCap: Int,
        now: Instant,
        lastAlertAt: Instant?,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): DueAlertDecision {
        val breakdown = countDue(cards, reviewedTodayCardIds, dailyCap, now)
        val cooldownUntil = lastAlertAt?.plus(Duration.ofHours(COOLDOWN_HOURS))
        if (!breakdown.exceedsThreshold) {
            val nextCheck = nextThresholdCrossingAt(cards, reviewedTodayCardIds, dailyCap, now, zoneId)
                ?.let { crossing -> if (cooldownUntil != null) maxOf(crossing, cooldownUntil) else crossing }
                ?.let { adjustForQuietHours(it, zoneId) }
            return DueAlertDecision(
                breakdown = breakdown,
                shouldNotifyNow = false,
                nextCheckAt = nextCheck,
            )
        }

        val zonedNow = now.atZone(zoneId)
        val inQuietHours = zonedNow.hour >= QUIET_START_HOUR || zonedNow.hour < QUIET_END_HOUR
        val cooldownActive = cooldownUntil != null && now.isBefore(cooldownUntil)

        return if (!inQuietHours && !cooldownActive) {
            DueAlertDecision(
                breakdown = breakdown,
                shouldNotifyNow = true,
                nextCheckAt = adjustForQuietHours(now.plus(Duration.ofHours(COOLDOWN_HOURS)), zoneId),
            )
        } else {
            val rawNext = if (cooldownActive) cooldownUntil else now
            DueAlertDecision(
                breakdown = breakdown,
                shouldNotifyNow = false,
                nextCheckAt = adjustForQuietHours(rawNext, zoneId),
            )
        }
    }

    fun formatAlertTitle(breakdown: DueBreakdown): String =
        "Nuance · Có ${breakdown.totalDue} thẻ đến hạn"

    fun formatAlertBody(breakdown: DueBreakdown): String = when {
        breakdown.vocabDue > 0 && breakdown.writingDue > 0 ->
            "Có ${breakdown.vocabDue} từ vựng và ${breakdown.writingDue} Writing đang chờ — vào ôn một phiên nhanh nhé."
        breakdown.writingDue > 0 ->
            "Có ${breakdown.writingDue} khung Writing đang đến hạn — vào luyện một phiên nhanh nhé."
        else ->
            "Có ${breakdown.vocabDue} thẻ từ vựng đang đến hạn — vào ôn một phiên nhanh nhé."
    }

    fun formatDailyBody(
        breakdown: DueBreakdown,
        displayCount: Int,
        dailyCap: Int,
    ): String = when {
        breakdown.vocabDue > 0 && breakdown.writingDue > 0 ->
            "Có $displayCount thẻ đến hạn (${breakdown.vocabDue} từ vựng, ${breakdown.writingDue} Writing · tối đa $dailyCap thẻ/ngày)."
        breakdown.writingDue > 0 ->
            "Có $displayCount khung Writing đang đến hạn (tối đa $dailyCap thẻ/ngày) — vào luyện nhẹ nhé."
        else ->
            "Có $displayCount thẻ từ vựng đến hạn (tối đa $dailyCap thẻ/ngày) — dành 3 phút ôn nhẹ nhàng nhé."
    }
}
