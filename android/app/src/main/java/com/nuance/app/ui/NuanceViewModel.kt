package com.nuance.app.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nuance.app.data.audio.AudioPlaybackState
import com.nuance.app.data.fsrs.FsrsScheduler
import com.nuance.app.data.learn.DailyReviewSelector
import com.nuance.app.data.learn.DailySelection
import com.nuance.app.data.learn.MasteryTransition
import com.nuance.app.data.learn.ReviewSource
import com.nuance.app.data.learn.TypingCheckResult
import com.nuance.app.data.learn.TypingEvaluator
import com.nuance.app.data.local.AppSettings
import com.nuance.app.data.local.CardWithFsrs
import com.nuance.app.data.local.FsrsStateEntity
import com.nuance.app.data.model.Accent
import com.nuance.app.data.model.ApplyEvaluateResponse
import com.nuance.app.data.model.CardType
import com.nuance.app.data.model.ExtractedFrame
import com.nuance.app.data.model.HealthResponse
import com.nuance.app.data.model.LearnExerciseItem
import com.nuance.app.data.model.LearnExerciseType
import com.nuance.app.data.model.LookupCandidate
import com.nuance.app.data.model.LookupResponse
import com.nuance.app.data.model.MasteryStage
import com.nuance.app.data.model.ThemeMode
import com.nuance.app.data.repository.CommittedReview
import com.nuance.app.data.repository.NuanceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

enum class ReviewTabMode {
    LEARN,
    WRITING,
    FLASHCARD,
    APPLY;

    val isWritingTrack: Boolean get() = this == WRITING
    val isLearnFlow: Boolean get() = this == LEARN || this == WRITING
}

enum class CardTypeFilter(val labelVi: String) {
    ALL("Tất cả"),
    VOCAB("Từ vựng"),
    FRAME("Writing"),
}

@Immutable
data class EditableExtractedFrame(
    val id: String,
    val selected: Boolean = true,
    val frame: ExtractedFrame,
)

@Immutable
data class AddWritingFrameUiState(
    val isOpen: Boolean = false,
    val rawInput: String = "",
    val contextHint: String = "IELTS Writing Task 1",
    val isExtracting: Boolean = false,
    val extractError: String? = null,
    val drafts: List<EditableExtractedFrame> = emptyList(),
)

enum class LearnPhase {
    IDLE,
    LOADING,
    ACTIVE,
    SUMMARY,
    OFFLINE_FALLBACK,
}

@Immutable
data class LearnQueueEntry(
    val card: CardWithFsrs,
    val item: LearnExerciseItem,
    val effectiveType: LearnExerciseType,
    val isRetry: Boolean = false,
)

@Immutable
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
    val usedFramePeek: Boolean = false,
    val isOverrideExpanded: Boolean = false,
    val committedReview: CommittedReview? = null,
)

@Immutable
data class PromotedWordSummary(
    val cardId: String,
    val term: String,
    val newStage: MasteryStage,
)

@Immutable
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
    val frameHintRevealed: Boolean = false,
    val outcome: LearnAnswerOutcome? = null,
    val promotedWords: List<PromotedWordSummary> = emptyList(),
    val errorMessage: String? = null,
    val hasMoreDueAfterBatch: Boolean = false,
    val nextBatchCount: Int = 0,
) {
    val currentEntry: LearnQueueEntry?
        get() = queue.getOrNull(currentIndex)
}

@Immutable
data class ThemeUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isLoaded: Boolean = false,
)

@Immutable
data class SnackbarUiState(
    val message: String? = null,
    val undoDeletedCardId: String? = null,
)

@Immutable
data class LookupUiState(
    val query: String = "",
    val isLoading: Boolean = false,
    val result: LookupResponse? = null,
    val error: String? = null,
    val recentLookups: List<LookupResponse> = emptyList(),
    val savedTerms: Set<String> = emptySet(),
    val preferredAccent: Accent = Accent.US,
)

@Immutable
data class ReviewUiState(
    val mode: ReviewTabMode = ReviewTabMode.LEARN,
    val currentCard: CardWithFsrs? = null,
    val dueCount: Int = 0,
    val vocabDueCount: Int = 0,
    val writingDueCount: Int = 0,
    val writingTotalCount: Int = 0,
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

@Immutable
data class VaultUiState(
    val searchQuery: String = "",
    val selectedTag: String? = null,
    val cardTypeFilter: CardTypeFilter = CardTypeFilter.ALL,
    val availableTags: List<String> = emptyList(),
    val cards: List<CardWithFsrs> = emptyList(),
    val totalCount: Int = 0,
    val dueCount: Int = 0,
    val selectedCard: CardWithFsrs? = null,
)

@Immutable
data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val hasToken: Boolean = false,
    val isCheckingHealth: Boolean = false,
    val healthResult: HealthResponse? = null,
    val healthError: String? = null,
    val isSyncing: Boolean = false,
    val syncStatusMessage: String? = null,
)

@Immutable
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

private data class LookupTransient(
    val query: String = "",
    val isLookupLoading: Boolean = false,
    val lookupResult: LookupResponse? = null,
    val lookupError: String? = null,
)

private data class ReviewTransient(
    val reviewMode: ReviewTabMode = ReviewTabMode.LEARN,
    val isAnswerRevealed: Boolean = false,
    val applySentence: String = "",
    val isEvaluating: Boolean = false,
    val applyFeedback: ApplyEvaluateResponse? = null,
    val applyError: String? = null,
    val overrideReviewCardId: String? = null,
    val learn: LearnSessionUiState = LearnSessionUiState(),
)

private data class VaultTransient(
    val vaultQuery: String = "",
    val vaultTag: String? = null,
    val cardTypeFilter: CardTypeFilter = CardTypeFilter.ALL,
    val selectedVaultCardId: String? = null,
)

private data class SettingsTransient(
    val isCheckingHealth: Boolean = false,
    val healthResult: HealthResponse? = null,
    val healthError: String? = null,
    val isSyncing: Boolean = false,
    val syncStatusMessage: String? = null,
)

private data class DerivedRepoSnapshot(
    val now: Instant,
    val cards: List<CardWithFsrs>,
    val cardsById: Map<String, CardWithFsrs>,
    val reviewedTodayIds: Set<String>,
    val selection: DailySelection,
    val writingSelection: DailySelection,
    val writingTotalCount: Int,
    val savedTerms: Set<String>,
    val allTags: List<String>,
    val history: List<LookupResponse>,
    val settings: AppSettings,
    val hasToken: Boolean,
)

private data class LookupRepoSlice(
    val history: List<LookupResponse>,
    val savedTerms: Set<String>,
    val preferredAccent: Accent,
)

private data class ReviewRepoSlice(
    val now: Instant,
    val cardsById: Map<String, CardWithFsrs>,
    val selection: DailySelection,
    val writingSelection: DailySelection,
    val writingTotalCount: Int,
    val dailyCap: Int,
    val preferredAccent: Accent,
)

private data class ActiveReviewCardData(
    val card: CardWithFsrs?,
    val intervalPreviews: Map<Int, String>,
)

private data class VaultRepoSlice(
    val cards: List<CardWithFsrs>,
    val cardsById: Map<String, CardWithFsrs>,
    val allTags: List<String>,
    val dueCount: Int,
)

private data class SettingsRepoSlice(
    val settings: AppSettings,
    val hasToken: Boolean,
)

class NuanceViewModel(
    private val repository: NuanceRepository,
    initialTab: Int = 0,
    initialWritingTrack: Boolean = false,
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(initialTab.coerceIn(0, 3))
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val lookupTransient = MutableStateFlow(LookupTransient())
    private val reviewTransient = MutableStateFlow(
        ReviewTransient(
            reviewMode = if (initialWritingTrack) ReviewTabMode.WRITING else ReviewTabMode.LEARN,
        ),
    )
    private val vaultTransient = MutableStateFlow(VaultTransient())
    private val settingsTransient = MutableStateFlow(SettingsTransient())

    private val _snackbarState = MutableStateFlow(SnackbarUiState())
    val snackbarState: StateFlow<SnackbarUiState> = _snackbarState.asStateFlow()

    private val _addWritingState = MutableStateFlow(AddWritingFrameUiState())
    val addWritingState: StateFlow<AddWritingFrameUiState> = _addWritingState.asStateFlow()

    val audioState: StateFlow<AudioPlaybackState> = repository.audioState

    private var isLearnRequestInFlight = false
    private var isCommittingLearnOutcome = false
    private var isOverridingLearnRating = false
    private var learnSessionGeneration = 0L
    private var learnLoadJob: Job? = null
    private var autoLearnAttemptedForCurrentVisit = false

    private val derivedRepo: StateFlow<DerivedRepoSnapshot?> = combine(
        repository.cardsWithFsrs,
        repository.recentLookups,
        repository.observeReviewedCardIdsToday(),
        repository.settings,
        repository.hasToken,
    ) { cards, history, reviewedTodayIds, settings, hasToken ->
        val now = Instant.now()
        val cardsById = cards.associateBy { it.card.id }
        val vocabCards = cards.filter { CardType.fromApiValue(it.card.cardType) == CardType.VOCAB }
        val frameCards = cards.filter { CardType.fromApiValue(it.card.cardType) == CardType.FRAME }
        val vocabIds = vocabCards.map { it.card.id }.toSet()
        val frameIds = frameCards.map { it.card.id }.toSet()
        val selection = DailyReviewSelector.select(
            cards = vocabCards,
            reviewedTodayCardIds = reviewedTodayIds.filter { it in vocabIds }.toSet(),
            dailyCap = settings.dailyCap,
            now = now,
        )
        val writingSelection = DailyReviewSelector.select(
            cards = frameCards,
            reviewedTodayCardIds = reviewedTodayIds.filter { it in frameIds }.toSet(),
            dailyCap = settings.dailyCap,
            now = now,
        )
        val savedTerms = cards.map { it.card.term.trim().lowercase() }.toSet()
        val allTags = cards
            .flatMap { it.card.tagsList() }
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
        DerivedRepoSnapshot(
            now = now,
            cards = cards,
            cardsById = cardsById,
            reviewedTodayIds = reviewedTodayIds,
            selection = selection,
            writingSelection = writingSelection,
            writingTotalCount = frameCards.size,
            savedTerms = savedTerms,
            allTags = allTags,
            history = history,
            settings = settings,
            hasToken = hasToken,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    val themeState: StateFlow<ThemeUiState> = derivedRepo
        .map { repo ->
            if (repo == null) {
                ThemeUiState()
            } else {
                ThemeUiState(themeMode = repo.settings.themeMode, isLoaded = true)
            }
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ThemeUiState(),
        )

    val dueCount: StateFlow<Int> = derivedRepo
        .map {
            (it?.selection?.dueCardsForToday?.size ?: 0) +
                (it?.writingSelection?.dueCardsForToday?.size ?: 0)
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0,
        )

    val preferredAccent: StateFlow<Accent> = derivedRepo
        .map { it?.settings?.preferredAccent ?: Accent.US }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = Accent.US,
        )

    private val lookupRepoSlice = derivedRepo
        .map { repo ->
            if (repo == null) {
                null
            } else {
                LookupRepoSlice(
                    history = repo.history,
                    savedTerms = repo.savedTerms,
                    preferredAccent = repo.settings.preferredAccent,
                )
            }
        }
        .distinctUntilChanged()

    val lookupState: StateFlow<LookupUiState> = combine(
        lookupRepoSlice,
        lookupTransient,
    ) { repo, ui ->
        LookupUiState(
            query = ui.query,
            isLoading = ui.isLookupLoading,
            result = ui.lookupResult,
            error = ui.lookupError,
            recentLookups = repo?.history.orEmpty(),
            savedTerms = repo?.savedTerms.orEmpty(),
            preferredAccent = repo?.preferredAccent ?: Accent.US,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LookupUiState(),
    )

    private val reviewRepoSlice = derivedRepo
        .map { repo ->
            if (repo == null) {
                null
            } else {
                ReviewRepoSlice(
                    now = repo.now,
                    cardsById = repo.cardsById,
                    selection = repo.selection,
                    writingSelection = repo.writingSelection,
                    writingTotalCount = repo.writingTotalCount,
                    dailyCap = repo.settings.dailyCap,
                    preferredAccent = repo.settings.preferredAccent,
                )
            }
        }
        .distinctUntilChanged()

    private val activeReviewCardFlow = combine(
        reviewRepoSlice,
        reviewTransient.map { it.overrideReviewCardId }.distinctUntilChanged(),
    ) { repo, overrideCardId ->
        val activeCard = when {
            repo == null -> null
            overrideCardId != null -> repo.cardsById[overrideCardId]
            else -> repo.selection.dueCardsForToday.firstOrNull()
        }
        activeCard to repo?.now
    }
        .distinctUntilChanged()
        .map { (activeCard, now) ->
            val previews = activeCard?.let { card ->
                val effectiveNow = now ?: Instant.now()
                val stateRecord = card.fsrsState?.toRecord() ?: FsrsScheduler.newState(card.card.id, effectiveNow)
                FsrsScheduler.previewIntervals(stateRecord, effectiveNow)
            }.orEmpty()
            ActiveReviewCardData(card = activeCard, intervalPreviews = previews)
        }
        .flowOn(Dispatchers.Default)

    val reviewState: StateFlow<ReviewUiState> = combine(
        reviewRepoSlice,
        activeReviewCardFlow,
        reviewTransient,
    ) { repo, activeData, ui ->
        val activeSelection = if (ui.reviewMode.isWritingTrack) repo?.writingSelection else repo?.selection
        val learnWithDueState = ui.learn.copy(
            hasMoreDueAfterBatch = activeSelection?.dueCardsForToday?.isNotEmpty() == true,
            nextBatchCount = activeSelection?.nextBatch?.size ?: 0,
        )
        ReviewUiState(
            mode = ui.reviewMode,
            currentCard = activeData.card,
            dueCount = activeSelection?.dueCardsForToday?.size ?: 0,
            vocabDueCount = repo?.selection?.dueCardsForToday?.size ?: 0,
            writingDueCount = repo?.writingSelection?.dueCardsForToday?.size ?: 0,
            writingTotalCount = repo?.writingTotalCount ?: 0,
            reviewedToday = activeSelection?.reviewedTodayCount ?: 0,
            dailyCap = repo?.dailyCap ?: 15,
            isAnswerRevealed = ui.isAnswerRevealed,
            intervalPreviews = activeData.intervalPreviews,
            applySentence = ui.applySentence,
            isEvaluating = ui.isEvaluating,
            applyFeedback = ui.applyFeedback,
            applyError = ui.applyError,
            overrideCardId = ui.overrideReviewCardId,
            learn = learnWithDueState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReviewUiState(),
    )

    private val vaultRepoSlice = derivedRepo
        .map { repo ->
            if (repo == null) {
                null
            } else {
                VaultRepoSlice(
                    cards = repo.cards,
                    cardsById = repo.cardsById,
                    allTags = repo.allTags,
                    dueCount = repo.selection.totalDueCount + repo.writingSelection.totalDueCount,
                )
            }
        }
        .distinctUntilChanged()

    val vaultState: StateFlow<VaultUiState> = combine(
        vaultRepoSlice,
        vaultTransient,
    ) { repo, ui ->
        if (repo == null) {
            VaultUiState(
                searchQuery = ui.vaultQuery,
                selectedTag = ui.vaultTag,
                cardTypeFilter = ui.cardTypeFilter,
            )
        } else {
            val q = ui.vaultQuery.trim().lowercase()
            val selectedTag = ui.vaultTag
            val typeFilter = ui.cardTypeFilter
            val filteredCards = if (selectedTag == null && q.isEmpty() && typeFilter == CardTypeFilter.ALL) {
                repo.cards
            } else {
                repo.cards.filter { item ->
                    val cardType = CardType.fromApiValue(item.card.cardType)
                    val matchesType = when (typeFilter) {
                        CardTypeFilter.ALL -> true
                        CardTypeFilter.VOCAB -> cardType == CardType.VOCAB
                        CardTypeFilter.FRAME -> cardType == CardType.FRAME
                    }
                    val matchesTag = selectedTag == null || item.card.tagsList().any {
                        it.trim().removePrefix("#").equals(selectedTag, ignoreCase = true)
                    }
                    val matchesQuery = q.isEmpty() ||
                        item.card.term.lowercase().contains(q) ||
                        item.card.cueVi.lowercase().contains(q) ||
                        item.card.nuanceVi.lowercase().contains(q) ||
                        item.card.exampleEn.lowercase().contains(q) ||
                        item.card.exampleVi.lowercase().contains(q)
                    matchesType && matchesTag && matchesQuery
                }
            }
            val selectedCard = ui.selectedVaultCardId?.let { repo.cardsById[it] }
            VaultUiState(
                searchQuery = ui.vaultQuery,
                selectedTag = selectedTag,
                cardTypeFilter = typeFilter,
                availableTags = repo.allTags,
                cards = filteredCards,
                totalCount = repo.cards.size,
                dueCount = repo.dueCount,
                selectedCard = selectedCard,
            )
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = VaultUiState(),
        )

    private val settingsRepoSlice = derivedRepo
        .map { repo ->
            if (repo == null) {
                null
            } else {
                SettingsRepoSlice(
                    settings = repo.settings,
                    hasToken = repo.hasToken,
                )
            }
        }
        .distinctUntilChanged()

    val settingsState: StateFlow<SettingsUiState> = combine(
        settingsRepoSlice,
        settingsTransient,
    ) { repo, ui ->
        SettingsUiState(
            settings = repo?.settings ?: AppSettings(),
            hasToken = repo?.hasToken ?: false,
            isCheckingHealth = ui.isCheckingHealth,
            healthResult = ui.healthResult,
            healthError = ui.healthError,
            isSyncing = ui.isSyncing,
            syncStatusMessage = ui.syncStatusMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    init {
        viewModelScope.launch {
            // Reuse the shared derivedRepo StateFlow so Room/DataStore observers are not duplicated.
            derivedRepo.filterNotNull().collect { repo ->
                val ui = reviewTransient.value
                val activeSelection = if (ui.reviewMode.isWritingTrack) repo.writingSelection else repo.selection
                if (_selectedTab.value == 1 &&
                    ui.reviewMode.isLearnFlow &&
                    ui.learn.phase == LearnPhase.IDLE &&
                    !autoLearnAttemptedForCurrentVisit &&
                    activeSelection.nextBatch.isNotEmpty()
                ) {
                    autoLearnAttemptedForCurrentVisit = true
                    startLearnSession()
                }
            }
        }
    }

    fun selectTab(index: Int) {
        val clamped = index.coerceIn(0, 3)
        val prevTab = _selectedTab.value
        if (prevTab == 1 && clamped != 1) {
            repository.stopAudio()
            autoLearnAttemptedForCurrentVisit = false
        }
        if (prevTab != clamped) {
            _selectedTab.value = clamped
        }
        if (clamped == 1 && reviewTransient.value.reviewMode.isLearnFlow) {
            val phase = reviewTransient.value.learn.phase
            val isWriting = reviewTransient.value.reviewMode.isWritingTrack
            val nextBatch = if (isWriting) {
                derivedRepo.value?.writingSelection?.nextBatch
            } else {
                derivedRepo.value?.selection?.nextBatch
            }
            if (phase == LearnPhase.IDLE) {
                startLearnSession()
            } else if (phase == LearnPhase.SUMMARY && nextBatch?.isNotEmpty() == true) {
                startLearnSession(forceReload = true)
            }
        }
    }

    fun updateLookupQuery(value: String) {
        lookupTransient.update { it.copy(query = value, lookupError = null) }
    }

    fun runLookup(explicitQuery: String? = null) {
        val q = (explicitQuery ?: lookupTransient.value.query).trim()
        if (q.isEmpty()) return
        lookupTransient.update {
            it.copy(
                query = q,
                isLookupLoading = true,
                lookupError = null,
            )
        }
        viewModelScope.launch {
            repository.lookup(q)
                .onSuccess { res ->
                    lookupTransient.update {
                        it.copy(
                            isLookupLoading = false,
                            lookupResult = res,
                            lookupError = null,
                        )
                    }
                }
                .onFailure { err ->
                    lookupTransient.update {
                        it.copy(
                            isLookupLoading = false,
                            lookupError = err.message ?: "Tra cứu thất bại.",
                        )
                    }
                }
        }
    }

    fun openHistoryItem(item: LookupResponse) {
        lookupTransient.update {
            it.copy(
                query = item.query,
                lookupResult = item,
                lookupError = null,
            )
        }
    }

    fun clearLookupResult() {
        lookupTransient.update { it.copy(query = "", lookupResult = null, lookupError = null) }
    }

    fun saveCandidate(candidate: LookupCandidate, sourceQuery: String) {
        viewModelScope.launch {
            repository.saveCandidate(candidate, sourceQuery)
            _snackbarState.value = SnackbarUiState(
                message = "Đã lưu “${candidate.term}” vào kho FSRS",
                undoDeletedCardId = null,
            )
        }
    }

    fun playAudio(text: String, accent: Accent, cardId: String? = null, audioUrl: String? = null) {
        viewModelScope.launch {
            repository.playAudio(text, accent, cardId, audioUrl)
        }
    }

    fun playLearnAudio(text: String, audioUrl: String?) {
        val accent = reviewTransient.value.learn.accent
        playAudio(text = text, accent = accent, cardId = null, audioUrl = audioUrl)
    }

    fun togglePreferredAccent(accent: Accent) {
        viewModelScope.launch {
            repository.updatePreferredAccent(accent)
        }
    }

    fun setReviewMode(mode: ReviewTabMode) {
        if (reviewTransient.value.reviewMode == mode) return
        repository.stopAudio()
        val prevMode = reviewTransient.value.reviewMode
        val switchedTrack = prevMode.isWritingTrack != mode.isWritingTrack
        val cancelingLoad = (!mode.isLearnFlow || switchedTrack) &&
            reviewTransient.value.learn.phase == LearnPhase.LOADING
        if (cancelingLoad || switchedTrack) {
            learnSessionGeneration += 1
            learnLoadJob?.cancel()
            learnLoadJob = null
            isLearnRequestInFlight = false
            isCommittingLearnOutcome = false
        }
        if (switchedTrack) {
            autoLearnAttemptedForCurrentVisit = false
        }
        reviewTransient.update {
            val nextLearn = when {
                switchedTrack -> LearnSessionUiState(
                    phase = LearnPhase.IDLE,
                    accent = it.learn.accent,
                    audioMutedForSession = it.learn.audioMutedForSession,
                )
                cancelingLoad && it.learn.phase == LearnPhase.LOADING -> it.learn.copy(phase = LearnPhase.IDLE)
                else -> it.learn
            }
            it.copy(
                reviewMode = mode,
                isAnswerRevealed = false,
                applyError = null,
                overrideReviewCardId = if (mode == ReviewTabMode.APPLY) it.overrideReviewCardId else null,
                learn = nextLearn,
            )
        }
        if (mode.isLearnFlow && reviewTransient.value.learn.phase == LearnPhase.IDLE) {
            startLearnSession()
        }
    }

    fun revealBlindFrameHint() {
        reviewTransient.update {
            if (it.learn.outcome != null) it
            else it.copy(learn = it.learn.copy(frameHintRevealed = true))
        }
    }

    fun startLearnSession(forceReload: Boolean = false, practiceAllFrames: Boolean = false) {
        if (isLearnRequestInFlight) return
        val repo = derivedRepo.value ?: return
        val currentPhase = reviewTransient.value.learn.phase
        if (!forceReload && (currentPhase == LearnPhase.LOADING || currentPhase == LearnPhase.ACTIVE)) {
            return
        }

        val isWriting = reviewTransient.value.reviewMode.isWritingTrack
        val batch: List<CardWithFsrs> = if (isWriting) {
            val trackCards = repo.cards.filter { CardType.fromApiValue(it.card.cardType) == CardType.FRAME }
            val trackIds = trackCards.map { it.card.id }.toSet()
            val dueSelection = DailyReviewSelector.select(
                cards = trackCards,
                reviewedTodayCardIds = repo.reviewedTodayIds.filter { it in trackIds }.toSet(),
                dailyCap = repo.settings.dailyCap,
                now = Instant.now(),
            )
            if (dueSelection.nextBatch.isNotEmpty() || !practiceAllFrames) {
                dueSelection.nextBatch
            } else {
                trackCards
                    .sortedBy { it.fsrsState?.dueAt ?: "" }
                    .take(DailyReviewSelector.LEARN_BATCH_SIZE)
            }
        } else {
            val trackCards = repo.cards.filter { CardType.fromApiValue(it.card.cardType) == CardType.VOCAB }
            val trackIds = trackCards.map { it.card.id }.toSet()
            DailyReviewSelector.select(
                cards = trackCards,
                reviewedTodayCardIds = repo.reviewedTodayIds.filter { it in trackIds }.toSet(),
                dailyCap = repo.settings.dailyCap,
                now = Instant.now(),
            ).nextBatch
        }

        if (batch.isEmpty()) {
            reviewTransient.update {
                it.copy(
                    learn = LearnSessionUiState(
                        phase = LearnPhase.IDLE,
                        accent = repo.settings.preferredAccent,
                        audioMutedForSession = it.learn.audioMutedForSession,
                    ),
                )
            }
            return
        }

        val requestGen = ++learnSessionGeneration
        isCommittingLearnOutcome = false
        isLearnRequestInFlight = true
        val audioEnabled = if (isWriting) false else !reviewTransient.value.learn.audioMutedForSession
        val cardById = batch.associateBy { it.card.id }
        reviewTransient.update {
            it.copy(
                learn = LearnSessionUiState(
                    phase = LearnPhase.LOADING,
                    accent = repo.settings.preferredAccent,
                    audioMutedForSession = if (isWriting) it.learn.audioMutedForSession else !audioEnabled,
                ),
            )
        }

        learnLoadJob = viewModelScope.launch {
            try {
                repository.generateLearnSession(batch, audioEnabled = audioEnabled)
                    .onSuccess { response ->
                        if (learnSessionGeneration != requestGen) return@onSuccess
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
                            reviewTransient.update {
                                it.copy(
                                    learn = it.learn.copy(
                                        phase = LearnPhase.OFFLINE_FALLBACK,
                                        errorMessage = "Phiên học trả về trống. Bạn có thể ôn Flashcard cục bộ.",
                                    ),
                                )
                            }
                        } else {
                            reviewTransient.update {
                                it.copy(
                                    learn = LearnSessionUiState(
                                        phase = LearnPhase.ACTIVE,
                                        accent = response.accent,
                                        queue = entries,
                                        currentIndex = 0,
                                        totalInitialCards = entries.size,
                                        audioMutedForSession = if (isWriting) it.learn.audioMutedForSession else !audioEnabled,
                                    ),
                                )
                            }
                            if (_selectedTab.value == 1 &&
                                reviewTransient.value.reviewMode == ReviewTabMode.LEARN &&
                                !reviewTransient.value.learn.audioMutedForSession
                            ) {
                                autoPlayIfListening(entries.first(), response.accent)
                            }
                        }
                    }
                    .onFailure { err ->
                        if (learnSessionGeneration != requestGen) return@onFailure
                        reviewTransient.update {
                            it.copy(
                                learn = it.learn.copy(
                                    phase = LearnPhase.OFFLINE_FALLBACK,
                                    errorMessage = err.message
                                        ?: "Chưa kết nối được AI để sinh câu mới. Dùng tạm Flashcard cục bộ nhé.",
                                ),
                            )
                        }
                    }
            } finally {
                if (learnSessionGeneration == requestGen) {
                    isLearnRequestInFlight = false
                    learnLoadJob = null
                }
            }
        }
    }

    private fun autoPlayIfListening(entry: LearnQueueEntry, accent: Accent) {
        if (!entry.effectiveType.isListening || reviewTransient.value.learn.audioMutedForSession) return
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
        val learn = reviewTransient.value.learn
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
        reviewTransient.update {
            it.copy(
                learn = it.learn.copy(
                    typedAnswer = text,
                    grammarRetryPrompt = null,
                ),
            )
        }
    }

    fun requestLearnHint() {
        reviewTransient.update {
            val current = it.learn
            if (current.outcome != null) it
            else it.copy(learn = current.copy(hintsUsed = (current.hintsUsed + 1).coerceAtMost(4)))
        }
    }

    fun submitLearnTypedAnswer() {
        val learn = reviewTransient.value.learn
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
                    reviewTransient.update {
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
        val learn = reviewTransient.value.learn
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
        reviewTransient.update {
            it.copy(
                learn = it.learn.copy(
                    applySentence = text,
                    applyError = null,
                ),
            )
        }
    }

    fun evaluateLearnApply() {
        val learn = reviewTransient.value.learn
        val entry = learn.currentEntry ?: return
        val sentence = learn.applySentence.trim()
        if (sentence.isEmpty() || learn.isEvaluatingApply || learn.outcome != null) return

        val sessionGen = learnSessionGeneration
        val entryIndex = learn.currentIndex
        val usedFramePeek = learn.frameHintRevealed && entry.effectiveType == LearnExerciseType.BLIND_FRAME_APPLY
        reviewTransient.update {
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
                cardType = CardType.fromApiValue(entry.card.card.cardType),
                exerciseType = entry.effectiveType,
            )
                .onSuccess { feedback ->
                    if (learnSessionGeneration != sessionGen ||
                        reviewTransient.value.learn.currentIndex != entryIndex
                    ) {
                        return@onSuccess
                    }
                    val rating = TypingEvaluator.autoGrade(
                        exerciseType = entry.effectiveType,
                        isCorrect = feedback.score >= 5.0,
                        applyScore = feedback.score,
                        aiRecommendedRating = feedback.recommendedRating,
                        usedFramePeek = usedFramePeek,
                    )
                    reviewTransient.update { it.copy(learn = it.learn.copy(isEvaluatingApply = false)) }
                    finalizeLearnEntry(
                        entry = entry,
                        isCorrect = rating > FsrsScheduler.RATING_AGAIN,
                        rating = rating,
                        userInput = sentence,
                        applyFeedback = feedback,
                    )
                }
                .onFailure { err ->
                    if (learnSessionGeneration != sessionGen ||
                        reviewTransient.value.learn.currentIndex != entryIndex
                    ) {
                        return@onFailure
                    }
                    reviewTransient.update {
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
        val currentLearn = reviewTransient.value.learn
        if (isCommittingLearnOutcome ||
            currentLearn.outcome != null ||
            currentLearn.currentEntry !== entry
        ) {
            return
        }

        isCommittingLearnOutcome = true
        val sessionGen = learnSessionGeneration
        val entryIndex = currentLearn.currentIndex

        viewModelScope.launch {
            try {
                val fsrsMode = when (entry.effectiveType) {
                    LearnExerciseType.CONTEXTUAL_APPLY,
                    LearnExerciseType.GUIDED_FRAME_APPLY,
                    LearnExerciseType.BLIND_FRAME_APPLY,
                    -> "apply"
                    LearnExerciseType.LISTEN_CHOICE -> "recall"
                    else -> "cloze"
                }
                val usedFramePeek = currentLearn.frameHintRevealed &&
                    entry.effectiveType == LearnExerciseType.BLIND_FRAME_APPLY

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
                    if (learnSessionGeneration != sessionGen ||
                        reviewTransient.value.learn.currentIndex != entryIndex
                    ) {
                        return@launch
                    }

                    val nextIntervalLabel = FsrsScheduler.formatIntervalVi(
                        Duration.between(now, Instant.parse(committed.updatedState.dueAt)),
                    )
                    val previews = FsrsScheduler.previewIntervals(committed.preReviewState, now)

                    reviewTransient.update { current ->
                        val learn = current.learn
                        if (learn.currentIndex != entryIndex || learn.outcome != null) {
                            return@update current
                        }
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
                                    usedFramePeek = usedFramePeek,
                                    committedReview = committed,
                                ),
                            ),
                        )
                    }
                } else {
                    // Retry turn: never re-score FSRS; re-append if still wrong until solved.
                    reviewTransient.update { current ->
                        val learn = current.learn
                        if (learn.currentIndex != entryIndex || learn.outcome != null) {
                            return@update current
                        }
                        val updatedQueue = if (!isCorrect) {
                            learn.queue + entry.copy(
                                effectiveType = if (CardType.fromApiValue(entry.card.card.cardType) == CardType.FRAME) {
                                    LearnExerciseType.FRAME_CLOZE
                                } else {
                                    LearnExerciseType.GUIDED_CLOZE
                                },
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
                                    usedFramePeek = usedFramePeek,
                                ),
                            ),
                        )
                    }
                }
            } finally {
                isCommittingLearnOutcome = false
            }
        }
    }

    fun muteAudioForLearnSession() {
        repository.stopAudio()
        reviewTransient.update { current ->
            val learn = current.learn
            val shouldResetCurrent = learn.outcome == null &&
                learn.currentEntry?.effectiveType?.isListening == true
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
                    typedAnswer = if (shouldResetCurrent) "" else learn.typedAnswer,
                    hintsUsed = if (shouldResetCurrent) 0 else learn.hintsUsed,
                    grammarRetryUsed = if (shouldResetCurrent) false else learn.grammarRetryUsed,
                    grammarRetryPrompt = if (shouldResetCurrent) null else learn.grammarRetryPrompt,
                ),
            )
        }
    }

    fun unmuteAudioForLearnSession() {
        var restoredCurrentEntry: LearnQueueEntry? = null
        var accent = Accent.US
        reviewTransient.update { current ->
            val learn = current.learn
            accent = learn.accent
            val newQueue = learn.queue.mapIndexed { idx, entry ->
                val canRestoreCurrent = idx == learn.currentIndex && learn.outcome == null
                val shouldRestore = (idx > learn.currentIndex || canRestoreCurrent) &&
                    !entry.isRetry &&
                    entry.item.exerciseType.isListening
                if (shouldRestore && entry.effectiveType != entry.item.exerciseType) {
                    val restored = entry.copy(effectiveType = entry.item.exerciseType)
                    if (idx == learn.currentIndex) {
                        restoredCurrentEntry = restored
                    }
                    restored
                } else {
                    entry
                }
            }
            val resetCurrentInput = restoredCurrentEntry != null
            current.copy(
                learn = learn.copy(
                    audioMutedForSession = false,
                    queue = newQueue,
                    typedAnswer = if (resetCurrentInput) "" else learn.typedAnswer,
                    hintsUsed = if (resetCurrentInput) 0 else learn.hintsUsed,
                    grammarRetryUsed = if (resetCurrentInput) false else learn.grammarRetryUsed,
                    grammarRetryPrompt = if (resetCurrentInput) null else learn.grammarRetryPrompt,
                ),
            )
        }
        restoredCurrentEntry?.let { entry ->
            if (_selectedTab.value == 1 && reviewTransient.value.reviewMode == ReviewTabMode.LEARN) {
                autoPlayIfListening(entry, accent)
            }
        }
    }

    fun toggleLearnOverrideExpanded() {
        reviewTransient.update { current ->
            val outcome = current.learn.outcome ?: return@update current
            current.copy(
                learn = current.learn.copy(
                    outcome = outcome.copy(isOverrideExpanded = !outcome.isOverrideExpanded),
                ),
            )
        }
    }

    fun overrideLearnRating(newRating: Int) {
        if (isOverridingLearnRating) return
        val learn = reviewTransient.value.learn
        val outcome = learn.outcome ?: return
        val committed = outcome.committedReview ?: return
        val entry = learn.currentEntry ?: return
        if (newRating == outcome.rating) {
            toggleLearnOverrideExpanded()
            return
        }

        isOverridingLearnRating = true
        val sessionGen = learnSessionGeneration
        val entryIndex = learn.currentIndex

        viewModelScope.launch {
            try {
                val updated = repository.overrideCommittedReview(
                    committed = committed,
                    newRating = newRating,
                    exerciseType = entry.effectiveType,
                    source = ReviewSource.LEARN,
                    applyScore = outcome.applyFeedback?.score,
                )
                if (learnSessionGeneration != sessionGen ||
                    reviewTransient.value.learn.currentIndex != entryIndex
                ) {
                    return@launch
                }

                val reviewedAt = runCatching { Instant.parse(updated.reviewedAtIso) }.getOrDefault(Instant.now())
                val nextIntervalLabel = FsrsScheduler.formatIntervalVi(
                    Duration.between(reviewedAt, Instant.parse(updated.updatedState.dueAt)),
                )

                reviewTransient.update { current ->
                    val curLearn = current.learn
                    val curOutcome = curLearn.outcome ?: return@update current
                    if (learnSessionGeneration != sessionGen ||
                        curLearn.currentIndex != entryIndex ||
                        curOutcome.committedReview?.logId != committed.logId
                    ) {
                        return@update current
                    }

                    val cardId = entry.card.card.id
                    // Sync trailing retry item when toggling between Again and >= Hard.
                    val adjustedQueue = when {
                        newRating == FsrsScheduler.RATING_AGAIN && curOutcome.rating != FsrsScheduler.RATING_AGAIN -> {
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

                        newRating > FsrsScheduler.RATING_AGAIN && curOutcome.rating == FsrsScheduler.RATING_AGAIN -> {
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
                            outcome = curOutcome.copy(
                                rating = newRating,
                                nextIntervalLabel = nextIntervalLabel,
                                transition = updated.transition,
                                committedReview = updated,
                                isOverrideExpanded = false,
                            ),
                        ),
                    )
                }
            } finally {
                isOverridingLearnRating = false
            }
        }
    }

    fun advanceLearnCard() {
        repository.stopAudio()
        val learn = reviewTransient.value.learn
        val nextIndex = learn.currentIndex + 1
        if (nextIndex >= learn.queue.size) {
            reviewTransient.update {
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
                        frameHintRevealed = false,
                    ),
                )
            }
            return
        }

        val nextEntry = learn.queue[nextIndex]
        reviewTransient.update {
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
                    frameHintRevealed = false,
                ),
            )
        }
        autoPlayIfListening(nextEntry, learn.accent)
    }

    fun revealAnswer() {
        reviewTransient.update { it.copy(isAnswerRevealed = true) }
    }

    fun updateApplySentence(sentence: String) {
        reviewTransient.update { it.copy(applySentence = sentence, applyError = null) }
    }

    fun evaluateApply() {
        val card = reviewState.value.currentCard ?: return
        val sentence = reviewTransient.value.applySentence.trim()
        if (sentence.isEmpty()) return

        reviewTransient.update { it.copy(isEvaluating = true, applyError = null) }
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
                    reviewTransient.update {
                        it.copy(
                            isEvaluating = false,
                            applyFeedback = feedback,
                            applyError = null,
                        )
                    }
                }
                .onFailure { err ->
                    reviewTransient.update {
                        it.copy(
                            isEvaluating = false,
                            applyError = err.message ?: "Chấm câu thất bại.",
                        )
                    }
                }
        }
    }

    fun submitReview(rating: Int) {
        val card = reviewState.value.currentCard ?: return
        val currentReview = reviewTransient.value
        val mode = if (currentReview.reviewMode == ReviewTabMode.APPLY) "apply" else "cloze"
        val sentence = currentReview.applySentence.takeIf { mode == "apply" && it.isNotBlank() }
        val feedback = currentReview.applyFeedback.takeIf { mode == "apply" }

        viewModelScope.launch {
            repository.submitReview(
                cardId = card.card.id,
                mode = mode,
                rating = rating,
                userSentence = sentence,
                aiFeedback = feedback,
            )
            reviewTransient.update {
                it.copy(
                    isAnswerRevealed = false,
                    applySentence = "",
                    applyFeedback = null,
                    applyError = null,
                    overrideReviewCardId = null,
                )
            }
            _snackbarState.value = SnackbarUiState(
                message = "Đã ghi nhận lượt ôn “${card.card.term}”",
                undoDeletedCardId = null,
            )
        }
    }

    fun practiceCardInApply(cardId: String) {
        repository.stopAudio()
        vaultTransient.update { it.copy(selectedVaultCardId = null) }
        reviewTransient.update {
            it.copy(
                reviewMode = ReviewTabMode.APPLY,
                overrideReviewCardId = cardId,
                applySentence = "",
                applyFeedback = null,
                applyError = null,
                isAnswerRevealed = false,
            )
        }
        _selectedTab.value = 1
    }

    fun updateVaultQuery(query: String) {
        vaultTransient.update { it.copy(vaultQuery = query) }
    }

    fun selectVaultTag(tag: String?) {
        vaultTransient.update { it.copy(vaultTag = if (it.vaultTag == tag) null else tag) }
    }

    fun selectVaultCardType(filter: CardTypeFilter) {
        vaultTransient.update { it.copy(cardTypeFilter = filter) }
    }

    fun openAddWritingSheet() {
        _addWritingState.update { it.copy(isOpen = true, extractError = null) }
    }

    fun closeAddWritingSheet() {
        _addWritingState.update { it.copy(isOpen = false) }
    }

    fun updateAddWritingInput(text: String) {
        _addWritingState.update { it.copy(rawInput = text, extractError = null) }
    }

    fun updateAddWritingContextHint(text: String) {
        _addWritingState.update { it.copy(contextHint = text) }
    }

    fun extractWritingFrames() {
        val state = _addWritingState.value
        val input = state.rawInput.trim()
        if (input.isEmpty() || state.isExtracting) return
        _addWritingState.update { it.copy(isExtracting = true, extractError = null) }
        viewModelScope.launch {
            repository.extractFrames(input, state.contextHint)
                .onSuccess { response ->
                    val drafts = response.frames.mapIndexed { idx, frame ->
                        EditableExtractedFrame(
                            id = "${System.currentTimeMillis()}-$idx",
                            selected = true,
                            frame = frame,
                        )
                    }
                    _addWritingState.update {
                        it.copy(isExtracting = false, drafts = drafts, extractError = null)
                    }
                }
                .onFailure { err ->
                    _addWritingState.update {
                        it.copy(
                            isExtracting = false,
                            extractError = err.message ?: "Chưa tách được khung câu. Thử lại hoặc nhập tay nhé.",
                        )
                    }
                }
        }
    }

    fun toggleExtractedFrameSelection(id: String) {
        _addWritingState.update { cur ->
            cur.copy(
                drafts = cur.drafts.map { item ->
                    if (item.id == id) item.copy(selected = !item.selected) else item
                },
            )
        }
    }

    fun updateExtractedFrame(id: String, updater: (ExtractedFrame) -> ExtractedFrame) {
        _addWritingState.update { cur ->
            cur.copy(
                drafts = cur.drafts.map { item ->
                    if (item.id == id) item.copy(frame = updater(item.frame)) else item
                },
            )
        }
    }

    fun saveSelectedWritingFrames() {
        val state = _addWritingState.value
        val frames = state.drafts
            .filter { it.selected && it.frame.frame.isNotBlank() }
            .map { it.frame }
        if (frames.isEmpty()) return
        viewModelScope.launch {
            val saved = repository.saveFrames(frames, sourceQuery = state.rawInput)
            _addWritingState.value = AddWritingFrameUiState(isOpen = false)
            _snackbarState.value = SnackbarUiState(
                message = "Đã lưu ${saved.size} khung câu Writing",
                undoDeletedCardId = null,
            )
        }
    }

    fun saveManualWritingFrame(frame: ExtractedFrame) {
        if (frame.frame.isBlank() || frame.functionVi.isBlank()) return
        viewModelScope.launch {
            repository.saveFrames(listOf(frame), sourceQuery = null)
            _addWritingState.value = AddWritingFrameUiState(isOpen = false)
            _snackbarState.value = SnackbarUiState(
                message = "Đã lưu khung câu Writing",
                undoDeletedCardId = null,
            )
        }
    }

    fun openVaultCard(cardId: String?) {
        vaultTransient.update { it.copy(selectedVaultCardId = cardId) }
    }

    fun deleteCard(cardId: String, term: String) {
        viewModelScope.launch {
            repository.deleteCard(cardId)
            vaultTransient.update { it.copy(selectedVaultCardId = null) }
            _snackbarState.value = SnackbarUiState(
                message = "Đã xóa “$term”",
                undoDeletedCardId = cardId,
            )
        }
    }

    fun undoDelete() {
        val id = _snackbarState.value.undoDeletedCardId ?: return
        viewModelScope.launch {
            repository.restoreCard(id)
            _snackbarState.value = SnackbarUiState(
                message = "Đã khôi phục thẻ",
                undoDeletedCardId = null,
            )
        }
    }

    fun saveApiBaseUrl(url: String) {
        viewModelScope.launch {
            repository.updateApiBaseUrl(url)
            _snackbarState.value = SnackbarUiState(
                message = "Đã lưu Backend URL",
                undoDeletedCardId = null,
            )
        }
    }

    fun saveToken(token: String) {
        viewModelScope.launch {
            repository.saveToken(token)
            _snackbarState.value = SnackbarUiState(
                message = if (token.isBlank()) "Đã xóa token" else "Đã mã hóa & lưu token vào Keystore",
                undoDeletedCardId = null,
            )
        }
    }

    fun checkConnection(overrideUrl: String? = null) {
        settingsTransient.update { it.copy(isCheckingHealth = true, healthError = null) }
        viewModelScope.launch {
            repository.checkConnection(overrideUrl)
                .onSuccess { health ->
                    settingsTransient.update {
                        it.copy(
                            isCheckingHealth = false,
                            healthResult = health,
                            healthError = null,
                        )
                    }
                }
                .onFailure { err ->
                    settingsTransient.update {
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
        settingsTransient.update { it.copy(isSyncing = true, syncStatusMessage = null) }
        viewModelScope.launch {
            repository.syncNow()
                .onSuccess { summary ->
                    settingsTransient.update {
                        it.copy(
                            isSyncing = false,
                            syncStatusMessage = "Đã đồng bộ ↑${summary.pushedCards} thẻ / ↓${summary.pulledCards} thẻ · ↑${summary.pushedLogs} lượt ôn",
                        )
                    }
                }
                .onFailure { err ->
                    settingsTransient.update {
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
        _snackbarState.value = SnackbarUiState()
    }

    override fun onCleared() {
        learnLoadJob?.cancel()
        repository.stopAudio()
        super.onCleared()
    }

    class Factory(
        private val repository: NuanceRepository,
        private val initialTab: Int = 0,
        private val initialWritingTrack: Boolean = false,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            NuanceViewModel(repository, initialTab, initialWritingTrack) as T
    }
}
