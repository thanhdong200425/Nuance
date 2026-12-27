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
data class LookupCandidate(
    val term: String,
    val ipa: String,
    val partOfSpeech: String,
    val register: String,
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

@Immutable
@Serializable
data class CardRecord(
    val id: String,
    val term: String,
    val ipa: String,
    val partOfSpeech: String,
    val register: String,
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
)

@Immutable
@Serializable
data class ReviewLogRecord(
    val id: String,
    val cardId: String,
    val mode: String,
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
