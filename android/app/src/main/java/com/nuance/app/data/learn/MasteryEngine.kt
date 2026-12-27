package com.nuance.app.data.learn

import androidx.compose.runtime.Immutable
import com.nuance.app.data.fsrs.FsrsScheduler
import com.nuance.app.data.model.LearnExerciseType
import com.nuance.app.data.model.MasteryStage

enum class ReviewSource {
    LEARN,
    FLASHCARD,
    MANUAL_APPLY,
}

@Immutable
data class MasteryTransition(
    val previousStage: MasteryStage,
    val newStage: MasteryStage,
    val previousStreak: Int,
    val newStreak: Int,
) {
    val promoted: Boolean
        get() = newStage.ordinal > previousStage.ordinal

    val demoted: Boolean
        get() = newStage.ordinal < previousStage.ordinal
}

object MasteryEngine {
    const val REQUIRED_STREAK = 2
    const val APPLY_PROMOTION_MIN_SCORE = 8.0

    fun transition(
        currentStage: MasteryStage,
        currentStreak: Int,
        rating: Int,
        exerciseType: LearnExerciseType? = null,
        source: ReviewSource = ReviewSource.LEARN,
        applyScore: Double? = null,
    ): MasteryTransition {
        val safeStreak = currentStreak.coerceAtLeast(0)

        // Any Again resets streak and demotes by 1 stage.
        if (rating <= FsrsScheduler.RATING_AGAIN) {
            val demoted = when (currentStage) {
                MasteryStage.ACTIVE -> MasteryStage.PROMPTED
                MasteryStage.PROMPTED -> MasteryStage.PASSIVE
                MasteryStage.PASSIVE -> MasteryStage.PASSIVE
            }
            return MasteryTransition(
                previousStage = currentStage,
                newStage = demoted,
                previousStreak = safeStreak,
                newStreak = 0,
            )
        }

        // Manual Flashcard never increments streak or promotes.
        if (source == ReviewSource.FLASHCARD) {
            return MasteryTransition(
                previousStage = currentStage,
                newStage = currentStage,
                previousStreak = safeStreak,
                newStreak = safeStreak,
            )
        }

        // Hard keeps stage and streak unchanged.
        if (rating == FsrsScheduler.RATING_HARD) {
            return MasteryTransition(
                previousStage = currentStage,
                newStage = currentStage,
                previousStreak = safeStreak,
                newStreak = safeStreak,
            )
        }

        // Good (3) or Easy (4).
        return when (currentStage) {
            MasteryStage.PASSIVE -> {
                val nextStreak = safeStreak + 1
                if (nextStreak >= REQUIRED_STREAK) {
                    MasteryTransition(
                        previousStage = currentStage,
                        newStage = MasteryStage.PROMPTED,
                        previousStreak = safeStreak,
                        newStreak = 0,
                    )
                } else {
                    MasteryTransition(
                        previousStage = currentStage,
                        newStage = currentStage,
                        previousStreak = safeStreak,
                        newStreak = nextStreak,
                    )
                }
            }

            MasteryStage.PROMPTED -> {
                if (safeStreak == 0) {
                    MasteryTransition(
                        previousStage = currentStage,
                        newStage = currentStage,
                        previousStreak = safeStreak,
                        newStreak = 1,
                    )
                } else {
                    val isApplyPass =
                        (exerciseType == LearnExerciseType.CONTEXTUAL_APPLY ||
                            source == ReviewSource.MANUAL_APPLY) &&
                            (applyScore ?: 0.0) >= APPLY_PROMOTION_MIN_SCORE
                    if (isApplyPass) {
                        MasteryTransition(
                            previousStage = currentStage,
                            newStage = MasteryStage.ACTIVE,
                            previousStreak = safeStreak,
                            newStreak = 0,
                        )
                    } else {
                        MasteryTransition(
                            previousStage = currentStage,
                            newStage = currentStage,
                            previousStreak = safeStreak,
                            newStreak = 1,
                        )
                    }
                }
            }

            MasteryStage.ACTIVE -> MasteryTransition(
                previousStage = currentStage,
                newStage = MasteryStage.ACTIVE,
                previousStreak = safeStreak,
                newStreak = (safeStreak + 1).coerceAtMost(REQUIRED_STREAK),
            )
        }
    }
}
