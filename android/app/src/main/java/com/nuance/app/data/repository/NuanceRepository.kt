package com.nuance.app.data.repository

import android.content.Context
import com.nuance.app.data.audio.AudioPlaybackState
import com.nuance.app.data.audio.AudioPlayerManager
import com.nuance.app.data.fsrs.FsrsScheduler
import com.nuance.app.data.local.AppSettings
import com.nuance.app.data.local.CardEntity
import com.nuance.app.data.local.CardWithFsrs
import com.nuance.app.data.local.FsrsStateEntity
import com.nuance.app.data.local.LookupHistoryEntity
import com.nuance.app.data.local.NuanceDao
import com.nuance.app.data.local.ReviewLogEntity
import com.nuance.app.data.local.SecureTokenStore
import com.nuance.app.data.local.SettingsStore
import com.nuance.app.data.model.Accent
import com.nuance.app.data.model.ApplyEvaluateRequest
import com.nuance.app.data.model.ApplyEvaluateResponse
import com.nuance.app.data.model.HealthResponse
import com.nuance.app.data.model.LookupCandidate
import com.nuance.app.data.model.LookupRequest
import com.nuance.app.data.model.LookupResponse
import com.nuance.app.data.model.SyncRequest
import com.nuance.app.data.model.ThemeMode
import com.nuance.app.data.remote.NuanceApiClient
import com.nuance.app.worker.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

data class SyncSummary(
    val serverTime: String,
    val pushedCards: Int,
    val pulledCards: Int,
    val pushedLogs: Int,
)

class NuanceRepository(
    private val context: Context,
    private val dao: NuanceDao,
    private val apiClient: NuanceApiClient,
    private val settingsStore: SettingsStore,
    private val tokenStore: SecureTokenStore,
    private val audioPlayer: AudioPlayerManager,
) {
    private val json = Json { ignoreUnknownKeys = true }

    val cardsWithFsrs: Flow<List<CardWithFsrs>> = dao.observeActiveCardsWithFsrs()
    val settings: Flow<AppSettings> = settingsStore.settings
    val hasToken: Flow<Boolean> = tokenStore.hasToken
    val audioState: StateFlow<AudioPlaybackState> = audioPlayer.state

    val recentLookups: Flow<List<LookupResponse>> = dao.observeRecentLookups(15).map { entries ->
        entries.mapNotNull { entry ->
            runCatching { json.decodeFromString<LookupResponse>(entry.responseJson) }.getOrNull()
        }
    }

    fun observeReviewedTodayCount(): Flow<Int> {
        val startOfDay = LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toString()
        return dao.observeReviewCountSince(startOfDay)
    }

    suspend fun lookup(query: String, preferredAccent: Accent? = null): Result<LookupResponse> =
        runCatching {
            val s = settingsStore.current()
            val token = tokenStore.getToken()
            val response = apiClient.lookup(
                baseUrl = s.apiBaseUrl,
                token = token,
                request = LookupRequest(
                    query = query.trim(),
                    preferredAccent = preferredAccent ?: s.preferredAccent,
                ),
            )
            dao.insertLookupHistory(
                LookupHistoryEntity(
                    id = response.id,
                    query = response.query,
                    mode = response.mode.name.lowercase(),
                    responseJson = json.encodeToString(response),
                    createdAt = response.createdAt,
                ),
            )
            dao.pruneLookupHistory()
            response
        }

    suspend fun saveCandidate(
        candidate: LookupCandidate,
        sourceQuery: String,
    ): CardEntity {
        val existing = dao.findActiveCardByTerm(candidate.term)
        if (existing != null) return existing

        val now = Instant.now()
        val ts = now.toString()
        val id = UUID.randomUUID().toString()
        val card = CardEntity(
            id = id,
            term = candidate.term.trim(),
            ipa = candidate.ipa.trim(),
            partOfSpeech = candidate.partOfSpeech.trim(),
            register = candidate.register.trim(),
            nuanceVi = candidate.nuanceVi.trim(),
            exampleEn = candidate.exampleEn.trim(),
            exampleVi = candidate.exampleVi.trim(),
            clozePrompt = candidate.clozePrompt.trim(),
            cueVi = candidate.cueVi.trim(),
            tagsJson = json.encodeToString(candidate.suggestedTags),
            sourceQuery = sourceQuery.trim().ifEmpty { null },
            createdAt = ts,
            updatedAt = ts,
            deletedAt = null,
        )
        val initialFsrs = FsrsStateEntity.fromRecord(FsrsScheduler.newState(id, now))
        dao.upsertCard(card)
        dao.upsertFsrsState(initialFsrs)
        ReminderScheduler.enqueueSync(context)
        return card
    }

    suspend fun deleteCard(cardId: String) {
        val ts = Instant.now().toString()
        dao.softDeleteCard(cardId, deletedAt = ts, updatedAt = ts)
        ReminderScheduler.enqueueSync(context)
    }

    suspend fun restoreCard(cardId: String) {
        val ts = Instant.now().toString()
        dao.restoreCard(cardId, updatedAt = ts)
        ReminderScheduler.enqueueSync(context)
    }

    suspend fun evaluateApply(
        cardId: String?,
        term: String,
        contextPromptVi: String,
        userSentence: String,
    ): Result<ApplyEvaluateResponse> = runCatching {
        val s = settingsStore.current()
        val token = tokenStore.getToken()
        apiClient.evaluateApply(
            baseUrl = s.apiBaseUrl,
            token = token,
            request = ApplyEvaluateRequest(
                cardId = cardId,
                term = term,
                contextPromptVi = contextPromptVi,
                userSentence = userSentence.trim(),
            ),
        )
    }

    suspend fun submitReview(
        cardId: String,
        mode: String,
        rating: Int,
        userSentence: String? = null,
        aiFeedback: ApplyEvaluateResponse? = null,
    ) {
        val now = Instant.now()
        val currentState = dao.getFsrsState(cardId)?.toRecord() ?: FsrsScheduler.newState(cardId, now)
        val updatedState = FsrsScheduler.schedule(currentState, rating, now)
        dao.upsertFsrsState(FsrsStateEntity.fromRecord(updatedState))

        val log = ReviewLogEntity(
            id = UUID.randomUUID().toString(),
            cardId = cardId,
            mode = mode,
            rating = rating,
            userSentence = userSentence?.trim()?.ifEmpty { null },
            aiFeedbackJson = aiFeedback?.let { json.encodeToString(it) },
            reviewedAt = now.toString(),
            synced = false,
        )
        dao.insertReviewLog(log)
        ReminderScheduler.enqueueSync(context)
    }

    suspend fun playAudio(text: String, accent: Accent, cardId: String? = null) {
        val s = settingsStore.current()
        val token = tokenStore.getToken()
        val key = audioPlayer.play(text, accent, s.apiBaseUrl, token)
        if (key != null && cardId != null) {
            val ts = Instant.now().toString()
            if (accent == Accent.UK) {
                dao.updateAudioUkKey(cardId, key, ts)
            } else {
                dao.updateAudioUsKey(cardId, key, ts)
            }
        }
    }

    fun stopAudio() = audioPlayer.stop()

    suspend fun checkConnection(overrideBaseUrl: String? = null): Result<HealthResponse> =
        runCatching {
            val baseUrl = overrideBaseUrl?.trim()?.ifEmpty { null } ?: settingsStore.current().apiBaseUrl
            apiClient.checkHealth(baseUrl)
        }

    suspend fun syncNow(): Result<SyncSummary> = runCatching {
        val s = settingsStore.current()
        val token = tokenStore.getToken()
        val since = s.lastSyncAt

        val localCards = dao.getCardsUpdatedSince(since).map { it.toRecord() }
        val localStates = dao.getFsrsStatesUpdatedSince(since).map { it.toRecord() }
        val unsyncedLogs = dao.getUnsyncedReviewLogs()

        val response = apiClient.sync(
            baseUrl = s.apiBaseUrl,
            token = token,
            request = SyncRequest(
                lastSyncAt = since,
                upsertedCards = localCards,
                upsertedFsrsStates = localStates,
                newReviewLogs = unsyncedLogs.map { it.toRecord() },
            ),
        )

        if (response.cards.isNotEmpty()) {
            dao.upsertCards(response.cards.map(CardEntity::fromRecord))
        }
        if (response.fsrsStates.isNotEmpty()) {
            dao.upsertFsrsStates(response.fsrsStates.map(FsrsStateEntity::fromRecord))
        }
        if (response.reviewLogs.isNotEmpty()) {
            dao.insertReviewLogs(response.reviewLogs.map { ReviewLogEntity.fromRecord(it, synced = true) })
        }
        if (unsyncedLogs.isNotEmpty()) {
            dao.markReviewLogsSynced(unsyncedLogs.map { it.id })
        }

        settingsStore.updateLastSyncAt(response.serverTime)
        SyncSummary(
            serverTime = response.serverTime,
            pushedCards = localCards.size,
            pulledCards = response.cards.size,
            pushedLogs = unsyncedLogs.size,
        )
    }

    suspend fun saveToken(token: String) = tokenStore.saveToken(token)
    suspend fun clearToken() = tokenStore.clearToken()
    suspend fun updateApiBaseUrl(url: String) = settingsStore.updateApiBaseUrl(url)
    suspend fun updatePreferredAccent(accent: Accent) = settingsStore.updatePreferredAccent(accent)
    suspend fun updateDailyCap(cap: Int) = settingsStore.updateDailyCap(cap)
    suspend fun updateThemeMode(mode: ThemeMode) = settingsStore.updateThemeMode(mode)

    suspend fun updateReminder(enabled: Boolean, hour: Int, minute: Int) {
        settingsStore.updateReminder(enabled, hour, minute)
        ReminderScheduler.scheduleDaily(context, enabled, hour, minute)
    }
}
