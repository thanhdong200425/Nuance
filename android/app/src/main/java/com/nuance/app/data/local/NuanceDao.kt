package com.nuance.app.data.local

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface NuanceDao {
    @Transaction
    @Query("SELECT * FROM cards WHERE deleted_at IS NULL ORDER BY created_at DESC")
    fun observeActiveCardsWithFsrs(): Flow<List<CardWithFsrs>>

    @Transaction
    @Query("SELECT * FROM cards WHERE deleted_at IS NULL ORDER BY created_at DESC")
    suspend fun getActiveCardsWithFsrs(): List<CardWithFsrs>

    @Query("SELECT * FROM cards WHERE updated_at > :since OR :since IS NULL")
    suspend fun getCardsUpdatedSince(since: String?): List<CardEntity>

    @Query("SELECT * FROM cards WHERE LOWER(term) = LOWER(:term) AND deleted_at IS NULL LIMIT 1")
    suspend fun findActiveCardByTerm(term: String): CardEntity?

    @Query("SELECT * FROM cards WHERE id = :id LIMIT 1")
    suspend fun getCardById(id: String): CardEntity?

    @Upsert
    suspend fun upsertCard(card: CardEntity)

    @Upsert
    suspend fun upsertCards(cards: List<CardEntity>)

    @Query("UPDATE cards SET deleted_at = :deletedAt, updated_at = :updatedAt WHERE id = :cardId")
    suspend fun softDeleteCard(cardId: String, deletedAt: String, updatedAt: String)

    @Query("UPDATE cards SET deleted_at = NULL, updated_at = :updatedAt WHERE id = :cardId")
    suspend fun restoreCard(cardId: String, updatedAt: String)

    @Query("UPDATE cards SET audio_us_key = :key, updated_at = :updatedAt WHERE id = :cardId")
    suspend fun updateAudioUsKey(cardId: String, key: String, updatedAt: String)

    @Query("UPDATE cards SET audio_uk_key = :key, updated_at = :updatedAt WHERE id = :cardId")
    suspend fun updateAudioUkKey(cardId: String, key: String, updatedAt: String)

    @Query("SELECT * FROM fsrs_states WHERE card_id = :cardId LIMIT 1")
    suspend fun getFsrsState(cardId: String): FsrsStateEntity?

    @Query("SELECT * FROM fsrs_states WHERE updated_at > :since OR :since IS NULL")
    suspend fun getFsrsStatesUpdatedSince(since: String?): List<FsrsStateEntity>

    @Upsert
    suspend fun upsertFsrsState(state: FsrsStateEntity)

    @Upsert
    suspend fun upsertFsrsStates(states: List<FsrsStateEntity>)

    @Query("SELECT COUNT(*) FROM review_logs WHERE reviewed_at >= :sinceIso")
    fun observeReviewCountSince(sinceIso: String): Flow<Int>

    @Query("SELECT DISTINCT card_id FROM review_logs WHERE reviewed_at >= :sinceIso")
    fun observeReviewedCardIdsSince(sinceIso: String): Flow<List<String>>

    @Query("SELECT DISTINCT card_id FROM review_logs WHERE reviewed_at >= :sinceIso")
    suspend fun getReviewedCardIdsSince(sinceIso: String): List<String>

    @Query("SELECT COUNT(*) FROM review_logs WHERE reviewed_at >= :sinceIso")
    suspend fun getReviewCountSince(sinceIso: String): Int

    @Query("SELECT * FROM review_logs WHERE synced = 0 ORDER BY reviewed_at ASC")
    suspend fun getUnsyncedReviewLogs(): List<ReviewLogEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReviewLog(log: ReviewLogEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReviewLogs(logs: List<ReviewLogEntity>)

    @Query("UPDATE review_logs SET rating = :rating, synced = 0 WHERE id = :id")
    suspend fun updateReviewLogRating(id: String, rating: Int)

    @Query("UPDATE review_logs SET synced = 1 WHERE id IN (:ids)")
    suspend fun markReviewLogsSynced(ids: List<String>)

    @Query("SELECT * FROM lookup_history ORDER BY created_at DESC LIMIT :limit")
    fun observeRecentLookups(limit: Int = 15): Flow<List<LookupHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLookupHistory(entry: LookupHistoryEntity)

    @Query("DELETE FROM lookup_history WHERE id NOT IN (SELECT id FROM lookup_history ORDER BY created_at DESC LIMIT 30)")
    suspend fun pruneLookupHistory()
}
