package com.nuance.app

import com.nuance.app.data.fsrs.FsrsScheduler
import com.nuance.app.data.local.CardEntity
import com.nuance.app.data.local.CardWithFsrs
import com.nuance.app.data.local.FsrsStateEntity
import com.nuance.app.data.model.CardType
import com.nuance.app.worker.DueBreakdown
import com.nuance.app.worker.DueNotificationEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class DueNotificationEvaluatorTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")

    private fun atLocal(year: Int, month: Int, day: Int, hour: Int, minute: Int): Instant =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant()

    private fun makeCard(
        id: String,
        cardType: CardType,
        dueAt: Instant?,
        deletedAt: String? = null,
        state: Int = FsrsScheduler.STATE_NEW,
    ): CardWithFsrs {
        val ts = "2026-12-28T00:00:00Z"
        return CardWithFsrs(
            card = CardEntity(
                id = id,
                term = "term-$id",
                cardType = cardType.apiValue,
                ipa = "",
                partOfSpeech = "noun",
                register = "Trung tính",
                nuanceVi = "Nghĩa",
                exampleEn = "Example",
                exampleVi = "Ví dụ",
                clozePrompt = "Cloze",
                cueVi = "Gợi ý",
                createdAt = ts,
                updatedAt = ts,
                deletedAt = deletedAt,
            ),
            fsrsState = dueAt?.let {
                FsrsStateEntity(
                    cardId = id,
                    dueAt = it.toString(),
                    state = state,
                    updatedAt = ts,
                )
            },
        )
    }

    private fun countDue(
        cards: List<CardWithFsrs>,
        now: Instant,
        reviewedToday: Set<String> = emptySet(),
        dailyCap: Int = 15,
    ) = DueNotificationEvaluator.countDue(cards, reviewedToday, dailyCap, now)

    private fun crossingAt(
        cards: List<CardWithFsrs>,
        now: Instant,
        reviewedToday: Set<String> = emptySet(),
        dailyCap: Int = 15,
    ) = DueNotificationEvaluator.nextThresholdCrossingAt(cards, reviewedToday, dailyCap, now, zone)

    private fun evaluate(
        cards: List<CardWithFsrs>,
        now: Instant,
        lastAlertAt: Instant?,
        reviewedToday: Set<String> = emptySet(),
        dailyCap: Int = 15,
    ) = DueNotificationEvaluator.evaluate(cards, reviewedToday, dailyCap, now, lastAlertAt, zone)

    @Test
    fun countDueCombinesVocabAndWritingAgainstThresholdFive() {
        val now = atLocal(2026, 12, 28, 10, 0)
        val fiveCards = listOf(
            makeCard("v1", CardType.VOCAB, now.minus(Duration.ofHours(1))),
            makeCard("v2", CardType.VOCAB, now.minus(Duration.ofMinutes(30))),
            makeCard("v3", CardType.VOCAB, now),
            makeCard("f1", CardType.FRAME, now.minus(Duration.ofHours(2))),
            makeCard("f2", CardType.FRAME, null),
            makeCard("future", CardType.FRAME, now.plus(Duration.ofHours(1))),
            makeCard("deleted", CardType.VOCAB, now.minus(Duration.ofHours(3)), deletedAt = now.toString()),
        )

        val breakdownFive = countDue(fiveCards, now)
        assertEquals(3, breakdownFive.vocabDue)
        assertEquals(2, breakdownFive.writingDue)
        assertEquals(5, breakdownFive.totalDue)
        assertFalse(breakdownFive.exceedsThreshold)

        val sixCards = fiveCards + makeCard("f3", CardType.FRAME, now.minus(Duration.ofMinutes(1)))
        val breakdownSix = countDue(sixCards, now)
        assertEquals(3, breakdownSix.vocabDue)
        assertEquals(3, breakdownSix.writingDue)
        assertEquals(6, breakdownSix.totalDue)
        assertTrue(breakdownSix.exceedsThreshold)
    }

    @Test
    fun nextThresholdCrossingAtReturnsSixthEarliestDueInstant() {
        val now = atLocal(2026, 12, 28, 10, 0)
        val notEnoughCards = (1..5).map { idx ->
            makeCard("c$idx", CardType.VOCAB, now.plus(Duration.ofHours(idx.toLong())))
        }
        assertNull(crossingAt(notEnoughCards, now))

        val cards = listOf(
            makeCard("d1", CardType.VOCAB, now.minus(Duration.ofHours(2))),
            makeCard("d2", CardType.FRAME, now.minus(Duration.ofHours(1))),
            makeCard("u1", CardType.VOCAB, now.plus(Duration.ofHours(2))),
            makeCard("u2", CardType.FRAME, now.plus(Duration.ofHours(3))),
            makeCard("u3", CardType.VOCAB, now.plus(Duration.ofHours(4))),
            makeCard("u4", CardType.FRAME, now.plus(Duration.ofHours(4))),
            makeCard("u5", CardType.VOCAB, now.plus(Duration.ofHours(8))),
        )
        val crossing = crossingAt(cards, now)
        assertEquals(now.plus(Duration.ofHours(4)), crossing)
    }

    @Test
    fun quietHoursDeferNotificationsToSevenAm() {
        val lateNight = atLocal(2026, 12, 28, 22, 30)
        val earlyMorning = atLocal(2026, 12, 28, 3, 0)
        val expectedNextMorning = atLocal(2026, 12, 29, 7, 0)
        val expectedSameMorning = atLocal(2026, 12, 28, 7, 0)

        assertEquals(expectedNextMorning, DueNotificationEvaluator.adjustForQuietHours(lateNight, zone))
        assertEquals(expectedSameMorning, DueNotificationEvaluator.adjustForQuietHours(earlyMorning, zone))

        val cards = (1..6).map { idx ->
            makeCard("c$idx", if (idx % 2 == 0) CardType.FRAME else CardType.VOCAB, lateNight.minus(Duration.ofHours(1)))
        }
        val decisionNight = evaluate(cards, lateNight, lastAlertAt = null)
        assertFalse(decisionNight.shouldNotifyNow)
        assertEquals(expectedNextMorning, decisionNight.nextCheckAt)
    }

    @Test
    fun cooldownSuppressesRepeatedAlertsForFourHours() {
        val now = atLocal(2026, 12, 28, 12, 0)
        val cards = (1..6).map { idx ->
            makeCard("c$idx", CardType.VOCAB, now.minus(Duration.ofHours(1)))
        }
        val recentAlert = now.minus(Duration.ofHours(2))
        val suppressed = evaluate(cards, now, lastAlertAt = recentAlert)
        assertFalse(suppressed.shouldNotifyNow)
        assertEquals(recentAlert.plus(Duration.ofHours(4)), suppressed.nextCheckAt)

        val oldAlert = now.minus(Duration.ofHours(5))
        val allowed = evaluate(cards, now, lastAlertAt = oldAlert)
        assertTrue(allowed.shouldNotifyNow)
        assertEquals(now.plus(Duration.ofHours(4)), allowed.nextCheckAt)
    }

    @Test
    fun exhaustedDailyCapSuppressesAlertUntilNextMorning() {
        val now = atLocal(2026, 12, 28, 12, 0)
        val reviewed = (1..5).map { idx ->
            makeCard("done$idx", CardType.VOCAB, now.plus(Duration.ofDays(3)), state = FsrsScheduler.STATE_REVIEW)
        }
        val backlog = (1..20).map { idx ->
            makeCard("due$idx", CardType.VOCAB, now.minus(Duration.ofHours(1)), state = FsrsScheduler.STATE_REVIEW)
        }
        val reviewedToday = reviewed.map { it.card.id }.toSet()

        val decision = evaluate(reviewed + backlog, now, lastAlertAt = null, reviewedToday = reviewedToday, dailyCap = 5)
        assertEquals(0, decision.breakdown.totalDue)
        assertFalse(decision.shouldNotifyNow)
        assertNull("A cap of 5 on one track can never offer more than 5 cards", decision.nextCheckAt)

        val roomierCap = evaluate(reviewed + backlog, now, lastAlertAt = null, reviewedToday = reviewedToday, dailyCap = 6)
        assertEquals(1, roomierCap.breakdown.totalDue)
        assertFalse(roomierCap.shouldNotifyNow)
        assertEquals(atLocal(2026, 12, 29, 7, 0), roomierCap.nextCheckAt)
    }

    @Test
    fun learningCardsStillAlertAfterDailyCapIsReached() {
        val now = atLocal(2026, 12, 28, 12, 0)
        val learning = (1..6).map { idx ->
            makeCard("l$idx", CardType.VOCAB, now.minus(Duration.ofMinutes(5)), state = FsrsScheduler.STATE_LEARNING)
        }
        val decision = evaluate(
            learning,
            now,
            lastAlertAt = null,
            reviewedToday = learning.map { it.card.id }.toSet(),
            dailyCap = 5,
        )
        assertEquals(6, decision.breakdown.vocabDue)
        assertTrue(decision.shouldNotifyNow)
    }

    @Test
    fun nextCheckBelowThresholdWaitsForCooldown() {
        val now = atLocal(2026, 12, 28, 12, 0)
        val cards = (1..6).map { idx -> makeCard("c$idx", CardType.VOCAB, now.plus(Duration.ofHours(1))) }
        val lastAlert = now.minus(Duration.ofHours(1))
        assertEquals(now.plus(Duration.ofHours(3)), evaluate(cards, now, lastAlertAt = lastAlert).nextCheckAt)
        assertEquals(now.plus(Duration.ofHours(1)), evaluate(cards, now, lastAlertAt = null).nextCheckAt)
    }

    @Test
    fun formatsVietnameseTitleAndBodiesForAllTrackCombinations() {
        val mixed = DueBreakdown(vocabDue = 4, writingDue = 2)
        assertEquals("Nuance · Có 6 thẻ đến hạn", DueNotificationEvaluator.formatAlertTitle(mixed))
        assertTrue(DueNotificationEvaluator.formatAlertBody(mixed).contains("4 từ vựng"))
        assertTrue(DueNotificationEvaluator.formatAlertBody(mixed).contains("2 Writing"))
        assertTrue(DueNotificationEvaluator.formatDailyBody(mixed, 6, 15).contains("4 từ vựng, 2 Writing"))

        val vocabOnly = DueBreakdown(vocabDue = 6, writingDue = 0)
        assertTrue(DueNotificationEvaluator.formatAlertBody(vocabOnly).contains("6 thẻ từ vựng"))
        assertTrue(DueNotificationEvaluator.formatDailyBody(vocabOnly, 6, 15).contains("từ vựng"))

        val writingOnly = DueBreakdown(vocabDue = 0, writingDue = 7)
        assertTrue(DueNotificationEvaluator.formatAlertBody(writingOnly).contains("7 khung Writing"))
        assertTrue(DueNotificationEvaluator.formatDailyBody(writingOnly, 7, 15).contains("Writing"))
    }
}
