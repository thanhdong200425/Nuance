package com.nuance.app.ui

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

enum class ReviewTabMode {
    QUICK,
    APPLY,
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
    val reviewMode: ReviewTabMode = ReviewTabMode.QUICK,
    val isAnswerRevealed: Boolean = false,
    val applySentence: String = "",
    val isEvaluating: Boolean = false,
    val applyFeedback: ApplyEvaluateResponse? = null,
    val applyError: String? = null,
    val overrideReviewCardId: String? = null,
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

    private val repoFlow = combine(
        repository.cardsWithFsrs,
        repository.recentLookups,
        repository.observeReviewedTodayCount(),
        repository.settings,
        repository.hasToken,
    ) { cards, history, reviewedToday, settings, hasToken ->
        RepoSnapshot(cards, history, reviewedToday, settings, hasToken)
    }

    val uiState: StateFlow<NuanceUiState> = combine(
        repoFlow,
        transient,
        repository.audioState,
    ) { repo, ui, audio ->
        val now = Instant.now()
        val dueCards = repo.cards.filter { item ->
            val dueAt = item.fsrsState?.dueAt ?: return@filter true
            runCatching { !Instant.parse(dueAt).isAfter(now) }.getOrDefault(true)
        }.sortedBy { item -> item.fsrsState?.dueAt ?: "" }

        val savedTerms = repo.cards.map { it.card.term.trim().lowercase() }.toSet()

        val activeReviewCard = when {
            ui.overrideReviewCardId != null ->
                repo.cards.firstOrNull { it.card.id == ui.overrideReviewCardId }
            repo.reviewedToday >= repo.settings.dailyCap -> null
            else -> dueCards.firstOrNull()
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
                dueCount = dueCards.size,
                reviewedToday = repo.reviewedToday,
                dailyCap = repo.settings.dailyCap,
                isAnswerRevealed = ui.isAnswerRevealed,
                intervalPreviews = previews,
                applySentence = ui.applySentence,
                isEvaluating = ui.isEvaluating,
                applyFeedback = ui.applyFeedback,
                applyError = ui.applyError,
                overrideCardId = ui.overrideReviewCardId,
            ),
            vault = VaultUiState(
                searchQuery = ui.vaultQuery,
                selectedTag = ui.vaultTag,
                availableTags = allTags,
                cards = filteredVaultCards,
                totalCount = repo.cards.size,
                dueCount = dueCards.size,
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

    fun selectTab(index: Int) {
        transient.update { it.copy(selectedTab = index) }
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
        transient.update {
            it.copy(
                reviewMode = mode,
                isAnswerRevealed = false,
                applyError = null,
            )
        }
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
        val reviewedToday: Int,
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
