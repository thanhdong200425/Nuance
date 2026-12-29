package com.nuance.app.data.repository

import android.content.Context
import androidx.compose.runtime.Immutable
import com.nuance.app.data.audio.AudioPlaybackState
import com.nuance.app.data.audio.AudioPlayerManager
import com.nuance.app.data.fsrs.FsrsScheduler
import com.nuance.app.data.learn.MasteryEngine
import com.nuance.app.data.learn.MasteryTransition
import com.nuance.app.data.learn.ReviewSource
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
import com.nuance.app.data.model.CardType
import com.nuance.app.data.model.ExtractedFrame
import com.nuance.app.data.model.FrameExtractRequest
import com.nuance.app.data.model.FrameExtractResponse
import com.nuance.app.data.model.FsrsStateRecord
import com.nuance.app.data.model.HealthResponse
import com.nuance.app.data.model.LearnExerciseType
import com.nuance.app.data.model.LearnSessionCardInput
import com.nuance.app.data.model.LearnSessionRequest
import com.nuance.app.data.model.LearnSessionResponse
import com.nuance.app.data.model.LookupCandidate
import com.nuance.app.data.model.LookupRequest
import com.nuance.app.data.model.LookupResponse
import com.nuance.app.data.model.MasteryStage
import com.nuance.app.data.model.SyncRequest
import com.nuance.app.data.model.ThemeMode
import com.nuance.app.data.remote.NuanceApiClient
import com.nuance.app.worker.DueAlertDecision
import com.nuance.app.worker.DueNotificationEvaluator
import com.nuance.app.worker.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

data class SyncSummary(
    val serverTime: String,
    val pushedCards: Int,
    val pulledCards: Int,
    val pushedLogs: Int,
)

@Immutable
data class CommittedReview(
    val preReviewState: FsrsStateRecord,
    val updatedState: FsrsStateRecord,
    val transition: MasteryTransition,
    val logId: String,
    val reviewedAtIso: String,
)

class NuanceRepository(
    private val context: Context,
    private val dao: NuanceDao,
    private val apiClient: NuanceApiClient,
    private val settingsStore: SettingsStore,
    private val tokenStore: SecureTokenStore,
    private val audioPlayer: AudioPlayerManager,
    private val onSyncEnqueued: () -> Unit = { ReminderScheduler.enqueueSync(context) },
    private val onDueScheduleChanged: (
        enabled: Boolean,
        nextCheckAt: Instant?,
        exceedsThreshold: Boolean,
        replaceExisting: Boolean,
    ) -> Unit = { enabled, nextCheckAt, exceedsThreshold, replaceExisting ->
        if (!exceedsThreshold) {
            ReminderScheduler.cancelDueThresholdNotification(context)
        }
        ReminderScheduler.scheduleDueThresholdAt(context, enabled, nextCheckAt, replaceExisting)
    },
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val prefetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isoMillisFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)

    val cardsWithFsrs: Flow<List<CardWithFsrs>> = dao.observeActiveCardsWithFsrs()
    val settings: Flow<AppSettings> = settingsStore.settings
    val hasToken: Flow<Boolean> = tokenStore.hasToken
    val audioState: StateFlow<AudioPlaybackState> = audioPlayer.state

    val recentLookups: Flow<List<LookupResponse>> = dao.observeRecentLookups(15).map { entries ->
        entries.mapNotNull { entry ->
            runCatching { json.decodeFromString<LookupResponse>(entry.responseJson) }.getOrNull()
        }
    }

    private fun todayStartIsoFlow(): Flow<String> = flow {
        while (true) {
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val startOfDay = today.atStartOfDay(zone).toInstant()
            // Always emit milliseconds so SQLite lexicographical >= includes .001-.999 timestamps.
            emit(isoMillisFormatter.format(startOfDay))
            val nextMidnight = today.plusDays(1).atStartOfDay(zone).toInstant()
            val delayMs = Duration.between(Instant.now(), nextMidnight).toMillis().coerceAtLeast(0L) + 50L
            delay(delayMs)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeReviewedTodayCount(): Flow<Int> =
        todayStartIsoFlow().flatMapLatest { startOfDay ->
            dao.observeReviewCountSince(startOfDay)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeReviewedCardIdsToday(): Flow<Set<String>> =
        todayStartIsoFlow().flatMapLatest { startOfDay ->
            dao.observeReviewedCardIdsSince(startOfDay).map { it.toSet() }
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
            cardType = CardType.VOCAB.apiValue,
            ipa = candidate.ipa.trim(),
            partOfSpeech = candidate.partOfSpeech.trim(),
            register = candidate.register.trim(),
            registerLevel = candidate.registerLevel,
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
        onSyncEnqueued()
        refreshDueNotificationSchedule()
        return card
    }

    suspend fun extractFrames(
        input: String,
        contextHint: String? = null,
    ): Result<FrameExtractResponse> = runCatching {
        val s = settingsStore.current()
        val token = tokenStore.getToken()
        apiClient.extractFrames(
            baseUrl = s.apiBaseUrl,
            token = token,
            request = FrameExtractRequest(
                input = input.trim(),
                contextHint = contextHint?.trim()?.ifEmpty { null },
            ),
        )
    }

    suspend fun saveFrames(
        frames: List<ExtractedFrame>,
        sourceQuery: String? = null,
    ): List<CardEntity> {
        val saved = mutableListOf<CardEntity>()
        val now = Instant.now()
        val ts = now.toString()

        for (frame in frames) {
            val trimmedFrame = frame.frame.trim()
            if (trimmedFrame.isEmpty()) continue
            val existing = dao.findActiveCardByTerm(trimmedFrame)
            if (existing != null) {
                saved.add(existing)
                continue
            }
            val cleanedTags = frame.suggestedTags
                .map { it.trim().removePrefix("#") }
                .filter { it.isNotEmpty() }
                .distinct()
                .toMutableList()
            if (cleanedTags.none { it.equals("Writing", ignoreCase = true) }) {
                cleanedTags.add(0, "Writing")
            }
            val exampleEn = frame.exampleEn.trim().ifEmpty { trimmedFrame }
            val clozePrompt = frame.clozePrompt.trim().ifEmpty { exampleEn }
            val id = UUID.randomUUID().toString()
            val card = CardEntity(
                id = id,
                term = trimmedFrame,
                cardType = CardType.FRAME.apiValue,
                ipa = "",
                partOfSpeech = frame.category.trim().ifEmpty { "Writing" },
                register = frame.register.trim().ifEmpty { "Học thuật / Writing" },
                registerLevel = frame.registerLevel ?: 5,
                nuanceVi = frame.nuanceVi.trim().ifEmpty { frame.functionVi.trim() },
                exampleEn = exampleEn,
                exampleVi = frame.exampleVi.trim(),
                clozePrompt = clozePrompt,
                cueVi = frame.functionVi.trim(),
                tagsJson = json.encodeToString(cleanedTags),
                sourceQuery = sourceQuery?.trim()?.ifEmpty { null },
                createdAt = ts,
                updatedAt = ts,
                deletedAt = null,
            )
            val initialFsrs = FsrsStateEntity.fromRecord(FsrsScheduler.newState(id, now))
            dao.upsertCard(card)
            dao.upsertFsrsState(initialFsrs)
            saved.add(card)
        }

        if (saved.isNotEmpty()) {
            onSyncEnqueued()
            refreshDueNotificationSchedule()
        }
        return saved
    }

    suspend fun deleteCard(cardId: String) {
        val ts = Instant.now().toString()
        dao.softDeleteCard(cardId, deletedAt = ts, updatedAt = ts)
        onSyncEnqueued()
        refreshDueNotificationSchedule()
    }

    suspend fun restoreCard(cardId: String) {
        val ts = Instant.now().toString()
        dao.restoreCard(cardId, updatedAt = ts)
        onSyncEnqueued()
        refreshDueNotificationSchedule()
    }

    suspend fun generateLearnSession(
        cards: List<CardWithFsrs>,
        audioEnabled: Boolean = true,
    ): Result<LearnSessionResponse> = runCatching {
        val s = settingsStore.current()
        val token = tokenStore.getToken()
        val payload = cards.map { item ->
            val state = item.fsrsState
            LearnSessionCardInput(
                cardId = item.card.id,
                term = item.card.term,
                cardType = CardType.fromApiValue(item.card.cardType),
                partOfSpeech = item.card.partOfSpeech,
                register = item.card.register,
                registerLevel = item.card.registerLevel,
                nuanceVi = item.card.nuanceVi,
                exampleEn = item.card.exampleEn,
                cueVi = item.card.cueVi,
                masteryStage = MasteryStage.fromApiValue(state?.masteryStage),
                stageStreak = state?.stageStreak ?: 0,
            )
        }
        val response = apiClient.generateLearnSession(
            baseUrl = s.apiBaseUrl,
            token = token,
            request = LearnSessionRequest(
                cards = payload,
                preferredAccent = s.preferredAccent,
                audioEnabled = audioEnabled,
            ),
        )
        // Fire-and-forget local audio cache prefetch for listening items.
        response.items
            .filter { it.exerciseType.isListening && !it.audioText.isNullOrBlank() && !it.audioUrl.isNullOrBlank() }
            .forEach { item ->
                prefetchScope.launch {
                    audioPlayer.prefetchFromUrl(
                        text = item.audioText!!,
                        accent = response.accent,
                        audioUrl = item.audioUrl!!,
                        baseUrl = s.apiBaseUrl,
                        token = token,
                    )
                }
            }
        response
    }

    suspend fun evaluateApply(
        cardId: String?,
        term: String,
        contextPromptVi: String,
        userSentence: String,
        register: String? = null,
        registerLevel: Int? = null,
        nuanceVi: String? = null,
        cardType: CardType? = null,
        exerciseType: LearnExerciseType? = null,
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
                register = register,
                registerLevel = registerLevel,
                nuanceVi = nuanceVi,
                cardType = cardType,
                exerciseType = exerciseType,
            ),
        )
    }

    suspend fun recordReviewOutcome(
        cardId: String,
        mode: String,
        exerciseType: String?,
        rating: Int,
        source: ReviewSource,
        applyScore: Double? = null,
        userSentence: String? = null,
        aiFeedback: ApplyEvaluateResponse? = null,
        now: Instant = Instant.now(),
    ): CommittedReview {
        val preReviewState = dao.getFsrsState(cardId)?.toRecord() ?: FsrsScheduler.newState(cardId, now)
        val parsedExercise = LearnExerciseType.entries.firstOrNull { it.apiValue == exerciseType }
        val transition = MasteryEngine.transition(
            currentStage = MasteryStage.fromApiValue(preReviewState.masteryStage),
            currentStreak = preReviewState.stageStreak,
            rating = rating,
            exerciseType = parsedExercise,
            source = source,
            applyScore = applyScore,
        )
        val scheduled = FsrsScheduler.schedule(preReviewState, rating, now).copy(
            masteryStage = transition.newStage.apiValue,
            stageStreak = transition.newStreak,
        )
        dao.upsertFsrsState(FsrsStateEntity.fromRecord(scheduled))

        val logId = UUID.randomUUID().toString()
        val reviewedAtIso = now.toString()
        val log = ReviewLogEntity(
            id = logId,
            cardId = cardId,
            mode = mode,
            exerciseType = exerciseType,
            rating = rating,
            userSentence = userSentence?.trim()?.ifEmpty { null },
            aiFeedbackJson = aiFeedback?.let { json.encodeToString(it) },
            reviewedAt = reviewedAtIso,
            synced = false,
        )
        dao.insertReviewLog(log)
        onSyncEnqueued()
        refreshDueNotificationSchedule()

        return CommittedReview(
            preReviewState = preReviewState,
            updatedState = scheduled,
            transition = transition,
            logId = logId,
            reviewedAtIso = reviewedAtIso,
        )
    }

    suspend fun overrideCommittedReview(
        committed: CommittedReview,
        newRating: Int,
        exerciseType: LearnExerciseType?,
        source: ReviewSource,
        applyScore: Double? = null,
    ): CommittedReview {
        val reviewedAt = runCatching { Instant.parse(committed.reviewedAtIso) }.getOrDefault(Instant.now())
        val transition = MasteryEngine.transition(
            currentStage = MasteryStage.fromApiValue(committed.preReviewState.masteryStage),
            currentStreak = committed.preReviewState.stageStreak,
            rating = newRating,
            exerciseType = exerciseType,
            source = source,
            applyScore = applyScore,
        )
        val updatedState = FsrsScheduler.schedule(committed.preReviewState, newRating, reviewedAt).copy(
            masteryStage = transition.newStage.apiValue,
            stageStreak = transition.newStreak,
            updatedAt = Instant.now().toString(),
        )
        dao.upsertFsrsState(FsrsStateEntity.fromRecord(updatedState))
        dao.updateReviewLogRating(committed.logId, newRating)
        onSyncEnqueued()
        refreshDueNotificationSchedule()

        return committed.copy(
            updatedState = updatedState,
            transition = transition,
        )
    }

    suspend fun submitReview(
        cardId: String,
        mode: String,
        rating: Int,
        userSentence: String? = null,
        aiFeedback: ApplyEvaluateResponse? = null,
    ) {
        val source = if (mode == "apply") ReviewSource.MANUAL_APPLY else ReviewSource.FLASHCARD
        val exerciseType = if (mode == "apply") LearnExerciseType.CONTEXTUAL_APPLY.apiValue else "flashcard"
        recordReviewOutcome(
            cardId = cardId,
            mode = mode,
            exerciseType = exerciseType,
            rating = rating,
            source = source,
            applyScore = aiFeedback?.score,
            userSentence = userSentence,
            aiFeedback = aiFeedback,
        )
    }

    suspend fun playAudio(
        text: String,
        accent: Accent,
        cardId: String? = null,
        audioUrl: String? = null,
    ) {
        val s = settingsStore.current()
        val token = tokenStore.getToken()
        val key = audioPlayer.play(text, accent, s.apiBaseUrl, token, audioUrl)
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

    /**
     * @param refreshDueSchedule pass `false` from the due-threshold worker: refreshing replaces that
     * worker's own unique work and would cancel it mid-run.
     */
    suspend fun syncNow(refreshDueSchedule: Boolean = true): Result<SyncSummary> = runCatching {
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
        if (refreshDueSchedule) refreshDueNotificationSchedule()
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
        ReminderScheduler.schedulePeriodicDueCheck(context, enabled)
        refreshDueNotificationSchedule()
    }

    suspend fun evaluateDueAlert(now: Instant = Instant.now()): DueAlertDecision {
        val zoneId = ZoneId.systemDefault()
        val startOfDay = now.atZone(zoneId).toLocalDate().atStartOfDay(zoneId).toInstant()
        return DueNotificationEvaluator.evaluate(
            cards = dao.getActiveCardsWithFsrs(),
            reviewedTodayCardIds = dao.getReviewedCardIdsSince(startOfDay.toString()).toSet(),
            dailyCap = settingsStore.current().dailyCap,
            now = now,
            lastAlertAt = settingsStore.getLastDueAlertAt(),
            zoneId = zoneId,
        )
    }

    suspend fun refreshDueNotificationSchedule(replaceExisting: Boolean = true) {
        val settings = settingsStore.current()
        val now = Instant.now()
        val decision = evaluateDueAlert(now)
        val scheduledTarget = if (decision.shouldNotifyNow) {
            DueNotificationEvaluator.adjustForQuietHours(
                target = now.plus(Duration.ofMinutes(15)),
                zoneId = ZoneId.systemDefault(),
            )
        } else {
            decision.nextCheckAt
        }
        onDueScheduleChanged(
            settings.reminderEnabled,
            scheduledTarget,
            decision.breakdown.exceedsThreshold,
            replaceExisting,
        )
    }
}
