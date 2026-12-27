package com.nuance.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nuance.app.data.audio.AudioPlaybackState
import com.nuance.app.data.fsrs.FsrsScheduler
import com.nuance.app.data.learn.DailyReviewSelector
import com.nuance.app.data.learn.MasteryTransition
import com.nuance.app.data.learn.ReviewSource
import com.nuance.app.data.learn.TypingCheckResult
import com.nuance.app.data.learn.TypingEvaluator
import com.nuance.app.data.local.AppSettings
import com.nuance.app.data.local.CardWithFsrs
import com.nuance.app.data.local.FsrsStateEntity
import com.nuance.app.data.model.Accent
import com.nuance.app.data.model.ApplyEvaluateResponse
import com.nuance.app.data.model.HealthResponse
import com.nuance.app.data.model.LearnExerciseItem
import com.nuance.app.data.model.LearnExerciseType
import com.nuance.app.data.model.LookupCandidate
import com.nuance.app.data.model.LookupResponse
import com.nuance.app.data.model.MasteryStage
import com.nuance.app.data.model.ThemeMode
import com.nuance.app.data.repository.CommittedReview
import com.nuance.app.data.repository.NuanceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

enum class ReviewTabMode {
    LEARN,
    FLASHCARD,
    APPLY,
}

enum class LearnPhase {
    IDLE,
    LOADING,
    ACTIVE,
    SUMMARY,
    OFFLINE_FALLBACK,
}

data class LearnQueueEntry(
    val card: CardWithFsrs,
    val item: LearnExerciseItem,
    val effectiveType: LearnExerciseType,
    val isRetry: Boolean = false,
)

data class LearnAnswerOutcome(
    val isCorrect: Boolean,
    val selectedOptionId: String? = null,
    val userInput: String? = null,
    val applyFeedback: ApplyEvaluateResponse? = null,
    val rating: Int,
    val nextIntervalLabel: String,
    val intervalPreviews: Map<Int, String> = emptyMap(),
    val transition: MasteryTransition? = null,
    val isRetry: Boolean = false,
    val isOverrideExpanded: Boolean = false,
    val committedReview: CommittedReview? = null,
)

data class PromotedWordSummary(
    val cardId: String,
    val term: String,
    val newStage: MasteryStage,
)

data class LearnSessionUiState(
    val phase: LearnPhase = LearnPhase.IDLE,
    val accent: Accent = Accent.US,
    val queue: List<LearnQueueEntry> = emptyList(),
    val currentIndex: Int = 0,
    val totalInitialCards: Int = 0,
    val firstTryCorrectCount: Int = 0,
    val audioMutedForSession: Boolean = false,
    val typedAnswer: String = "",
    val hintsUsed: Int = 0,
    val grammarRetryUsed: Boolean = false,
    val grammarRetryPrompt: String? = null,
    val applySentence: String = "",
    val isEvaluatingApply: Boolean = false,
    val applyError: String? = null,
    val outcome: LearnAnswerOutcome? = null,
    val promotedWords: List<PromotedWordSummary> = emptyList(),
    val errorMessage: String? = null,
    val hasMoreDueAfterBatch: Boolean = false,
) {
    val currentEntry: LearnQueueEntry?
        get() = queue.getOrNull(currentIndex)
}

data class LookupUiState(
    val query: String = "",
    val isLoading: Boolean = false,
    val result: LookupResponse? = null,
    val error: String? = null,
    val recentLookups: List<LookupResponse> = emptyList(),
    val savedTerms: Set<String> = emptySet(),
    val preferredAccent: Accent = Accent.US,
)

data class ReviewUiState(
    val mode: ReviewTabMode = ReviewTabMode.LEARN,
    val currentCard: CardWithFsrs? = null,
    val dueCount: Int = 0,
    val reviewedToday: Int = 0,
    val dailyCap: Int = 15,
    val isAnswerRevealed: Boolean = false,
    val intervalPreviews: Map<Int, String> = emptyMap(),
    val applySentence: String = "",
    val isEvaluating: Boolean = false,
    val applyFeedback: ApplyEvaluateResponse? = null,
    val applyError: String? = null,
    val overrideCardId: String? = null,
    val learn: LearnSessionUiState = LearnSessionUiState(),
)

data class VaultUiState(
    val searchQuery: String = "",
    val selectedTag: String? = null,
    val availableTags: List<String> = emptyList(),
    val cards: List<CardWithFsrs> = emptyList(),
    val totalCount: Int = 0,
    val dueCount: Int = 0,
    val selectedCard: CardWithFsrs? = null,
)

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val hasToken: Boolean = false,
    val isCheckingHealth: Boolean = false,
    val healthResult: HealthResponse? = null,
    val healthError: String? = null,
    val isSyncing: Boolean = false,
    val syncStatusMessage: String? = null,
)

data class NuanceUiState(
    val selectedTab: Int = 0,
    val lookup: LookupUiState = LookupUiState(),
    val review: ReviewUiState = ReviewUiState(),
    val vault: VaultUiState = VaultUiState(),
    val settings: SettingsUiState = SettingsUiState(),
    val audio: AudioPlaybackState = AudioPlaybackState(),
    val snackbarMessage: String? = null,
    val undoDeletedCardId: String? = null,
    val isLoaded: Boolean = false,
)

private data class TransientState(
    val selectedTab: Int = 0,
    val query: String = "",
    val isLookupLoading: Boolean = false,
    val lookupResult: LookupResponse? = null,
    val lookupError: String? = null,
    val reviewMode: ReviewTabMode = ReviewTabMode.LEARN,
    val isAnswerRevealed: Boolean = false,
    val applySentence: String = "",
    val isEvaluating: Boolean = false,
    val applyFeedback: ApplyEvaluateResponse? = null,
    val applyError: String? = null,
    val overrideReviewCardId: String? = null,
    val learn: LearnSessionUiState = LearnSessionUiState(),
    val vaultQuery: String = "",
    val vaultTag: String? = null,
    val selectedVaultCardId: String? = null,
    val isCheckingHealth: Boolean = false,
    val healthResult: HealthResponse? = null,
    val healthError: String? = null,
    val isSyncing: Boolean = false,
    val syncStatusMessage: String? = null,
    val snackbarMessage: String? = null,
    val undoDeletedCardId: String? = null,
)

class NuanceViewModel(
    private val repository: NuanceRepository,
    initialTab: Int = 0,
) : ViewModel() {

    private val transient = MutableStateFlow(TransientState(selectedTab = initialTab))
    private var latestSnapshot: RepoSnapshot? = null
    private var isLearnRequestInFlight = false
    private var autoLearnAttemptedForCurrentVisit = false

    private val repoFlow = combine(
        repository.cardsWithFsrs,
        repository.recentLookups,
        repository.observeReviewedCardIdsToday(),
        repository.settings,
        repository.hasToken,
    ) { cards, history, reviewedTodayIds, settings, hasToken ->
        RepoSnapshot(cards, history, reviewedTodayIds, settings, hasToken)
    }

    val uiState: StateFlow<NuanceUiState> = combine(
        repoFlow,
        transient,
        repository.audioState,
    ) { repo, ui, audio ->
        latestSnapshot = repo
        val now = Instant.now()
        val selection = DailyReviewSelector.select(
            cards = repo.cards,
            reviewedTodayCardIds = repo.reviewedTodayIds,
            dailyCap = repo.settings.dailyCap,
            now = now,
        )

        val savedTerms = repo.cards.map { it.card.term.trim().lowercase() }.toSet()

        val activeReviewCard = when {
            ui.overrideReviewCardId != null ->
                repo.cards.firstOrNull { it.card.id == ui.overrideReviewCardId }
            else -> selection.dueCardsForToday.firstOrNull()
        }

        val previews = activeReviewCard?.let { card ->
            val stateRecord = card.fsrsState?.toRecord() ?: FsrsScheduler.newState(card.card.id, now)
            FsrsScheduler.previewIntervals(stateRecord, now)
        }.orEmpty()

        val allTags = repo.cards
            .flatMap { it.card.tagsList() }
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()

        val filteredVaultCards = repo.cards.filter { item ->
            val matchesTag = ui.vaultTag == null || item.card.tagsList().any {
                it.trim().removePrefix("#").equals(ui.vaultTag, ignoreCase = true)
            }
            val q = ui.vaultQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                item.card.term.lowercase().contains(q) ||
                item.card.nuanceVi.lowercase().contains(q) ||
                item.card.exampleEn.lowercase().contains(q) ||
                item.card.exampleVi.lowercase().contains(q)
            matchesTag && matchesQuery
        }

        val selectedVaultCard = ui.selectedVaultCardId?.let { id ->
            repo.cards.firstOrNull { it.card.id == id }
        }

        val learnWithDueFlag = ui.learn.copy(
            hasMoreDueAfterBatch = selection.dueCardsForToday.isNotEmpty(),
        )

        NuanceUiState(
            selectedTab = ui.selectedTab,
            lookup = LookupUiState(
                query = ui.query,
                isLoading = ui.isLookupLoading,
                result = ui.lookupResult,
                error = ui.lookupError,
                recentLookups = repo.history,
                savedTerms = savedTerms,
                preferredAccent = repo.settings.preferredAccent,
            ),
            review = ReviewUiState(
                mode = ui.reviewMode,
                currentCard = activeReviewCard,
                dueCount = selection.dueCardsForToday.size,
                reviewedToday = selection.reviewedTodayCount,
                dailyCap = repo.settings.dailyCap,
                isAnswerRevealed = ui.isAnswerRevealed,
                intervalPreviews = previews,
                applySentence = ui.applySentence,
                isEvaluating = ui.isEvaluating,
                applyFeedback = ui.applyFeedback,
                applyError = ui.applyError,
                overrideCardId = ui.overrideReviewCardId,
                learn = learnWithDueFlag,
            ),
            vault = VaultUiState(
                searchQuery = ui.vaultQuery,
                selectedTag = ui.vaultTag,
                availableTags = allTags,
                cards = filteredVaultCards,
                totalCount = repo.cards.size,
                dueCount = selection.totalDueCount,
                selectedCard = selectedVaultCard,
            ),
            settings = SettingsUiState(
                settings = repo.settings,
                hasToken = repo.hasToken,
                isCheckingHealth = ui.isCheckingHealth,
                healthResult = ui.healthResult,
                healthError = ui.healthError,
                isSyncing = ui.isSyncing,
                syncStatusMessage = ui.syncStatusMessage,
            ),
            audio = audio,
            snackbarMessage = ui.snackbarMessage,
            undoDeletedCardId = ui.undoDeletedCardId,
            isLoaded = true,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NuanceUiState(selectedTab = initialTab),
    )

    init {
        viewModelScope.launch {
            repoFlow.collect { repo ->
                latestSnapshot = repo
                val ui = transient.value
                if (ui.selectedTab == 1 &&
                    ui.reviewMode == ReviewTabMode.LEARN &&
                    ui.learn.phase == LearnPhase.IDLE &&
                    !autoLearnAttemptedForCurrentVisit
                ) {
                    val selection = DailyReviewSelector.select(
                        cards = repo.cards,
                        reviewedTodayCardIds = repo.reviewedTodayIds,
                        dailyCap = repo.settings.dailyCap,
                        now = Instant.now(),
                    )
                    if (selection.nextBatch.isNotEmpty()) {
                        autoLearnAttemptedForCurrentVisit = true
                        startLearnSession()
                    }
                }
            }
        }
    }

    fun selectTab(index: Int) {
        val prevTab = transient.value.selectedTab
        if (prevTab == 1 && index != 1) {
            repository.stopAudio()
            autoLearnAttemptedForCurrentVisit = false
        }
        transient.update { it.copy(selectedTab = index) }
        if (index == 1 &&
            transient.value.reviewMode == ReviewTabMode.LEARN &&
            transient.value.learn.phase == LearnPhase.IDLE
        ) {
            startLearnSession()
        }
    }

    fun updateLookupQuery(value: String) {
        transient.update { it.copy(query = value, lookupError = null) }
    }

    fun runLookup(explicitQuery: String? = null) {
        val q = (explicitQuery ?: transient.value.query).trim()
        if (q.isEmpty()) return
        transient.update {
            it.copy(
                query = q,
                isLookupLoading = true,
                lookupError = null,
            )
        }
        viewModelScope.launch {
            repository.lookup(q)
                .onSuccess { res ->
                    transient.update {
                        it.copy(
                            isLookupLoading = false,
                            lookupResult = res,
                            lookupError = null,
                        )
                    }
                }
                .onFailure { err ->
                    transient.update {
                        it.copy(
                            isLookupLoading = false,
                            lookupError = err.message ?: "Tra cứu thất bại.",
                        )
                    }
                }
        }
    }

    fun openHistoryItem(item: LookupResponse) {
        transient.update {
            it.copy(
                query = item.query,
                lookupResult = item,
                lookupError = null,
            )
        }
    }

    fun clearLookupResult() {
        transient.update { it.copy(query = "", lookupResult = null, lookupError = null) }
    }

    fun saveCandidate(candidate: LookupCandidate, sourceQuery: String) {
        viewModelScope.launch {
            repository.saveCandidate(candidate, sourceQuery)
            transient.update {
                it.copy(
                    snackbarMessage = "Đã lưu “${candidate.term}” vào kho FSRS",
                    undoDeletedCardId = null,
                )
            }
        }
    }

    fun playAudio(text: String, accent: Accent, cardId: String? = null, audioUrl: String? = null) {
        viewModelScope.launch {
            repository.playAudio(text, accent, cardId, audioUrl)
        }
    }

    fun playLearnAudio(text: String, audioUrl: String?) {
        val accent = transient.value.learn.accent
        playAudio(text = text, accent = accent, cardId = null, audioUrl = audioUrl)
    }

    fun togglePreferredAccent(accent: Accent) {
        viewModelScope.launch {
            repository.updatePreferredAccent(accent)
        }
    }

    fun setReviewMode(mode: ReviewTabMode) {
        repository.stopAudio()
        transient.update {
            it.copy(
                reviewMode = mode,
                isAnswerRevealed = false,
                applyError = null,
                overrideReviewCardId = if (mode == ReviewTabMode.APPLY) it.overrideReviewCardId else null,
            )
        }
        if (mode == ReviewTabMode.LEARN && transient.value.learn.phase == LearnPhase.IDLE) {
            startLearnSession()
        }
    }

    fun startLearnSession(forceReload: Boolean = false) {
        if (isLearnRequestInFlight) return
        val repo = latestSnapshot ?: return
        val currentPhase = transient.value.learn.phase
        if (!forceReload && (currentPhase == LearnPhase.LOADING || currentPhase == LearnPhase.ACTIVE)) {
            return
        }

        val selection = DailyReviewSelector.select(
            cards = repo.cards,
            reviewedTodayCardIds = repo.reviewedTodayIds,
            dailyCap = repo.settings.dailyCap,
            now = Instant.now(),
        )
        val batch = selection.nextBatch
        if (batch.isEmpty()) {
            transient.update {
                it.copy(
                    learn = LearnSessionUiState(
                        phase = LearnPhase.IDLE,
                        accent = repo.settings.preferredAccent,
                    ),
                )
            }
            return
        }

        isLearnRequestInFlight = true
        val audioEnabled = !transient.value.learn.audioMutedForSession
        val cardById = batch.associateBy { it.card.id }
        transient.update {
            it.copy(
                learn = LearnSessionUiState(
                    phase = LearnPhase.LOADING,
                    accent = repo.settings.preferredAccent,
                    audioMutedForSession = !audioEnabled,
                ),
            )
        }

        viewModelScope.launch {
            repository.generateLearnSession(batch, audioEnabled = audioEnabled)
                .onSuccess { response ->
                    val entries = response.items.mapNotNull { item ->
                        val card = cardById[item.cardId] ?: return@mapNotNull null
                        val effectiveType = if (audioEnabled) {
                            item.exerciseType
                        } else {
                            TypingEvaluator.toMutedExerciseType(item.exerciseType)
                        }
                        LearnQueueEntry(
                            card = card,
                            item = item,
                            effectiveType = effectiveType,
                            isRetry = false,
                        )
                    }
                    if (entries.isEmpty()) {
                        transient.update {
                            it.copy(
                                learn = it.learn.copy(
                                    phase = LearnPhase.OFFLINE_FALLBACK,
                                    errorMessage = "Phiên học trả về trống. Bạn có thể ôn Flashcard cục bộ.",
                                ),
                            )
                        }
                    } else {
                        transient.update {
                            it.copy(
                                learn = LearnSessionUiState(
                                    phase = LearnPhase.ACTIVE,
                                    accent = response.accent,
                                    queue = entries,
                                    currentIndex = 0,
                                    totalInitialCards = entries.size,
                                    audioMutedForSession = !audioEnabled,
                                ),
                            )
                        }
                        autoPlayIfListening(entries.first(), response.accent)
                    }
                }
                .onFailure { err ->
                    transient.update {
                        it.copy(
                            learn = it.learn.copy(
                                phase = LearnPhase.OFFLINE_FALLBACK,
                                errorMessage = err.message
                                    ?: "Chưa kết nối được AI để sinh câu mới. Dùng tạm Flashcard cục bộ nhé.",
                            ),
                        )
                    }
                }
            isLearnRequestInFlight = false
        }
    }

    private fun autoPlayIfListening(entry: LearnQueueEntry, accent: Accent) {
        if (!entry.effectiveType.isListening) return
        val audioText = entry.item.audioText ?: entry.item.sentenceEn
        if (audioText.isBlank()) return
        viewModelScope.launch {
            repository.playAudio(
                text = audioText,
                accent = accent,
                cardId = null,
                audioUrl = entry.item.audioUrl,
            )
        }
    }

    fun selectListenOption(optionId: String) {
        val learn = transient.value.learn
        val entry = learn.currentEntry ?: return
        if (learn.outcome != null || entry.effectiveType != LearnExerciseType.LISTEN_CHOICE) return

        val isCorrect = optionId == entry.item.correctOptionId
        val rating = TypingEvaluator.autoGrade(
            exerciseType = entry.effectiveType,
            isCorrect = isCorrect,
            hintsUsed = learn.hintsUsed,
            neededGrammarRetry = learn.grammarRetryUsed,
        )
        finalizeLearnEntry(
            entry = entry,
            isCorrect = isCorrect,
            rating = rating,
            selectedOptionId = optionId,
        )
    }

    fun updateLearnTypedAnswer(text: String) {
        transient.update {
            it.copy(
                learn = it.learn.copy(
                    typedAnswer = text,
                    grammarRetryPrompt = null,
                ),
            )
        }
    }

    fun requestLearnHint() {
        transient.update {
            val current = it.learn
            if (current.outcome != null) it
            else it.copy(learn = current.copy(hintsUsed = (current.hintsUsed + 1).coerceAtMost(4)))
        }
    }

    fun submitLearnTypedAnswer() {
        val learn = transient.value.learn
        val entry = learn.currentEntry ?: return
        if (learn.outcome != null) return
        val typed = learn.typedAnswer.trim()
        if (typed.isEmpty()) return

        val result = TypingEvaluator.check(
            userInput = typed,
            expectedAnswer = entry.item.expectedAnswer,
            acceptedAnswers = entry.item.acceptedAnswers,
            baseTerm = entry.card.card.term,
        )

        when (result) {
            TypingCheckResult.NeedsInflection -> {
                if (!learn.grammarRetryUsed) {
                    val hint = entry.item.grammarHintVi.ifBlank {
                        "Hãy kiểm tra lại thì, số nhiều hoặc dạng từ trong câu."
                    }
                    transient.update {
                        it.copy(
                            learn = it.learn.copy(
                                grammarRetryUsed = true,
                                grammarRetryPrompt = "Bạn gõ đúng từ gốc rồi! Nhưng cần chia đúng ngữ pháp: $hint",
                            ),
                        )
                    }
                } else {
                    finalizeLearnEntry(
                        entry = entry,
                        isCorrect = false,
                        rating = FsrsScheduler.RATING_AGAIN,
                        userInput = typed,
                    )
                }
            }

            TypingCheckResult.ExactMatch -> {
                val rating = TypingEvaluator.autoGrade(
                    exerciseType = entry.effectiveType,
                    isCorrect = true,
                    hintsUsed = learn.hintsUsed,
                    neededGrammarRetry = learn.grammarRetryUsed,
                )
                finalizeLearnEntry(
                    entry = entry,
                    isCorrect = true,
                    rating = rating,
                    userInput = typed,
                )
            }

            TypingCheckResult.Incorrect -> {
                finalizeLearnEntry(
                    entry = entry,
                    isCorrect = false,
                    rating = FsrsScheduler.RATING_AGAIN,
                    userInput = typed,
                )
            }
        }
    }

    fun giveUpLearnTypedAnswer() {
        val learn = transient.value.learn
        val entry = learn.currentEntry ?: return
        if (learn.outcome != null) return
        finalizeLearnEntry(
            entry = entry,
            isCorrect = false,
            rating = FsrsScheduler.RATING_AGAIN,
            userInput = learn.typedAnswer.trim().ifEmpty { null },
        )
    }

    fun updateLearnApplySentence(text: String) {
        transient.update {
            it.copy(
                learn = it.learn.copy(
                    applySentence = text,
                    applyError = null,
                ),
            )
        }
    }

    fun evaluateLearnApply() {
        val learn = transient.value.learn
        val entry = learn.currentEntry ?: return
        val sentence = learn.applySentence.trim()
        if (sentence.isEmpty() || learn.isEvaluatingApply || learn.outcome != null) return

        transient.update {
            it.copy(learn = it.learn.copy(isEvaluatingApply = true, applyError = null))
        }

        viewModelScope.launch {
            repository.evaluateApply(
                cardId = entry.card.card.id,
                term = entry.card.card.term,
                contextPromptVi = entry.item.contextPromptVi,
                userSentence = sentence,
                register = entry.card.card.register,
                registerLevel = entry.card.card.registerLevel,
                nuanceVi = entry.card.card.nuanceVi,
            )
                .onSuccess { feedback ->
                    val isPass = feedback.score >= 8.0
                    val rating = TypingEvaluator.autoGrade(
                        exerciseType = LearnExerciseType.CONTEXTUAL_APPLY,
                        isCorrect = feedback.score >= 5.0,
                        applyScore = feedback.score,
                        aiRecommendedRating = feedback.recommendedRating,
                    )
                    transient.update { it.copy(learn = it.learn.copy(isEvaluatingApply = false)) }
                    finalizeLearnEntry(
                        entry = entry,
                        isCorrect = isPass || feedback.score >= 5.0,
                        rating = rating,
                        userInput = sentence,
                        applyFeedback = feedback,
                    )
                }
                .onFailure { err ->
                    transient.update {
                        it.copy(
                            learn = it.learn.copy(
                                isEvaluatingApply = false,
                                applyError = err.message ?: "Chấm câu thất bại. Thử lại nhé.",
                            ),
                        )
                    }
                }
        }
    }

    private fun finalizeLearnEntry(
        entry: LearnQueueEntry,
        isCorrect: Boolean,
        rating: Int,
        selectedOptionId: String? = null,
        userInput: String? = null,
        applyFeedback: ApplyEvaluateResponse? = null,
    ) {
        viewModelScope.launch {
            val fsrsMode = when (entry.effectiveType) {
                LearnExerciseType.CONTEXTUAL_APPLY -> "apply"
                LearnExerciseType.LISTEN_CHOICE -> "recall"
                else -> "cloze"
            }

            if (!entry.isRetry) {
                val now = Instant.now()
                val committed = repository.recordReviewOutcome(
                    cardId = entry.card.card.id,
                    mode = fsrsMode,
                    exerciseType = entry.effectiveType.apiValue,
                    rating = rating,
                    source = ReviewSource.LEARN,
                    applyScore = applyFeedback?.score,
                    userSentence = userInput,
                    aiFeedback = applyFeedback,
                    now = now,
                )
                val nextIntervalLabel = FsrsScheduler.formatIntervalVi(
                    Duration.between(now, Instant.parse(committed.updatedState.dueAt)),
                )
                val previews = FsrsScheduler.previewIntervals(committed.preReviewState, now)

                transient.update { current ->
                    val learn = current.learn
                    val updatedQueue = if (rating == FsrsScheduler.RATING_AGAIN) {
                        val retryType = TypingEvaluator.toRetryExerciseType(entry.effectiveType)
                        learn.queue + LearnQueueEntry(
                            card = entry.card.copy(fsrsState = FsrsStateEntity.fromRecord(committed.updatedState)),
                            item = entry.item,
                            effectiveType = retryType,
                            isRetry = true,
                        )
                    } else {
                        learn.queue
                    }
                    val updatedPromoted = if (committed.transition.promoted) {
                        val withoutSame = learn.promotedWords.filterNot { it.cardId == entry.card.card.id }
                        withoutSame + PromotedWordSummary(
                            cardId = entry.card.card.id,
                            term = entry.card.card.term,
                            newStage = committed.transition.newStage,
                        )
                    } else {
                        learn.promotedWords
                    }
                    current.copy(
                        learn = learn.copy(
                            queue = updatedQueue,
                            firstTryCorrectCount = learn.firstTryCorrectCount + if (isCorrect && rating > FsrsScheduler.RATING_AGAIN) 1 else 0,
                            promotedWords = updatedPromoted,
                            grammarRetryPrompt = null,
                            outcome = LearnAnswerOutcome(
                                isCorrect = isCorrect,
                                selectedOptionId = selectedOptionId,
                                userInput = userInput,
                                applyFeedback = applyFeedback,
                                rating = rating,
                                nextIntervalLabel = nextIntervalLabel,
                                intervalPreviews = previews,
                                transition = committed.transition,
                                isRetry = false,
                                committedReview = committed,
                            ),
                        ),
                    )
                }
            } else {
                // Retry turn: never re-score FSRS; re-append if still wrong until solved.
                transient.update { current ->
                    val learn = current.learn
                    val updatedQueue = if (!isCorrect) {
                        learn.queue + entry.copy(
                            effectiveType = LearnExerciseType.GUIDED_CLOZE,
                            isRetry = true,
                        )
                    } else {
                        learn.queue
                    }
                    current.copy(
                        learn = learn.copy(
                            queue = updatedQueue,
                            grammarRetryPrompt = null,
                            outcome = LearnAnswerOutcome(
                                isCorrect = isCorrect,
                                selectedOptionId = selectedOptionId,
                                userInput = userInput,
                                applyFeedback = applyFeedback,
                                rating = rating,
                                nextIntervalLabel = "Đã ghi nhận ở lượt đầu",
                                isRetry = true,
                            ),
                        ),
                    )
                }
            }
        }
    }

    fun muteAudioForLearnSession() {
        repository.stopAudio()
        transient.update { current ->
            val learn = current.learn
            val newQueue = learn.queue.mapIndexed { idx, entry ->
                if (idx >= learn.currentIndex && entry.effectiveType.isListening) {
                    entry.copy(effectiveType = TypingEvaluator.toMutedExerciseType(entry.effectiveType))
                } else {
                    entry
                }
            }
            current.copy(
                learn = learn.copy(
                    audioMutedForSession = true,
                    queue = newQueue,
                    typedAnswer = "",
                    hintsUsed = 0,
                    grammarRetryUsed = false,
                    grammarRetryPrompt = null,
                ),
            )
        }
    }

    fun toggleLearnOverrideExpanded() {
        transient.update { current ->
            val outcome = current.learn.outcome ?: return@update current
            current.copy(
                learn = current.learn.copy(
                    outcome = outcome.copy(isOverrideExpanded = !outcome.isOverrideExpanded),
                ),
            )
        }
    }

    fun overrideLearnRating(newRating: Int) {
        val learn = transient.value.learn
        val outcome = learn.outcome ?: return
        val committed = outcome.committedReview ?: return
        val entry = learn.currentEntry ?: return
        if (newRating == outcome.rating) {
            toggleLearnOverrideExpanded()
            return
        }

        viewModelScope.launch {
            val updated = repository.overrideCommittedReview(
                committed = committed,
                newRating = newRating,
                exerciseType = entry.effectiveType,
                source = ReviewSource.LEARN,
                applyScore = outcome.applyFeedback?.score,
            )
            val reviewedAt = runCatching { Instant.parse(updated.reviewedAtIso) }.getOrDefault(Instant.now())
            val nextIntervalLabel = FsrsScheduler.formatIntervalVi(
                Duration.between(reviewedAt, Instant.parse(updated.updatedState.dueAt)),
            )

            transient.update { current ->
                val curLearn = current.learn
                val cardId = entry.card.card.id
                // Sync trailing retry item when toggling between Again and >= Hard.
                val adjustedQueue = when {
                    newRating == FsrsScheduler.RATING_AGAIN && outcome.rating != FsrsScheduler.RATING_AGAIN -> {
                        val hasPendingRetry = curLearn.queue
                            .drop(curLearn.currentIndex + 1)
                            .any { it.isRetry && it.card.card.id == cardId }
                        if (hasPendingRetry) {
                            curLearn.queue
                        } else {
                            curLearn.queue + LearnQueueEntry(
                                card = entry.card.copy(fsrsState = FsrsStateEntity.fromRecord(updated.updatedState)),
                                item = entry.item,
                                effectiveType = TypingEvaluator.toRetryExerciseType(entry.effectiveType),
                                isRetry = true,
                            )
                        }
                    }

                    newRating > FsrsScheduler.RATING_AGAIN && outcome.rating == FsrsScheduler.RATING_AGAIN -> {
                        curLearn.queue.filterIndexed { idx, item ->
                            idx <= curLearn.currentIndex || !(item.isRetry && item.card.card.id == cardId)
                        }
                    }

                    else -> curLearn.queue
                }

                val updatedPromoted = curLearn.promotedWords
                    .filterNot { it.cardId == cardId }
                    .let { list ->
                        if (updated.transition.promoted) {
                            list + PromotedWordSummary(
                                cardId = cardId,
                                term = entry.card.card.term,
                                newStage = updated.transition.newStage,
                            )
                        } else {
                            list
                        }
                    }

                current.copy(
                    learn = curLearn.copy(
                        queue = adjustedQueue,
                        promotedWords = updatedPromoted,
                        outcome = outcome.copy(
                            rating = newRating,
                            nextIntervalLabel = nextIntervalLabel,
                            transition = updated.transition,
                            committedReview = updated,
                            isOverrideExpanded = false,
                        ),
                    ),
                )
            }
        }
    }

    fun advanceLearnCard() {
        repository.stopAudio()
        val learn = transient.value.learn
        val nextIndex = learn.currentIndex + 1
        if (nextIndex >= learn.queue.size) {
            transient.update {
                it.copy(
                    learn = it.learn.copy(
                        phase = LearnPhase.SUMMARY,
                        outcome = null,
                        typedAnswer = "",
                        hintsUsed = 0,
                        grammarRetryUsed = false,
                        grammarRetryPrompt = null,
                        applySentence = "",
                        applyError = null,
                    ),
                )
            }
            return
        }

        val nextEntry = learn.queue[nextIndex]
        transient.update {
            it.copy(
                learn = it.learn.copy(
                    currentIndex = nextIndex,
                    outcome = null,
                    typedAnswer = "",
                    hintsUsed = 0,
                    grammarRetryUsed = false,
                    grammarRetryPrompt = null,
                    applySentence = "",
                    applyError = null,
                ),
            )
        }
        autoPlayIfListening(nextEntry, learn.accent)
    }

    fun revealAnswer() {
        transient.update { it.copy(isAnswerRevealed = true) }
    }

    fun updateApplySentence(sentence: String) {
        transient.update { it.copy(applySentence = sentence, applyError = null) }
    }

    fun evaluateApply() {
        val card = uiState.value.review.currentCard ?: return
        val sentence = transient.value.applySentence.trim()
        if (sentence.isEmpty()) return

        transient.update { it.copy(isEvaluating = true, applyError = null) }
        viewModelScope.launch {
            repository.evaluateApply(
                cardId = card.card.id,
                term = card.card.term,
                contextPromptVi = card.card.cueVi,
                userSentence = sentence,
                register = card.card.register,
                registerLevel = card.card.registerLevel,
                nuanceVi = card.card.nuanceVi,
            )
                .onSuccess { feedback ->
                    transient.update {
                        it.copy(
                            isEvaluating = false,
                            applyFeedback = feedback,
                            applyError = null,
                        )
                    }
                }
                .onFailure { err ->
                    transient.update {
                        it.copy(
                            isEvaluating = false,
                            applyError = err.message ?: "Chấm câu thất bại.",
                        )
                    }
                }
        }
    }

    fun submitReview(rating: Int) {
        val card = uiState.value.review.currentCard ?: return
        val mode = if (transient.value.reviewMode == ReviewTabMode.APPLY) "apply" else "cloze"
        val sentence = transient.value.applySentence.takeIf { mode == "apply" && it.isNotBlank() }
        val feedback = transient.value.applyFeedback.takeIf { mode == "apply" }

        viewModelScope.launch {
            repository.submitReview(
                cardId = card.card.id,
                mode = mode,
                rating = rating,
                userSentence = sentence,
                aiFeedback = feedback,
            )
            transient.update {
                it.copy(
                    isAnswerRevealed = false,
                    applySentence = "",
                    applyFeedback = null,
                    applyError = null,
                    overrideReviewCardId = null,
                    snackbarMessage = "Đã ghi nhận lượt ôn “${card.card.term}”",
                    undoDeletedCardId = null,
                )
            }
        }
    }

    fun practiceCardInApply(cardId: String) {
        repository.stopAudio()
        transient.update {
            it.copy(
                selectedVaultCardId = null,
                selectedTab = 1,
                reviewMode = ReviewTabMode.APPLY,
                overrideReviewCardId = cardId,
                applySentence = "",
                applyFeedback = null,
                applyError = null,
                isAnswerRevealed = false,
            )
        }
    }

    fun updateVaultQuery(query: String) {
        transient.update { it.copy(vaultQuery = query) }
    }

    fun selectVaultTag(tag: String?) {
        transient.update { it.copy(vaultTag = if (it.vaultTag == tag) null else tag) }
    }

    fun openVaultCard(cardId: String?) {
        transient.update { it.copy(selectedVaultCardId = cardId) }
    }

    fun deleteCard(cardId: String, term: String) {
        viewModelScope.launch {
            repository.deleteCard(cardId)
            transient.update {
                it.copy(
                    selectedVaultCardId = null,
                    snackbarMessage = "Đã xóa “$term”",
                    undoDeletedCardId = cardId,
                )
            }
        }
    }

    fun undoDelete() {
        val id = transient.value.undoDeletedCardId ?: return
        viewModelScope.launch {
            repository.restoreCard(id)
            transient.update {
                it.copy(
                    snackbarMessage = "Đã khôi phục thẻ",
                    undoDeletedCardId = null,
                )
            }
        }
    }

    fun saveApiBaseUrl(url: String) {
        viewModelScope.launch {
            repository.updateApiBaseUrl(url)
            transient.update { it.copy(snackbarMessage = "Đã lưu Backend URL", undoDeletedCardId = null) }
        }
    }

    fun saveToken(token: String) {
        viewModelScope.launch {
            repository.saveToken(token)
            transient.update {
                it.copy(
                    snackbarMessage = if (token.isBlank()) "Đã xóa token" else "Đã mã hóa & lưu token vào Keystore",
                    undoDeletedCardId = null,
                )
            }
        }
    }

    fun checkConnection(overrideUrl: String? = null) {
        transient.update { it.copy(isCheckingHealth = true, healthError = null) }
        viewModelScope.launch {
            repository.checkConnection(overrideUrl)
                .onSuccess { health ->
                    transient.update {
                        it.copy(
                            isCheckingHealth = false,
                            healthResult = health,
                            healthError = null,
                        )
                    }
                }
                .onFailure { err ->
                    transient.update {
                        it.copy(
                            isCheckingHealth = false,
                            healthResult = null,
                            healthError = err.message ?: "Không kết nối được.",
                        )
                    }
                }
        }
    }

    fun syncNow() {
        transient.update { it.copy(isSyncing = true, syncStatusMessage = null) }
        viewModelScope.launch {
            repository.syncNow()
                .onSuccess { summary ->
                    transient.update {
                        it.copy(
                            isSyncing = false,
                            syncStatusMessage = "Đã đồng bộ ↑${summary.pushedCards} thẻ / ↓${summary.pulledCards} thẻ · ↑${summary.pushedLogs} lượt ôn",
                        )
                    }
                }
                .onFailure { err ->
                    transient.update {
                        it.copy(
                            isSyncing = false,
                            syncStatusMessage = err.message ?: "Đồng bộ thất bại.",
                        )
                    }
                }
        }
    }

    fun updateDailyCap(cap: Int) {
        viewModelScope.launch { repository.updateDailyCap(cap) }
    }

    fun updateReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch { repository.updateReminder(enabled, hour, minute) }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.updateThemeMode(mode) }
    }

    fun clearSnackbar() {
        transient.update { it.copy(snackbarMessage = null, undoDeletedCardId = null) }
    }

    override fun onCleared() {
        repository.stopAudio()
        super.onCleared()
    }

    private data class RepoSnapshot(
        val cards: List<CardWithFsrs>,
        val history: List<LookupResponse>,
        val reviewedTodayIds: Set<String>,
        val settings: AppSettings,
        val hasToken: Boolean,
    )

    class Factory(
        private val repository: NuanceRepository,
        private val initialTab: Int = 0,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            NuanceViewModel(repository, initialTab) as T
    }
}
