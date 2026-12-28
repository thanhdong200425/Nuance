package com.nuance.app.data.learn

import com.nuance.app.data.fsrs.FsrsScheduler
import com.nuance.app.data.model.LearnExerciseType

sealed interface TypingCheckResult {
    data object ExactMatch : TypingCheckResult
    data object NeedsInflection : TypingCheckResult
    data object Incorrect : TypingCheckResult
}

object TypingEvaluator {
    private val whitespaceRegex = Regex("\\s+")
    private val edgePunctuationRegex = Regex("^[\\s\"'“”‘’.,!?;:()\\[\\]]+|[\\s\"'“”‘’.,!?;:()\\[\\]]+$")

    fun normalize(text: String): String = text
        .replace('’', '\'')
        .replace('‘', '\'')
        .trim()
        .lowercase()
        .replace(edgePunctuationRegex, "")
        .replace(whitespaceRegex, " ")

    fun check(
        userInput: String,
        expectedAnswer: String,
        acceptedAnswers: List<String>,
        baseTerm: String,
    ): TypingCheckResult {
        val normalizedInput = normalize(userInput)
        if (normalizedInput.isEmpty()) return TypingCheckResult.Incorrect

        val validTargets = buildSet {
            add(normalize(expectedAnswer))
            acceptedAnswers.forEach { add(normalize(it)) }
        }.filter { it.isNotEmpty() }.toSet()

        if (normalizedInput in validTargets) {
            return TypingCheckResult.ExactMatch
        }

        val normalizedBase = normalize(baseTerm)
        val normalizedExpected = normalize(expectedAnswer)
        if (normalizedBase.isNotEmpty() &&
            normalizedBase != normalizedExpected &&
            normalizedInput == normalizedBase
        ) {
            return TypingCheckResult.NeedsInflection
        }

        return TypingCheckResult.Incorrect
    }

    /**
     * Reveals the first letter of each word (keeping spaces, hyphens, apostrophes),
     * then unlocks [extraRevealedLetters] additional letters left-to-right.
     */
    fun buildGuidedMask(
        expectedAnswer: String,
        extraRevealedLetters: Int = 0,
    ): String {
        val trimmed = expectedAnswer.trim()
        if (trimmed.isEmpty()) return ""

        var remainingExtra = extraRevealedLetters.coerceAtLeast(0)
        var atWordStart = true
        val builder = StringBuilder()

        for (ch in trimmed) {
            if (ch.isLetterOrDigit()) {
                if (atWordStart) {
                    builder.append(ch)
                    atWordStart = false
                } else if (remainingExtra > 0) {
                    builder.append(ch)
                    remainingExtra -= 1
                } else {
                    builder.append('_')
                }
            } else {
                builder.append(ch)
                atWordStart = (ch == ' ' || ch == '-' || ch == '/')
            }
        }

        return builder.toString()
    }

    fun autoGrade(
        exerciseType: LearnExerciseType,
        isCorrect: Boolean,
        hintsUsed: Int = 0,
        neededGrammarRetry: Boolean = false,
        applyScore: Double? = null,
        aiRecommendedRating: Int? = null,
        usedFramePeek: Boolean = false,
    ): Int {
        if (exerciseType.isApply) {
            val base = if (applyScore != null) {
                when {
                    applyScore >= 9.0 -> FsrsScheduler.RATING_EASY
                    applyScore >= 8.0 -> FsrsScheduler.RATING_GOOD
                    applyScore >= 5.0 -> FsrsScheduler.RATING_HARD
                    else -> FsrsScheduler.RATING_AGAIN
                }
            } else {
                aiRecommendedRating?.coerceIn(FsrsScheduler.RATING_AGAIN, FsrsScheduler.RATING_EASY)
                    ?: FsrsScheduler.RATING_AGAIN
            }
            return if (usedFramePeek && base > FsrsScheduler.RATING_HARD) {
                FsrsScheduler.RATING_HARD
            } else {
                base
            }
        }

        if (!isCorrect) return FsrsScheduler.RATING_AGAIN
        if (neededGrammarRetry || hintsUsed >= 2) return FsrsScheduler.RATING_HARD
        if (hintsUsed == 1) return FsrsScheduler.RATING_GOOD

        return when (exerciseType) {
            LearnExerciseType.LISTEN_CHOICE -> FsrsScheduler.RATING_GOOD
            LearnExerciseType.GUIDED_CLOZE -> FsrsScheduler.RATING_GOOD
            LearnExerciseType.TYPING_CLOZE,
            LearnExerciseType.LISTEN_TYPE,
            LearnExerciseType.FRAME_CLOZE,
            -> FsrsScheduler.RATING_EASY
            LearnExerciseType.CONTEXTUAL_APPLY,
            LearnExerciseType.GUIDED_FRAME_APPLY,
            LearnExerciseType.BLIND_FRAME_APPLY,
            -> FsrsScheduler.RATING_GOOD
        }
    }

    fun toRetryExerciseType(original: LearnExerciseType): LearnExerciseType = when (original) {
        LearnExerciseType.BLIND_FRAME_APPLY -> LearnExerciseType.GUIDED_FRAME_APPLY
        LearnExerciseType.GUIDED_FRAME_APPLY -> LearnExerciseType.FRAME_CLOZE
        LearnExerciseType.FRAME_CLOZE -> LearnExerciseType.FRAME_CLOZE
        LearnExerciseType.CONTEXTUAL_APPLY -> LearnExerciseType.TYPING_CLOZE
        LearnExerciseType.TYPING_CLOZE,
        LearnExerciseType.LISTEN_TYPE,
        LearnExerciseType.LISTEN_CHOICE,
        LearnExerciseType.GUIDED_CLOZE,
        -> LearnExerciseType.GUIDED_CLOZE
    }

    fun toMutedExerciseType(original: LearnExerciseType): LearnExerciseType = when (original) {
        LearnExerciseType.LISTEN_CHOICE -> LearnExerciseType.GUIDED_CLOZE
        LearnExerciseType.LISTEN_TYPE -> LearnExerciseType.TYPING_CLOZE
        else -> original
    }
}
