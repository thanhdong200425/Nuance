package com.nuance.app.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class Accent {
    @SerialName("us")
    US,

    @SerialName("uk")
    UK,
}

@Serializable
enum class LookupMode {
    @SerialName("vi_concept")
    VI_CONCEPT,

    @SerialName("vi_situation")
    VI_SITUATION,

    @SerialName("en_explain")
    EN_EXPLAIN,
}

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Immutable
@Serializable
data class HealthResponse(
    val status: String,
    val service: String,
    val aiProvider: String,
    val applyAiProvider: String,
    val ttsProvider: String,
    val timestamp: String,
)

@Serializable
data class LookupRequest(
    val query: String,
    val preferredAccent: Accent = Accent.US,
)

@Immutable
@Serializable
enum class CardType(val apiValue: String, val labelVi: String) {
    @SerialName("vocab")
    VOCAB("vocab", "Từ vựng"),

    @SerialName("frame")
    FRAME("frame", "Writing");

    companion object {
        fun fromApiValue(value: String?): CardType =
            entries.firstOrNull { it.apiValue == value?.trim()?.lowercase() } ?: VOCAB
    }
}

@Immutable
@Serializable
enum class MasteryStage(val apiValue: String, val labelVi: String) {
    @SerialName("passive")
    PASSIVE("passive", "Thụ động"),

    @SerialName("prompted")
    PROMPTED("prompted", "Gợi nhớ"),

    @SerialName("active")
    ACTIVE("active", "Chủ động");

    companion object {
        fun fromApiValue(value: String?): MasteryStage =
            entries.firstOrNull { it.apiValue == value?.trim()?.lowercase() } ?: PASSIVE
    }
}

@Serializable
enum class LearnExerciseType(val apiValue: String) {
    @SerialName("listen_choice")
    LISTEN_CHOICE("listen_choice"),

    @SerialName("guided_cloze")
    GUIDED_CLOZE("guided_cloze"),

    @SerialName("typing_cloze")
    TYPING_CLOZE("typing_cloze"),

    @SerialName("listen_type")
    LISTEN_TYPE("listen_type"),

    @SerialName("contextual_apply")
    CONTEXTUAL_APPLY("contextual_apply"),

    @SerialName("frame_cloze")
    FRAME_CLOZE("frame_cloze"),

    @SerialName("guided_frame_apply")
    GUIDED_FRAME_APPLY("guided_frame_apply"),

    @SerialName("blind_frame_apply")
    BLIND_FRAME_APPLY("blind_frame_apply");

    val isListening: Boolean
        get() = this == LISTEN_CHOICE || this == LISTEN_TYPE

    val isApply: Boolean
        get() = this == CONTEXTUAL_APPLY || this == GUIDED_FRAME_APPLY || this == BLIND_FRAME_APPLY

    val isFrameExercise: Boolean
        get() = this == FRAME_CLOZE || this == GUIDED_FRAME_APPLY || this == BLIND_FRAME_APPLY
}

@Serializable
data class LookupCandidate(
    val term: String,
    val ipa: String,
    val partOfSpeech: String,
    val register: String,
    val registerLevel: Int? = null,
    val nuanceVi: String,
    val exampleEn: String,
    val exampleVi: String,
    val clozePrompt: String,
    val cueVi: String,
    val suggestedTags: List<String> = emptyList(),
)

@Immutable
@Serializable
data class SituationSentence(
    val tone: String,
    val sentenceEn: String,
    val sentenceVi: String,
    val highlightedPhrases: List<String> = emptyList(),
)

@Immutable
@Serializable
data class LookupResponse(
    val id: String,
    val query: String,
    val mode: LookupMode,
    val candidates: List<LookupCandidate>,
    val situationSentences: List<SituationSentence>? = null,
    val comparisonNoteVi: String,
    val createdAt: String,
)

@Serializable
data class ApplyEvaluateRequest(
    val cardId: String? = null,
    val term: String,
    val contextPromptVi: String,
    val userSentence: String,
    val register: String? = null,
    val registerLevel: Int? = null,
    val nuanceVi: String? = null,
    val cardType: CardType? = null,
    val exerciseType: LearnExerciseType? = null,
)

@Immutable
@Serializable
data class ApplyEvaluateResponse(
    val score: Double,
    val verdict: String,
    val diffBefore: String,
    val diffAfter: String,
    val explanationVi: String,
    val polishedEn: String,
    val recommendedRating: Int,
)

@Serializable
data class LearnSessionCardInput(
    val cardId: String,
    val term: String,
    val cardType: CardType = CardType.VOCAB,
    val partOfSpeech: String = "",
    val register: String = "",
    val registerLevel: Int? = null,
    val nuanceVi: String,
    val exampleEn: String = "",
    val cueVi: String = "",
    val masteryStage: MasteryStage = MasteryStage.PASSIVE,
    val stageStreak: Int = 0,
)

@Serializable
data class LearnSessionRequest(
    val cards: List<LearnSessionCardInput>,
    val preferredAccent: Accent = Accent.US,
    val audioEnabled: Boolean = true,
)

@Immutable
@Serializable
data class LearnExerciseOption(
    val id: String,
    val labelVi: String,
    val nuanceNoteVi: String = "",
)

@Immutable
@Serializable
data class LearnExerciseItem(
    val cardId: String,
    val exerciseType: LearnExerciseType,
    val sentenceEn: String,
    val blankedSentenceEn: String,
    val sentenceVi: String,
    val expectedAnswer: String,
    val acceptedAnswers: List<String> = emptyList(),
    val contextPromptVi: String,
    val grammarHintVi: String = "",
    val explanationVi: String,
    val options: List<LearnExerciseOption>? = null,
    val correctOptionId: String? = null,
    val audioText: String? = null,
    val audioKey: String? = null,
    val audioUrl: String? = null,
)

@Immutable
@Serializable
data class LearnSessionResponse(
    val sessionId: String,
    val accent: Accent,
    val items: List<LearnExerciseItem>,
    val createdAt: String,
)

@Serializable
data class TtsRequest(
    val text: String,
    val accent: Accent = Accent.US,
)

@Immutable
@Serializable
data class TtsResponse(
    val audioKey: String,
    val audioUrl: String,
    val cached: Boolean,
    val contentType: String,
)

@Serializable
data class FrameExtractRequest(
    val input: String,
    val contextHint: String? = null,
)

@Immutable
@Serializable
data class ExtractedFrame(
    val frame: String,
    val functionVi: String,
    val category: String = "Writing",
    val register: String = "Học thuật / Writing",
    val registerLevel: Int? = 5,
    val nuanceVi: String,
    val exampleEn: String,
    val exampleVi: String = "",
    val clozePrompt: String = "",
    val suggestedTags: List<String> = listOf("Writing"),
)

@Immutable
@Serializable
data class FrameExtractResponse(
    val frames: List<ExtractedFrame>,
)

@Immutable
@Serializable
data class CardRecord(
    val id: String,
    val term: String,
    val cardType: CardType = CardType.VOCAB,
    val ipa: String,
    val partOfSpeech: String,
    val register: String,
    val registerLevel: Int? = null,
    val nuanceVi: String,
    val exampleEn: String,
    val exampleVi: String,
    val clozePrompt: String,
    val cueVi: String,
    val tags: List<String> = emptyList(),
    val audioUsKey: String? = null,
    val audioUkKey: String? = null,
    val sourceQuery: String? = null,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String? = null,
)

@Immutable
@Serializable
data class FsrsStateRecord(
    val cardId: String,
    val dueAt: String,
    val stability: Double,
    val difficulty: Double,
    val elapsedDays: Int,
    val scheduledDays: Int,
    val reps: Int,
    val lapses: Int,
    val state: Int,
    val lastReviewAt: String? = null,
    val updatedAt: String,
    val masteryStage: String = "passive",
    val stageStreak: Int = 0,
)

@Immutable
@Serializable
data class ReviewLogRecord(
    val id: String,
    val cardId: String,
    val mode: String,
    val exerciseType: String? = null,
    val rating: Int,
    val userSentence: String? = null,
    val aiFeedbackJson: String? = null,
    val reviewedAt: String,
)

@Serializable
data class SyncRequest(
    val lastSyncAt: String? = null,
    val upsertedCards: List<CardRecord> = emptyList(),
    val upsertedFsrsStates: List<FsrsStateRecord> = emptyList(),
    val newReviewLogs: List<ReviewLogRecord> = emptyList(),
)

@Serializable
data class SyncResponse(
    val serverTime: String,
    val cards: List<CardRecord> = emptyList(),
    val fsrsStates: List<FsrsStateRecord> = emptyList(),
    val reviewLogs: List<ReviewLogRecord> = emptyList(),
)
