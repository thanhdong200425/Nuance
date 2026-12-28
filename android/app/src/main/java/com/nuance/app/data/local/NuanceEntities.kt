package com.nuance.app.data.local

import androidx.compose.runtime.Immutable
import androidx.room3.ColumnInfo
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import androidx.room3.Relation
import com.nuance.app.data.model.CardRecord
import com.nuance.app.data.model.FsrsStateRecord
import com.nuance.app.data.model.ReviewLogRecord
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val entityJson = Json { ignoreUnknownKeys = true }

private const val MAX_TAG_CACHE_ENTRIES = 512
private val parsedTagsCache = object : LinkedHashMap<String, List<String>>(64, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<String>>?): Boolean =
        size > MAX_TAG_CACHE_ENTRIES
}

private fun decodeTagsCached(tagsJson: String): List<String> {
    if (tagsJson.isBlank() || tagsJson == "[]") return emptyList()
    synchronized(parsedTagsCache) {
        parsedTagsCache[tagsJson]?.let { return it }
    }
    val decoded = runCatching { entityJson.decodeFromString<List<String>>(tagsJson) }
        .getOrDefault(emptyList())
    synchronized(parsedTagsCache) {
        parsedTagsCache[tagsJson] = decoded
    }
    return decoded
}

@Immutable
@Entity(
    tableName = "cards",
    indices = [Index(value = ["updated_at"])],
)
data class CardEntity(
    @PrimaryKey val id: String,
    val term: String,
    @ColumnInfo(name = "card_type", defaultValue = "'vocab'") val cardType: String = "vocab",
    val ipa: String,
    @ColumnInfo(name = "part_of_speech") val partOfSpeech: String,
    val register: String,
    @ColumnInfo(name = "register_level") val registerLevel: Int? = null,
    @ColumnInfo(name = "nuance_vi") val nuanceVi: String,
    @ColumnInfo(name = "example_en") val exampleEn: String,
    @ColumnInfo(name = "example_vi") val exampleVi: String,
    @ColumnInfo(name = "cloze_prompt") val clozePrompt: String,
    @ColumnInfo(name = "cue_vi") val cueVi: String,
    @ColumnInfo(name = "tags_json") val tagsJson: String = "[]",
    @ColumnInfo(name = "audio_us_key") val audioUsKey: String? = null,
    @ColumnInfo(name = "audio_uk_key") val audioUkKey: String? = null,
    @ColumnInfo(name = "source_query") val sourceQuery: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    @ColumnInfo(name = "deleted_at") val deletedAt: String? = null,
) {
    fun tagsList(): List<String> = decodeTagsCached(tagsJson)

    fun toRecord(): CardRecord = CardRecord(
        id = id,
        term = term,
        cardType = com.nuance.app.data.model.CardType.fromApiValue(cardType),
        ipa = ipa,
        partOfSpeech = partOfSpeech,
        register = register,
        registerLevel = registerLevel,
        nuanceVi = nuanceVi,
        exampleEn = exampleEn,
        exampleVi = exampleVi,
        clozePrompt = clozePrompt,
        cueVi = cueVi,
        tags = tagsList(),
        audioUsKey = audioUsKey,
        audioUkKey = audioUkKey,
        sourceQuery = sourceQuery,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
    )

    companion object {
        fun fromRecord(record: CardRecord): CardEntity = CardEntity(
            id = record.id,
            term = record.term,
            cardType = record.cardType.apiValue,
            ipa = record.ipa,
            partOfSpeech = record.partOfSpeech,
            register = record.register,
            registerLevel = record.registerLevel,
            nuanceVi = record.nuanceVi,
            exampleEn = record.exampleEn,
            exampleVi = record.exampleVi,
            clozePrompt = record.clozePrompt,
            cueVi = record.cueVi,
            tagsJson = entityJson.encodeToString(record.tags),
            audioUsKey = record.audioUsKey,
            audioUkKey = record.audioUkKey,
            sourceQuery = record.sourceQuery,
            createdAt = record.createdAt,
            updatedAt = record.updatedAt,
            deletedAt = record.deletedAt,
        )
    }
}

@Immutable
@Entity(
    tableName = "fsrs_states",
    foreignKeys = [
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["card_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["due_at"]),
        Index(value = ["updated_at"]),
    ],
)
data class FsrsStateEntity(
    @PrimaryKey @ColumnInfo(name = "card_id") val cardId: String,
    @ColumnInfo(name = "due_at") val dueAt: String,
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    @ColumnInfo(name = "elapsed_days") val elapsedDays: Int = 0,
    @ColumnInfo(name = "scheduled_days") val scheduledDays: Int = 0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val state: Int = 0,
    @ColumnInfo(name = "last_review_at") val lastReviewAt: String? = null,
    @ColumnInfo(name = "updated_at") val updatedAt: String,
    @ColumnInfo(name = "mastery_stage", defaultValue = "'passive'") val masteryStage: String = "passive",
    @ColumnInfo(name = "stage_streak", defaultValue = "0") val stageStreak: Int = 0,
) {
    fun toRecord(): FsrsStateRecord = FsrsStateRecord(
        cardId = cardId,
        dueAt = dueAt,
        stability = stability,
        difficulty = difficulty,
        elapsedDays = elapsedDays,
        scheduledDays = scheduledDays,
        reps = reps,
        lapses = lapses,
        state = state,
        lastReviewAt = lastReviewAt,
        updatedAt = updatedAt,
        masteryStage = masteryStage,
        stageStreak = stageStreak,
    )

    companion object {
        fun fromRecord(record: FsrsStateRecord): FsrsStateEntity = FsrsStateEntity(
            cardId = record.cardId,
            dueAt = record.dueAt,
            stability = record.stability,
            difficulty = record.difficulty,
            elapsedDays = record.elapsedDays,
            scheduledDays = record.scheduledDays,
            reps = record.reps,
            lapses = record.lapses,
            state = record.state,
            lastReviewAt = record.lastReviewAt,
            updatedAt = record.updatedAt,
            masteryStage = record.masteryStage,
            stageStreak = record.stageStreak,
        )
    }
}

@Immutable
@Entity(
    tableName = "review_logs",
    foreignKeys = [
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["card_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["card_id"]),
        Index(value = ["reviewed_at"]),
    ],
)
data class ReviewLogEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "card_id") val cardId: String,
    val mode: String,
    @ColumnInfo(name = "exercise_type") val exerciseType: String? = null,
    val rating: Int,
    @ColumnInfo(name = "user_sentence") val userSentence: String? = null,
    @ColumnInfo(name = "ai_feedback_json") val aiFeedbackJson: String? = null,
    @ColumnInfo(name = "reviewed_at") val reviewedAt: String,
    val synced: Boolean = false,
) {
    fun toRecord(): ReviewLogRecord = ReviewLogRecord(
        id = id,
        cardId = cardId,
        mode = mode,
        exerciseType = exerciseType,
        rating = rating,
        userSentence = userSentence,
        aiFeedbackJson = aiFeedbackJson,
        reviewedAt = reviewedAt,
    )

    companion object {
        fun fromRecord(record: ReviewLogRecord, synced: Boolean = true): ReviewLogEntity =
            ReviewLogEntity(
                id = record.id,
                cardId = record.cardId,
                mode = record.mode,
                exerciseType = record.exerciseType,
                rating = record.rating,
                userSentence = record.userSentence,
                aiFeedbackJson = record.aiFeedbackJson,
                reviewedAt = record.reviewedAt,
                synced = synced,
            )
    }
}

@Immutable
@Entity(
    tableName = "lookup_history",
    indices = [Index(value = ["created_at"])],
)
data class LookupHistoryEntity(
    @PrimaryKey val id: String,
    val query: String,
    val mode: String,
    @ColumnInfo(name = "response_json") val responseJson: String,
    @ColumnInfo(name = "created_at") val createdAt: String,
)

@Immutable
data class CardWithFsrs(
    @Embedded val card: CardEntity,
    @Relation(
        parentColumns = ["id"],
        entityColumns = ["card_id"],
    )
    val fsrsState: FsrsStateEntity?,
)
