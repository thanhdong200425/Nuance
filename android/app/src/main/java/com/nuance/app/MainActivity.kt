package com.nuance.app

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nuance.app.data.local.AppSettings
import com.nuance.app.data.model.Accent
import com.nuance.app.data.model.ThemeMode
import com.nuance.app.ui.NuanceViewModel
import com.nuance.app.ui.components.NuanceTabHost
import com.nuance.app.ui.components.NuanceTabScaffold
import com.nuance.app.ui.screens.AddWritingFrameSheet
import com.nuance.app.ui.screens.LookupScreen
import com.nuance.app.ui.screens.ReviewScreen
import com.nuance.app.ui.screens.SettingsScreen
import com.nuance.app.ui.screens.VaultScreen
import com.nuance.app.ui.theme.NuanceTheme
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        const val EXTRA_OPEN_WRITING = "extra_open_writing"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        val app = application as NuanceApplication
        var initialSettings by mutableStateOf<AppSettings?>(null)
        splashScreen.setKeepOnScreenCondition { initialSettings == null }
        splashScreen.setOnExitAnimationListener { splashViewProvider ->
            val removed = AtomicBoolean(false)
            val removeOnce = {
                if (removed.compareAndSet(false, true)) {
                    splashViewProvider.remove()
                }
            }
            val view = splashViewProvider.view
            val fadeOut = ObjectAnimator.ofFloat(view, View.ALPHA, 1f, 0f)
            val scaleX = ObjectAnimator.ofFloat(view, View.SCALE_X, 1f, 1.05f)
            val scaleY = ObjectAnimator.ofFloat(view, View.SCALE_Y, 1f, 1.05f)
            AnimatorSet().apply {
                playTogether(fadeOut, scaleX, scaleY)
                duration = 240L
                interpolator = DecelerateInterpolator()
                addListener(
                    object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) {
                            removeOnce()
                        }

                        override fun onAnimationCancel(animation: Animator) {
                            removeOnce()
                        }
                    },
                )
                start()
            }
        }

        lifecycleScope.launch {
            initialSettings = runCatching { app.container.settingsStore.current() }
                .getOrDefault(AppSettings())
        }

        enableEdgeToEdge()
        val initialTab = intent?.getIntExtra(EXTRA_OPEN_TAB, 0) ?: 0
        val initialWritingTrack = intent?.getBooleanExtra(EXTRA_OPEN_WRITING, false) ?: false

        setContent {
            val viewModel: NuanceViewModel = viewModel(
                factory = NuanceViewModel.Factory(
                    app.container.repository,
                    initialTab,
                    initialWritingTrack,
                ),
            )
            val themeState by viewModel.themeState.collectAsState()
            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) { }
            val onRequestNotificationPermission = remember(permissionLauncher) {
                {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            LaunchedEffect(themeState.isLoaded, initialSettings?.reminderEnabled) {
                if (themeState.isLoaded &&
                    initialSettings?.reminderEnabled == true &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    val granted = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted && !app.container.settingsStore.hasRequestedNotificationPermission()) {
                        app.container.settingsStore.markNotificationPermissionRequested()
                        onRequestNotificationPermission()
                    }
                }
            }

            val effectiveThemeMode = if (themeState.isLoaded) {
                themeState.themeMode
            } else {
                initialSettings?.themeMode ?: ThemeMode.SYSTEM
            }
            val isDark = when (effectiveThemeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(isDark) {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
            }

            NuanceTheme(themeMode = effectiveThemeMode) {
                NuanceRootShell(
                    viewModel = viewModel,
                    onRequestNotificationPermission = onRequestNotificationPermission,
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
private fun SnackbarEffect(
    viewModel: NuanceViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val snackbar by viewModel.snackbarState.collectAsState()
    LaunchedEffect(snackbar.message, snackbar.undoDeletedCardId) {
        val msg = snackbar.message ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = msg,
            actionLabel = if (snackbar.undoDeletedCardId != null) "Hoàn tác" else null,
            duration = SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed && snackbar.undoDeletedCardId != null) {
            viewModel.undoDelete()
        } else {
            viewModel.clearSnackbar()
        }
    }
}

@Composable
private fun NuanceRootShell(
    viewModel: NuanceViewModel,
    onRequestNotificationPermission: () -> Unit,
) {
    val selectedTab by viewModel.selectedTab.collectAsState()
    val dueCount by viewModel.dueCount.collectAsState()
    val addWritingState by viewModel.addWritingState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val lookupListState = rememberLazyListState()
    val reviewListState = rememberLazyListState()
    val vaultListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()

    SnackbarEffect(
        viewModel = viewModel,
        snackbarHostState = snackbarHostState,
    )

    val onReselectTab = remember(scope, lookupListState, reviewListState, vaultListState, settingsListState) {
        { tab: Int ->
            val targetList = when (tab) {
                0 -> lookupListState
                1 -> reviewListState
                2 -> vaultListState
                else -> settingsListState
            }
            if (targetList.firstVisibleItemIndex > 0 || targetList.firstVisibleItemScrollOffset > 0) {
                scope.launch { targetList.animateScrollToItem(0) }
            }
        }
    }

    val tabContent: @Composable (Int) -> Unit = remember(
        viewModel,
        lookupListState,
        reviewListState,
        vaultListState,
        settingsListState,
        onRequestNotificationPermission,
    ) {
        { tab ->
            when (tab) {
                0 -> LookupTabRoute(viewModel = viewModel, listState = lookupListState)
                1 -> ReviewTabRoute(viewModel = viewModel, listState = reviewListState)
                2 -> VaultTabRoute(viewModel = viewModel, listState = vaultListState)
                else -> SettingsTabRoute(
                    viewModel = viewModel,
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    listState = settingsListState,
                )
            }
        }
    }

    NuanceTabScaffold(
        selectedTab = selectedTab,
        dueCount = dueCount,
        onSelectTab = viewModel::selectTab,
        onReselectTab = onReselectTab,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) {
        NuanceTabHost(
            selectedTab = selectedTab,
            tabCount = 4,
            content = tabContent,
        )
    }

    AddWritingFrameSheet(
        state = addWritingState,
        onDismiss = viewModel::closeAddWritingSheet,
        onInputChange = viewModel::updateAddWritingInput,
        onContextHintChange = viewModel::updateAddWritingContextHint,
        onExtract = viewModel::extractWritingFrames,
        onToggleDraftSelection = viewModel::toggleExtractedFrameSelection,
        onUpdateDraft = viewModel::updateExtractedFrame,
        onSaveSelected = viewModel::saveSelectedWritingFrames,
        onSaveManual = viewModel::saveManualWritingFrame,
    )
}

@Composable
private fun LookupTabRoute(
    viewModel: NuanceViewModel,
    listState: LazyListState,
) {
    val state by viewModel.lookupState.collectAsState()
    val audioState by viewModel.audioState.collectAsState()
    val onPlayAudio = remember(viewModel) {
        { text: String, accent: Accent -> viewModel.playAudio(text, accent) }
    }

    LookupScreen(
        state = state,
        audioState = audioState,
        onQueryChange = viewModel::updateLookupQuery,
        onSubmitQuery = viewModel::runLookup,
        onClear = viewModel::clearLookupResult,
        onToggleAccent = viewModel::togglePreferredAccent,
        onOpenHistory = viewModel::openHistoryItem,
        onSaveCandidate = viewModel::saveCandidate,
        onPlayAudio = onPlayAudio,
        listState = listState,
    )
}

@Composable
private fun ReviewTabRoute(
    viewModel: NuanceViewModel,
    listState: LazyListState,
) {
    val state by viewModel.reviewState.collectAsState()
    val audioState by viewModel.audioState.collectAsState()
    val preferredAccent by viewModel.preferredAccent.collectAsState()
    val onPlayAudio = remember(viewModel) {
        { text: String, accent: Accent, cardId: String? -> viewModel.playAudio(text, accent, cardId) }
    }
    val onGoToLookup = remember(viewModel) {
        { viewModel.selectTab(0) }
    }

    ReviewScreen(
        state = state,
        audioState = audioState,
        preferredAccent = preferredAccent,
        onModeChange = viewModel::setReviewMode,
        onStartLearnSession = viewModel::startLearnSession,
        onSelectListenOption = viewModel::selectListenOption,
        onLearnTypedAnswerChange = viewModel::updateLearnTypedAnswer,
        onRequestLearnHint = viewModel::requestLearnHint,
        onSubmitLearnTypedAnswer = viewModel::submitLearnTypedAnswer,
        onGiveUpLearnTypedAnswer = viewModel::giveUpLearnTypedAnswer,
        onLearnApplySentenceChange = viewModel::updateLearnApplySentence,
        onEvaluateLearnApply = viewModel::evaluateLearnApply,
        onMuteAudioForSession = viewModel::muteAudioForLearnSession,
        onUnmuteAudioForSession = viewModel::unmuteAudioForLearnSession,
        onRevealBlindFrameHint = viewModel::revealBlindFrameHint,
        onPracticeAllFrames = { viewModel.startLearnSession(forceReload = true, practiceAllFrames = true) },
        onOpenAddWriting = viewModel::openAddWritingSheet,
        onToggleLearnOverride = viewModel::toggleLearnOverrideExpanded,
        onOverrideLearnRating = viewModel::overrideLearnRating,
        onAdvanceLearnCard = viewModel::advanceLearnCard,
        onPlayLearnAudio = viewModel::playLearnAudio,
        onRevealAnswer = viewModel::revealAnswer,
        onApplySentenceChange = viewModel::updateApplySentence,
        onEvaluateApply = viewModel::evaluateApply,
        onSubmitRating = viewModel::submitReview,
        onPlayAudio = onPlayAudio,
        onGoToLookup = onGoToLookup,
        listState = listState,
    )
}

@Composable
private fun VaultTabRoute(
    viewModel: NuanceViewModel,
    listState: LazyListState,
) {
    val state by viewModel.vaultState.collectAsState()
    val audioState by viewModel.audioState.collectAsState()
    val preferredAccent by viewModel.preferredAccent.collectAsState()
    val onPlayAudio = remember(viewModel) {
        { text: String, accent: Accent, cardId: String? -> viewModel.playAudio(text, accent, cardId) }
    }

    VaultScreen(
        state = state,
        audioState = audioState,
        preferredAccent = preferredAccent,
        onSearchChange = viewModel::updateVaultQuery,
        onSelectTag = viewModel::selectVaultTag,
        onOpenCard = viewModel::openVaultCard,
        onPlayAudio = onPlayAudio,
        onPracticeApply = viewModel::practiceCardInApply,
        onDeleteCard = viewModel::deleteCard,
        listState = listState,
        onSelectCardType = viewModel::selectVaultCardType,
        onOpenAddWriting = viewModel::openAddWritingSheet,
    )
}

@Composable
private fun SettingsTabRoute(
    viewModel: NuanceViewModel,
    onRequestNotificationPermission: () -> Unit,
    listState: LazyListState,
) {
    val state by viewModel.settingsState.collectAsState()

    SettingsScreen(
        state = state,
        onSaveApiUrl = viewModel::saveApiBaseUrl,
        onSaveToken = viewModel::saveToken,
        onCheckConnection = viewModel::checkConnection,
        onSyncNow = viewModel::syncNow,
        onDailyCapChange = viewModel::updateDailyCap,
        onReminderChange = viewModel::updateReminder,
        onRequestNotificationPermission = onRequestNotificationPermission,
        onAccentChange = viewModel::togglePreferredAccent,
        onThemeChange = viewModel::updateThemeMode,
        listState = listState,
    )
}
