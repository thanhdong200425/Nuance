package com.nuance.app.data.fsrs

import com.nuance.app.data.model.FsrsStateRecord
import java.time.Duration
import java.time.Instant
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure-Kotlin FSRS-5 spaced-repetition scheduler.
 * States: 0 = New, 1 = Learning, 2 = Review, 3 = Relearning.
 * Ratings: 1 = Again, 2 = Hard, 3 = Good, 4 = Easy.
 */
object FsrsScheduler {
    const val STATE_NEW = 0
    const val STATE_LEARNING = 1
    const val STATE_REVIEW = 2
    const val STATE_RELEARNING = 3

    const val RATING_AGAIN = 1
    const val RATING_HARD = 2
    const val RATING_GOOD = 3
    const val RATING_EASY = 4

    const val DESIRED_RETENTION = 0.97
    const val MAXIMUM_INTERVAL = 180
    private const val DECAY = -0.5
    private const val FACTOR = 19.0 / 81.0
    private val INTERVAL_MODIFIER = (DESIRED_RETENTION.pow(1.0 / DECAY) - 1.0) / FACTOR
    private const val MILLIS_PER_DAY = 86_400_000.0

    // Default FSRS-5 parameters
    private val w = doubleArrayOf(
        0.40255, 1.18385, 3.173, 15.69105,
        7.1949, 0.5345, 1.4604, 0.0046,
        1.54575, 0.1192, 1.01925, 1.9395,
        0.11, 0.29605, 2.2698, 0.2315,
        2.9898, 0.51655, 0.6621,
    )

    fun newState(cardId: String, now: Instant = Instant.now()): FsrsStateRecord {
        val ts = now.toString()
        return FsrsStateRecord(
            cardId = cardId,
            dueAt = ts,
            stability = 0.0,
            difficulty = 0.0,
            elapsedDays = 0,
            scheduledDays = 0,
            reps = 0,
            lapses = 0,
            state = STATE_NEW,
            lastReviewAt = null,
            updatedAt = ts,
        )
    }

    fun schedule(
        current: FsrsStateRecord,
        rating: Int,
        now: Instant = Instant.now(),
    ): FsrsStateRecord {
        val r = rating.coerceIn(RATING_AGAIN, RATING_EASY)
        val ts = now.toString()
        val lastReview = current.lastReviewAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
        val elapsedDaysDouble = if (lastReview != null) {
            max(0.0, Duration.between(lastReview, now).toMillis() / MILLIS_PER_DAY)
        } else {
            0.0
        }
        val elapsedDays = elapsedDaysDouble.roundToInt()

        var nextState: Int
        var nextStability: Double
        var nextDifficulty: Double
        var scheduledDays: Int
        var nextDue: Instant
        var lapses = current.lapses

        if (current.state == STATE_NEW || current.reps == 0) {
            nextDifficulty = clampDifficulty(initDifficulty(r))
            nextStability = max(0.1, initStability(r))
            when (r) {
                RATING_AGAIN -> {
                    nextState = STATE_LEARNING
                    scheduledDays = 0
                    nextDue = now.plus(Duration.ofMinutes(10))
                }
                RATING_HARD -> {
                    nextState = STATE_LEARNING
                    scheduledDays = 0
                    nextDue = now.plus(Duration.ofHours(1))
                }
                RATING_GOOD -> {
                    nextState = STATE_LEARNING
                    scheduledDays = 0
                    nextDue = now.plus(Duration.ofHours(4))
                }
                else -> { // EASY
                    nextState = STATE_REVIEW
                    scheduledDays = nextIntervalDays(nextStability)
                    nextDue = now.plus(Duration.ofDays(scheduledDays.toLong()))
                }
            }
        } else {
            val prevS = max(0.1, current.stability)
            val prevD = if (current.difficulty > 0.0) current.difficulty else initDifficulty(RATING_GOOD)
            nextDifficulty = clampDifficulty(updateDifficulty(prevD, r))
            val retrievability = retrievability(elapsedDaysDouble, prevS)

            if (current.state == STATE_LEARNING || current.state == STATE_RELEARNING) {
                // Short-term stability update inside learning/relearning step
                nextStability = max(0.1, shortTermStability(prevS, r))
                when (r) {
                    RATING_AGAIN -> {
                        nextState = current.state
                        scheduledDays = 0
                        nextDue = now.plus(Duration.ofMinutes(10))
                    }
                    RATING_HARD -> {
                        nextState = current.state
                        scheduledDays = 0
                        nextDue = now.plus(Duration.ofHours(2))
                    }
                    RATING_GOOD -> {
                        nextState = STATE_REVIEW
                        scheduledDays = nextIntervalDays(nextStability)
                        nextDue = now.plus(Duration.ofDays(scheduledDays.toLong()))
                    }
                    else -> { // EASY
                        nextState = STATE_REVIEW
                        val goodS = max(0.1, shortTermStability(prevS, RATING_GOOD))
                        val goodInterval = nextIntervalDays(goodS)
                        scheduledDays = longerInterval(nextIntervalDays(nextStability), goodInterval)
                        nextDue = now.plus(Duration.ofDays(scheduledDays.toLong()))
                    }
                }
            } else {
                // STATE_REVIEW
                if (r == RATING_AGAIN) {
                    lapses += 1
                    val nextSMin = prevS / exp(w[17] * w[18])
                    nextStability = max(0.1, min(nextSMin, forgetStability(prevD, prevS, retrievability)))
                    nextState = STATE_RELEARNING
                    scheduledDays = 0
                    nextDue = now.plus(Duration.ofMinutes(10))
                } else {
                    val hardS = max(0.1, recallStability(prevD, prevS, retrievability, RATING_HARD))
                    val goodS = max(0.1, recallStability(prevD, prevS, retrievability, RATING_GOOD))
                    val easyS = max(0.1, recallStability(prevD, prevS, retrievability, RATING_EASY))
                    var hardInterval = nextIntervalDays(hardS)
                    var goodInterval = nextIntervalDays(goodS)
                    hardInterval = min(hardInterval, goodInterval)
                    goodInterval = longerInterval(goodInterval, hardInterval)
                    val easyInterval = longerInterval(nextIntervalDays(easyS), goodInterval)

                    nextState = STATE_REVIEW
                    when (r) {
                        RATING_HARD -> {
                            nextStability = hardS
                            scheduledDays = hardInterval
                        }
                        RATING_GOOD -> {
                            nextStability = goodS
                            scheduledDays = goodInterval
                        }
                        else -> {
                            nextStability = easyS
                            scheduledDays = easyInterval
                        }
                    }
                    nextDue = now.plus(Duration.ofDays(scheduledDays.toLong()))
                }
            }
        }

        return FsrsStateRecord(
            cardId = current.cardId,
            dueAt = nextDue.toString(),
            stability = round2(nextStability),
            difficulty = round2(nextDifficulty),
            elapsedDays = elapsedDays,
            scheduledDays = scheduledDays,
            reps = current.reps + 1,
            lapses = lapses,
            state = nextState,
            lastReviewAt = ts,
            updatedAt = ts,
        )
    }

    fun previewIntervals(
        current: FsrsStateRecord,
        now: Instant = Instant.now(),
    ): Map<Int, String> = (RATING_AGAIN..RATING_EASY).associateWith { rating ->
        val next = schedule(current, rating, now)
        val nextDue = Instant.parse(next.dueAt)
        formatIntervalVi(Duration.between(now, nextDue))
    }

    fun formatIntervalVi(duration: Duration): String {
        val totalMinutes = max(1L, duration.toMinutes())
        return when {
            totalMinutes < 60L -> "$totalMinutes phút"
            totalMinutes < 24L * 60L -> "${(totalMinutes / 60.0).roundToInt()} giờ"
            else -> {
                val days = totalMinutes / (24.0 * 60.0)
                when {
                    days < 30.0 -> "${days.roundToInt()} ngày"
                    days < 365.0 -> {
                        val months = days / 30.0
                        if (months < 10.0) {
                            "${"%.1f".format(months).removeSuffix(".0")} tháng"
                        } else {
                            "${months.roundToInt()} tháng"
                        }
                    }
                    else -> "${"%.1f".format(days / 365.0).removeSuffix(".0")} năm"
                }
            }
        }
    }

    private fun initStability(rating: Int): Double = w[rating - 1]

    private fun initDifficulty(rating: Int): Double =
        w[4] - exp(w[5] * (rating - 1)) + 1.0

    private fun updateDifficulty(d: Double, rating: Int): Double {
        val deltaD = -w[6] * (rating - 3)
        val damped = d + deltaD * (10.0 - d) / 9.0
        val initD4 = initDifficulty(RATING_EASY)
        return w[7] * initD4 + (1.0 - w[7]) * damped
    }

    private fun retrievability(elapsedDays: Double, stability: Double): Double =
        (1.0 + FACTOR * elapsedDays / stability).pow(DECAY)

    private fun recallStability(d: Double, s: Double, r: Double, rating: Int): Double {
        val hardPenalty = if (rating == RATING_HARD) w[15] else 1.0
        val easyBonus = if (rating == RATING_EASY) w[16] else 1.0
        return s * (
            exp(w[8]) *
                (11.0 - d) *
                s.pow(-w[9]) *
                (exp(w[10] * (1.0 - r)) - 1.0) *
                hardPenalty *
                easyBonus + 1.0
            )
    }

    private fun forgetStability(d: Double, s: Double, r: Double): Double =
        min(
            s,
            w[11] *
                d.pow(-w[12]) *
                ((s + 1.0).pow(w[13]) - 1.0) *
                exp(w[14] * (1.0 - r)),
        )

    private fun shortTermStability(s: Double, rating: Int): Double =
        s * exp(w[17] * (rating - 3 + w[18]))

    private fun nextIntervalDays(stability: Double): Int {
        val raw = stability * INTERVAL_MODIFIER
        return max(1, min(MAXIMUM_INTERVAL, raw.roundToInt()))
    }

    /** Keeps [interval] at least one day past [shorter], except where both sit at [MAXIMUM_INTERVAL]. */
    private fun longerInterval(interval: Int, shorter: Int): Int =
        min(MAXIMUM_INTERVAL, max(interval, shorter + 1))

    private fun clampDifficulty(d: Double): Double = min(10.0, max(1.0, d))

    private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
}
