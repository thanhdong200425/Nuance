package com.nuance.app.worker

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

    fun countDue(
        cards: List<CardWithFsrs>,
        now: Instant,
    ): DueBreakdown {
        var vocabDue = 0
        var writingDue = 0

        for (item in cards) {
            if (item.card.deletedAt != null) continue
            val isDue = item.fsrsState?.dueAt
                ?.let { raw -> runCatching { !Instant.parse(raw).isAfter(now) }.getOrDefault(true) }
                ?: true
            if (!isDue) continue

            if (CardType.fromApiValue(item.card.cardType) == CardType.FRAME) {
                writingDue += 1
            } else {
                vocabDue += 1
            }
        }

        return DueBreakdown(vocabDue = vocabDue, writingDue = writingDue)
    }

    fun nextThresholdCrossingAt(
        cards: List<CardWithFsrs>,
        now: Instant,
    ): Instant? {
        val dueTimes = cards
            .asSequence()
            .filter { it.card.deletedAt == null }
            .map { item ->
                item.fsrsState?.dueAt
                    ?.let { raw -> runCatching { Instant.parse(raw) }.getOrNull() }
                    ?: now
            }
            .sorted()
            .toList()

        if (dueTimes.size <= DUE_THRESHOLD) return null
        val sixthDue = dueTimes[DUE_THRESHOLD]
        return if (sixthDue.isAfter(now)) sixthDue else now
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
        now: Instant,
        lastAlertAt: Instant?,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): DueAlertDecision {
        val breakdown = countDue(cards, now)
        if (!breakdown.exceedsThreshold) {
            val nextCheck = nextThresholdCrossingAt(cards, now)?.let { adjustForQuietHours(it, zoneId) }
            return DueAlertDecision(
                breakdown = breakdown,
                shouldNotifyNow = false,
                nextCheckAt = nextCheck,
            )
        }

        val zonedNow = now.atZone(zoneId)
        val inQuietHours = zonedNow.hour >= QUIET_START_HOUR || zonedNow.hour < QUIET_END_HOUR
        val cooldownUntil = lastAlertAt?.plus(Duration.ofHours(COOLDOWN_HOURS))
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
