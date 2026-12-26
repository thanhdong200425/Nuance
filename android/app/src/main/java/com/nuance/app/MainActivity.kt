package com.nuance.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nuance.app.ui.NuanceUiState
import com.nuance.app.ui.NuanceViewModel
import com.nuance.app.ui.components.NuanceTabScaffold
import com.nuance.app.ui.screens.LookupScreen
import com.nuance.app.ui.screens.ReviewScreen
import com.nuance.app.ui.screens.SettingsScreen
import com.nuance.app.ui.screens.VaultScreen
import com.nuance.app.ui.theme.NuanceTheme

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as NuanceApplication
        val initialTab = intent?.getIntExtra(EXTRA_OPEN_TAB, 0) ?: 0

        setContent {
            val viewModel: NuanceViewModel = viewModel(
                factory = NuanceViewModel.Factory(app.container.repository, initialTab),
            )
            val state by viewModel.uiState.collectAsState()
            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) { }

            NuanceTheme(themeMode = state.settings.settings.themeMode) {
                NuanceRootShell(
                    state = state,
                    viewModel = viewModel,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Composable
private fun NuanceRootShell(
    state: NuanceUiState,
    viewModel: NuanceViewModel,
    onRequestNotificationPermission: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage, state.undoDeletedCardId) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = msg,
            actionLabel = if (state.undoDeletedCardId != null) "Hoàn tác" else null,
            duration = SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed && state.undoDeletedCardId != null) {
            viewModel.undoDelete()
        } else {
            viewModel.clearSnackbar()
        }
    }

    NuanceTabScaffold(
        selectedTab = state.selectedTab,
        dueCount = state.review.dueCount,
        onSelectTab = viewModel::selectTab,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) {
        when (state.selectedTab) {
            0 -> LookupScreen(
                state = state.lookup,
                audioState = state.audio,
                onQueryChange = viewModel::updateLookupQuery,
                onSubmitQuery = viewModel::runLookup,
                onClear = viewModel::clearLookupResult,
                onToggleAccent = viewModel::togglePreferredAccent,
                onOpenHistory = viewModel::openHistoryItem,
                onSaveCandidate = viewModel::saveCandidate,
                onPlayAudio = { text, accent -> viewModel.playAudio(text, accent) },
            )

            1 -> ReviewScreen(
                state = state.review,
                audioState = state.audio,
                preferredAccent = state.settings.settings.preferredAccent,
                onModeChange = viewModel::setReviewMode,
                onRevealAnswer = viewModel::revealAnswer,
                onApplySentenceChange = viewModel::updateApplySentence,
                onEvaluateApply = viewModel::evaluateApply,
                onSubmitRating = viewModel::submitReview,
                onPlayAudio = viewModel::playAudio,
                onGoToLookup = { viewModel.selectTab(0) },
            )

            2 -> VaultScreen(
                state = state.vault,
                audioState = state.audio,
                preferredAccent = state.settings.settings.preferredAccent,
                onSearchChange = viewModel::updateVaultQuery,
                onSelectTag = viewModel::selectVaultTag,
                onOpenCard = viewModel::openVaultCard,
                onPlayAudio = viewModel::playAudio,
                onPracticeApply = viewModel::practiceCardInApply,
                onDeleteCard = viewModel::deleteCard,
            )

            else -> SettingsScreen(
                state = state.settings,
                onSaveApiUrl = viewModel::saveApiBaseUrl,
                onSaveToken = viewModel::saveToken,
                onCheckConnection = viewModel::checkConnection,
                onSyncNow = viewModel::syncNow,
                onDailyCapChange = viewModel::updateDailyCap,
                onReminderChange = viewModel::updateReminder,
                onRequestNotificationPermission = onRequestNotificationPermission,
                onAccentChange = viewModel::togglePreferredAccent,
                onThemeChange = viewModel::updateThemeMode,
            )
        }
    }
}
