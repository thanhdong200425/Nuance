package com.nuance.app.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nuance.app.data.audio.AudioPlaybackState
import com.nuance.app.data.fsrs.FsrsScheduler
import com.nuance.app.data.local.AppSettings
import com.nuance.app.data.local.CardWithFsrs
import com.nuance.app.data.model.Accent
import com.nuance.app.data.model.ApplyEvaluateResponse
import com.nuance.app.data.model.HealthResponse
import com.nuance.app.data.model.LookupCandidate
import com.nuance.app.data.model.LookupResponse
import com.nuance.app.data.model.ThemeMode
import com.nuance.app.data.repository.NuanceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

enum class ReviewTabMode {
    QUICK,
    APPLY,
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
    val mode: ReviewTabMode = ReviewTabMode.QUICK,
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
)

@Immutable
data class VaultUiState(
    val searchQuery: String = "",
    val selectedTag: String? = null,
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
    val reviewMode: ReviewTabMode = ReviewTabMode.QUICK,
    val isAnswerRevealed: Boolean = false,
    val applySentence: String = "",
    val isEvaluating: Boolean = false,
    val applyFeedback: ApplyEvaluateResponse? = null,
    val applyError: String? = null,
    val overrideReviewCardId: String? = null,
)

private data class VaultTransient(
    val vaultQuery: String = "",
    val vaultTag: String? = null,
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
    val dueCards: List<CardWithFsrs>,
    val savedTerms: Set<String>,
    val allTags: List<String>,
    val history: List<LookupResponse>,
    val reviewedToday: Int,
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
    val dueCards: List<CardWithFsrs>,
    val reviewedToday: Int,
    val dailyCap: Int,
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
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(initialTab.coerceIn(0, 3))
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val lookupTransient = MutableStateFlow(LookupTransient())
    private val reviewTransient = MutableStateFlow(ReviewTransient())
    private val vaultTransient = MutableStateFlow(VaultTransient())
    private val settingsTransient = MutableStateFlow(SettingsTransient())

    private val _snackbarState = MutableStateFlow(SnackbarUiState())
    val snackbarState: StateFlow<SnackbarUiState> = _snackbarState.asStateFlow()

    val audioState: StateFlow<AudioPlaybackState> = repository.audioState

    private val derivedRepo: StateFlow<DerivedRepoSnapshot?> = combine(
        repository.cardsWithFsrs,
        repository.recentLookups,
        repository.observeReviewedTodayCount(),
        repository.settings,
        repository.hasToken,
    ) { cards, history, reviewedToday, settings, hasToken ->
        val now = Instant.now()
        val cardsById = cards.associateBy { it.card.id }
        val dueCards = cards.filter { item ->
            val dueAt = item.fsrsState?.dueAt ?: return@filter true
            runCatching { !Instant.parse(dueAt).isAfter(now) }.getOrDefault(true)
        }.sortedBy { item -> item.fsrsState?.dueAt ?: "" }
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
            dueCards = dueCards,
            savedTerms = savedTerms,
            allTags = allTags,
            history = history,
            reviewedToday = reviewedToday,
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
        .map { it?.dueCards?.size ?: 0 }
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
                    dueCards = repo.dueCards,
                    reviewedToday = repo.reviewedToday,
                    dailyCap = repo.settings.dailyCap,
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
            repo.reviewedToday >= repo.dailyCap -> null
            else -> repo.dueCards.firstOrNull()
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
        ReviewUiState(
            mode = ui.reviewMode,
            currentCard = activeData.card,
            dueCount = repo?.dueCards?.size ?: 0,
            reviewedToday = repo?.reviewedToday ?: 0,
            dailyCap = repo?.dailyCap ?: 15,
            isAnswerRevealed = ui.isAnswerRevealed,
            intervalPreviews = activeData.intervalPreviews,
            applySentence = ui.applySentence,
            isEvaluating = ui.isEvaluating,
            applyFeedback = ui.applyFeedback,
            applyError = ui.applyError,
            overrideCardId = ui.overrideReviewCardId,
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
                    dueCount = repo.dueCards.size,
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
            )
        } else {
            val q = ui.vaultQuery.trim().lowercase()
            val selectedTag = ui.vaultTag
            val filteredCards = if (selectedTag == null && q.isEmpty()) {
                repo.cards
            } else {
                repo.cards.filter { item ->
                    val matchesTag = selectedTag == null || item.card.tagsList().any {
                        it.trim().removePrefix("#").equals(selectedTag, ignoreCase = true)
                    }
                    val matchesQuery = q.isEmpty() ||
                        item.card.term.lowercase().contains(q) ||
                        item.card.nuanceVi.lowercase().contains(q) ||
                        item.card.exampleEn.lowercase().contains(q) ||
                        item.card.exampleVi.lowercase().contains(q)
                    matchesTag && matchesQuery
                }
            }
            val selectedCard = ui.selectedVaultCardId?.let { repo.cardsById[it] }
            VaultUiState(
                searchQuery = ui.vaultQuery,
                selectedTag = selectedTag,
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

    fun selectTab(index: Int) {
        val clamped = index.coerceIn(0, 3)
        if (_selectedTab.value != clamped) {
            _selectedTab.value = clamped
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

    fun playAudio(text: String, accent: Accent, cardId: String? = null) {
        viewModelScope.launch {
            repository.playAudio(text, accent, cardId)
        }
    }

    fun togglePreferredAccent(accent: Accent) {
        viewModelScope.launch {
            repository.updatePreferredAccent(accent)
        }
    }

    fun setReviewMode(mode: ReviewTabMode) {
        reviewTransient.update {
            it.copy(
                reviewMode = mode,
                isAnswerRevealed = false,
                applyError = null,
            )
        }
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
        repository.stopAudio()
        super.onCleared()
    }

    class Factory(
        private val repository: NuanceRepository,
        private val initialTab: Int = 0,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            NuanceViewModel(repository, initialTab) as T
    }
}
