package com.nuance.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuance.app.data.audio.AudioPlaybackState
import com.nuance.app.data.fsrs.FsrsScheduler
import com.nuance.app.data.learn.TypingEvaluator
import com.nuance.app.data.model.Accent
import com.nuance.app.data.model.ApplyEvaluateResponse
import com.nuance.app.data.model.LearnExerciseOption
import com.nuance.app.data.model.LearnExerciseType
import com.nuance.app.data.model.MasteryStage
import com.nuance.app.ui.LearnAnswerOutcome
import com.nuance.app.ui.LearnPhase
import com.nuance.app.ui.LearnQueueEntry
import com.nuance.app.ui.LearnSessionUiState
import com.nuance.app.ui.ReviewTabMode
import com.nuance.app.ui.ReviewUiState
import com.nuance.app.ui.components.AccentAudioPill
import com.nuance.app.ui.components.EditorialCard
import com.nuance.app.ui.components.IpaMetadataLine
import com.nuance.app.ui.components.MasteryStageBadge
import com.nuance.app.ui.components.NuanceIcon
import com.nuance.app.ui.components.NuanceIcons
import com.nuance.app.ui.components.NuanceMotion
import com.nuance.app.ui.components.TagChip
import com.nuance.app.ui.components.pressScale
import com.nuance.app.ui.components.rememberNuanceHaptics

// Temporarily hide manual FSRS override in Learn Mode; FSRS rating is auto-calculated.
private const val ENABLE_LEARN_FSRS_OVERRIDE = false

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReviewScreen(
    state: ReviewUiState,
    audioState: AudioPlaybackState,
    preferredAccent: Accent,
    onModeChange: (ReviewTabMode) -> Unit,
    onStartLearnSession: (Boolean) -> Unit,
    onSelectListenOption: (String) -> Unit,
    onLearnTypedAnswerChange: (String) -> Unit,
    onRequestLearnHint: () -> Unit,
    onSubmitLearnTypedAnswer: () -> Unit,
    onGiveUpLearnTypedAnswer: () -> Unit,
    onLearnApplySentenceChange: (String) -> Unit,
    onEvaluateLearnApply: () -> Unit,
    onMuteAudioForSession: () -> Unit,
    onToggleLearnOverride: () -> Unit,
    onOverrideLearnRating: (Int) -> Unit,
    onAdvanceLearnCard: () -> Unit,
    onPlayLearnAudio: (String, String?) -> Unit,
    onRevealAnswer: () -> Unit,
    onApplySentenceChange: (String) -> Unit,
    onEvaluateApply: () -> Unit,
    onSubmitRating: (Int) -> Unit,
    onPlayAudio: (String, Accent, String?) -> Unit,
    onGoToLookup: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    onUnmuteAudioForSession: () -> Unit = {},
    onRevealBlindFrameHint: () -> Unit = {},
    onPracticeAllFrames: () -> Unit = {},
    onOpenAddWriting: () -> Unit = {},
) {
    val haptics = rememberNuanceHaptics()
    var menuExpanded by remember { mutableStateOf(false) }

    val hasLearnOutcome = state.mode.isLearnFlow && state.learn.outcome != null
    val isOverrideExpanded = state.mode.isLearnFlow && state.learn.outcome?.isOverrideExpanded == true
    val learnCardScrollKey = Triple(
        state.learn.phase,
        state.learn.currentIndex,
        state.learn.currentEntry?.effectiveType,
    )

    LaunchedEffect(learnCardScrollKey) {
        if (state.mode.isLearnFlow) {
            listState.scrollToItem(0)
        }
    }

    LaunchedEffect(hasLearnOutcome, isOverrideExpanded) {
        if (hasLearnOutcome) {
            // Allow expand animations to settle before scrolling to the true bottom
            delay(280)
            val lastIndex = listState.layoutInfo.totalItemsCount - 1
            if (lastIndex >= 0) {
                listState.animateScrollToItem(lastIndex)
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "review_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Ôn tập",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = "Hôm nay ${state.reviewedToday} / ${state.dailyCap}",
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier
                                    .size(36.dp)
                                    .semantics { contentDescription = "Chuyển chế độ ôn" },
                            ) {
                                OverflowDotsIcon(tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                containerColor = MaterialTheme.colorScheme.surface,
                            ) {
                                ModeMenuItem(
                                    label = "Learn · Từ vựng",
                                    selected = state.mode == ReviewTabMode.LEARN,
                                    onClick = {
                                        menuExpanded = false
                                        onModeChange(ReviewTabMode.LEARN)
                                    },
                                )
                                ModeMenuItem(
                                    label = "Writing · Khung câu",
                                    selected = state.mode == ReviewTabMode.WRITING,
                                    onClick = {
                                        menuExpanded = false
                                        onModeChange(ReviewTabMode.WRITING)
                                    },
                                )
                                ModeMenuItem(
                                    label = "Flashcard · Ôn nhanh",
                                    selected = state.mode == ReviewTabMode.FLASHCARD,
                                    onClick = {
                                        menuExpanded = false
                                        onModeChange(ReviewTabMode.FLASHCARD)
                                    },
                                )
                                ModeMenuItem(
                                    label = "Apply · Tự đặt câu",
                                    selected = state.mode == ReviewTabMode.APPLY,
                                    onClick = {
                                        menuExpanded = false
                                        onModeChange(ReviewTabMode.APPLY)
                                    },
                                )
                            }
                        }
                    }
                }
                val progress = (state.reviewedToday.toFloat() / state.dailyCap.coerceAtLeast(1))
                    .coerceIn(0f, 1f)
                val animatedProgress by animateFloatAsState(
                    targetValue = progress,
                    animationSpec = NuanceMotion.ProgressSpring,
                    label = "reviewProgress",
                )
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Text(
                    text = if (state.dueCount > 0) {
                        "Còn ${state.dueCount} thẻ đến hạn · Nhẹ nhàng, không streak áp lực."
                    } else {
                        "Không còn thẻ đến hạn lúc này · Rất thoải mái."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(key = "track_switcher") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ReviewTrackSwitcher(
                    isWriting = state.mode.isWritingTrack,
                    vocabDueCount = state.vocabDueCount,
                    writingDueCount = state.writingDueCount,
                    onSelectWriting = { isWriting ->
                        onModeChange(if (isWriting) ReviewTabMode.WRITING else ReviewTabMode.LEARN)
                    },
                )
                if (state.mode == ReviewTabMode.WRITING) {
                    TextButton(
                        onClick = onOpenAddWriting,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text("+ Thêm khung", style = MaterialTheme.typography.labelLarge)
                    }
                } else if (state.mode == ReviewTabMode.FLASHCARD || state.mode == ReviewTabMode.APPLY) {
                    TextButton(
                        onClick = { onModeChange(ReviewTabMode.LEARN) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text("Về Learn", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        item(key = "review_body") {
            when (state.mode) {
                ReviewTabMode.LEARN, ReviewTabMode.WRITING -> LearnModeSection(
                    isWritingTrack = state.mode.isWritingTrack,
                    writingTotalCount = state.writingTotalCount,
                    learn = state.learn,
                    hasDueCards = state.dueCount > 0,
                    reviewedToday = state.reviewedToday,
                    dailyCap = state.dailyCap,
                    audioState = audioState,
                    onStartLearnSession = onStartLearnSession,
                    onPracticeAllFrames = onPracticeAllFrames,
                    onOpenAddWriting = onOpenAddWriting,
                    onSwitchToFlashcard = { onModeChange(ReviewTabMode.FLASHCARD) },
                    onSelectListenOption = onSelectListenOption,
                    onTypedAnswerChange = onLearnTypedAnswerChange,
                    onRequestHint = onRequestLearnHint,
                    onSubmitTypedAnswer = onSubmitLearnTypedAnswer,
                    onGiveUpTypedAnswer = onGiveUpLearnTypedAnswer,
                    onApplySentenceChange = onLearnApplySentenceChange,
                    onEvaluateApply = onEvaluateLearnApply,
                    onMuteAudio = onMuteAudioForSession,
                    onUnmuteAudio = onUnmuteAudioForSession,
                    onRevealBlindFrameHint = onRevealBlindFrameHint,
                    onToggleOverride = onToggleLearnOverride,
                    onOverrideRating = onOverrideLearnRating,
                    onAdvance = onAdvanceLearnCard,
                    onPlayLearnAudio = onPlayLearnAudio,
                    onGoToLookup = onGoToLookup,
                )

                ReviewTabMode.FLASHCARD -> FlashcardSection(
                    state = state,
                    audioState = audioState,
                    onRevealAnswer = onRevealAnswer,
                    onSubmitRating = { rating ->
                        haptics.softConfirm()
                        onSubmitRating(rating)
                    },
                    onPlayAudio = onPlayAudio,
                    onGoToLookup = onGoToLookup,
                )

                ReviewTabMode.APPLY -> ManualApplySection(
                    state = state,
                    audioState = audioState,
                    preferredAccent = preferredAccent,
                    onApplySentenceChange = onApplySentenceChange,
                    onEvaluateApply = onEvaluateApply,
                    onSubmitRating = { rating ->
                        haptics.softConfirm()
                        onSubmitRating(rating)
                    },
                    onPlayAudio = onPlayAudio,
                    onGoToLookup = onGoToLookup,
                )
            }
        }

        item(key = "review_bottom_spacer") { Spacer(modifier = Modifier.height(4.dp)) }
    }
}

@Composable
private fun OverflowDotsIcon(tint: androidx.compose.ui.graphics.Color) {
    Column(
        verticalArrangement = Arrangement.spacedBy(3.5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        repeat(3) {
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(tint),
            )
        }
    }
}

@Composable
private fun ModeMenuItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
                if (selected) {
                    NuanceIcon(
                        iconRes = NuanceIcons.Check,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun ReviewTrackSwitcher(
    isWriting: Boolean,
    vocabDueCount: Int,
    writingDueCount: Int,
    onSelectWriting: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberNuanceHaptics()
    val trackShape = RoundedCornerShape(999.dp)
    val thumbColor = MaterialTheme.colorScheme.onBackground
    val selectedTextColor = MaterialTheme.colorScheme.background
    val unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    val segments = listOf(
        Triple(false, "Từ vựng", vocabDueCount),
        Triple(true, "Writing", writingDueCount),
    )
    val selectedIndex = if (isWriting) 1 else 0

    val bounds = remember { HashMap<Int, Pair<Float, Float>>() }
    var boundsVersion by remember { mutableIntStateOf(0) }
    var hasInitializedPill by remember { mutableStateOf(false) }

    val pillLeftPx = remember { Animatable(0f) }
    val pillRightPx = remember { Animatable(0f) }

    LaunchedEffect(selectedIndex, boundsVersion) {
        val (left, width) = bounds[selectedIndex] ?: return@LaunchedEffect
        val right = left + width
        if (!hasInitializedPill) {
            pillLeftPx.snapTo(left)
            pillRightPx.snapTo(right)
            hasInitializedPill = true
        } else if (abs(pillLeftPx.value - left) > 0.5f || abs(pillRightPx.value - right) > 0.5f) {
            val movingRight = left > pillLeftPx.value
            val leftSpec = if (movingRight) NuanceMotion.LiquidTrailSpring else NuanceMotion.LiquidLeadSpring
            val rightSpec = if (movingRight) NuanceMotion.LiquidLeadSpring else NuanceMotion.LiquidTrailSpring
            launch { pillLeftPx.animateTo(left, leftSpec) }
            launch { pillRightPx.animateTo(right, rightSpec) }
        }
    }

    Box(
        modifier = modifier
            .clip(trackShape)
            .background(MaterialTheme.colorScheme.surfaceVariant, trackShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, trackShape)
            .padding(3.dp),
    ) {
        Row(
            modifier = Modifier.drawBehind {
                if (hasInitializedPill) {
                    val left = pillLeftPx.value
                    val width = (pillRightPx.value - left).coerceAtLeast(0f)
                    if (width > 0f) {
                        drawRoundRect(
                            color = thumbColor,
                            topLeft = Offset(left, 0f),
                            size = Size(width, size.height),
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                        )
                    }
                }
            },
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            segments.forEachIndexed { index, (targetWriting, label, count) ->
                val isSelected = index == selectedIndex
                val interactionSource = remember { MutableInteractionSource() }
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) selectedTextColor else unselectedTextColor,
                    animationSpec = NuanceMotion.ColorSpec,
                    label = "trackTextColor",
                )
                val badgeBgColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        selectedTextColor.copy(alpha = 0.18f)
                    } else {
                        unselectedTextColor.copy(alpha = 0.14f)
                    },
                    animationSpec = NuanceMotion.ColorSpec,
                    label = "trackBadgeBg",
                )

                Box(
                    modifier = Modifier
                        .height(32.dp)
                        .onPlaced { coordinates ->
                            val x = coordinates.positionInParent().x
                            val w = coordinates.size.width.toFloat()
                            val prev = bounds[index]
                            if (prev == null || abs(prev.first - x) > 0.5f || abs(prev.second - w) > 0.5f) {
                                bounds[index] = x to w
                                boundsVersion += 1
                            }
                        }
                        .clip(trackShape)
                        .then(
                            if (!hasInitializedPill && isSelected) {
                                Modifier.background(thumbColor, trackShape)
                            } else {
                                Modifier
                            },
                        )
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                        }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = {
                                if (index != selectedIndex) {
                                    haptics.selectionCommit()
                                    onSelectWriting(targetWriting)
                                }
                            },
                        )
                        .padding(horizontal = 13.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1,
                        )
                        if (count > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(trackShape)
                                    .background(badgeBgColor, trackShape)
                                    .padding(horizontal = 5.5.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = count.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = textColor,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LearnModeSection(
    isWritingTrack: Boolean,
    writingTotalCount: Int,
    learn: LearnSessionUiState,
    hasDueCards: Boolean,
    reviewedToday: Int,
    dailyCap: Int,
    audioState: AudioPlaybackState,
    onStartLearnSession: (Boolean) -> Unit,
    onPracticeAllFrames: () -> Unit,
    onOpenAddWriting: () -> Unit,
    onSwitchToFlashcard: () -> Unit,
    onSelectListenOption: (String) -> Unit,
    onTypedAnswerChange: (String) -> Unit,
    onRequestHint: () -> Unit,
    onSubmitTypedAnswer: () -> Unit,
    onGiveUpTypedAnswer: () -> Unit,
    onApplySentenceChange: (String) -> Unit,
    onEvaluateApply: () -> Unit,
    onMuteAudio: () -> Unit,
    onUnmuteAudio: () -> Unit,
    onRevealBlindFrameHint: () -> Unit,
    onToggleOverride: () -> Unit,
    onOverrideRating: (Int) -> Unit,
    onAdvance: () -> Unit,
    onPlayLearnAudio: (String, String?) -> Unit,
    onGoToLookup: () -> Unit,
) {
    AnimatedContent(
        targetState = learn.phase to learn.currentIndex,
        transitionSpec = {
            NuanceMotion.directionalSlideFade(movingForward = true, slideFraction = 0.08f)
        },
        label = "learnPhaseAndIndex",
    ) { (phase, _) ->
        when (phase) {
            LearnPhase.IDLE -> {
                if (!hasDueCards) {
                    if (isWritingTrack) {
                        WritingEmptyCard(
                            hasSavedFrames = writingTotalCount > 0,
                            totalCount = writingTotalCount,
                            onAddWriting = onOpenAddWriting,
                            onPracticeAll = onPracticeAllFrames,
                        )
                    } else {
                        ReviewEmptyCard(
                            reviewedToday = reviewedToday,
                            dailyCap = dailyCap,
                            onGoToLookup = onGoToLookup,
                        )
                    }
                } else {
                    EditorialCard(contentPadding = PaddingValues(22.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = if (isWritingTrack) "Phiên Writing · Khung câu" else "Phiên Learn 5 thẻ",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (isWritingTrack) {
                                    "AI tạo đề số liệu / ý tưởng mới để bạn luyện khung câu xương sống theo 3 bậc (Điền khớp → Có khung → Ẩn khung)."
                                } else {
                                    "AI sinh câu ngữ cảnh mới hoàn toàn theo bậc thành thạo của từng từ (Thụ động → Gợi nhớ → Chủ động)."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = { onStartLearnSession(true) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            ) {
                                NuanceIcon(
                                    iconRes = NuanceIcons.Sparkles,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp),
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    if (isWritingTrack) "Bắt đầu luyện Writing" else "Bắt đầu phiên Learn",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                            if (!isWritingTrack) {
                                TextButton(
                                    onClick = onSwitchToFlashcard,
                                    modifier = Modifier.align(Alignment.CenterHorizontally),
                                ) {
                                    Text("Ôn Flashcard nhanh")
                                }
                            }
                        }
                    }
                }
            }

            LearnPhase.LOADING -> EditorialCard(contentPadding = PaddingValues(24.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = if (isWritingTrack) "Đang tạo đề Writing mới…" else "Đang tạo phiên 5 câu ngữ cảnh mới…",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (isWritingTrack) {
                            "AI đang sinh số liệu và tình huống Writing bám sát khung câu của bạn."
                        } else {
                            "AI đang soạn tình huống tự nhiên và chuẩn bị audio nghe."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!isWritingTrack) {
                        TextButton(onClick = onSwitchToFlashcard) {
                            Text("Ôn Flashcard nhanh")
                        }
                    }
                }
            }

            LearnPhase.OFFLINE_FALLBACK -> EditorialCard(contentPadding = PaddingValues(22.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Chưa mở được phiên Learn mới",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = learn.errorMessage
                            ?: "Mất kết nối mạng hoặc AI phản hồi chậm. Bạn vẫn có thể ôn Flashcard cục bộ offline.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onSwitchToFlashcard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    ) {
                        Text("Ôn Flashcard cục bộ")
                    }
                    OutlinedButton(
                        onClick = { onStartLearnSession(true) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        NuanceIcon(
                            iconRes = NuanceIcons.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Thử lại Learn")
                    }
                }
            }

            LearnPhase.ACTIVE -> {
                val entry = learn.currentEntry
                if (entry == null) {
                    ReviewEmptyCard(
                        reviewedToday = reviewedToday,
                        dailyCap = dailyCap,
                        onGoToLookup = onGoToLookup,
                    )
                } else {
                    LearnExerciseCard(
                        learn = learn,
                        entry = entry,
                        audioState = audioState,
                        onSelectListenOption = onSelectListenOption,
                        onTypedAnswerChange = onTypedAnswerChange,
                        onRequestHint = onRequestHint,
                        onSubmitTypedAnswer = onSubmitTypedAnswer,
                        onGiveUpTypedAnswer = onGiveUpTypedAnswer,
                        onApplySentenceChange = onApplySentenceChange,
                        onEvaluateApply = onEvaluateApply,
                        onMuteAudio = onMuteAudio,
                        onUnmuteAudio = onUnmuteAudio,
                        onRevealBlindFrameHint = onRevealBlindFrameHint,
                        onToggleOverride = onToggleOverride,
                        onOverrideRating = onOverrideRating,
                        onAdvance = onAdvance,
                        onPlayLearnAudio = onPlayLearnAudio,
                    )
                }
            }

            LearnPhase.SUMMARY -> LearnSummaryCard(
                isWritingTrack = isWritingTrack,
                learn = learn,
                onContinueNextBatch = { onStartLearnSession(true) },
                onPracticeAllFrames = onPracticeAllFrames,
                onOpenAddWriting = onOpenAddWriting,
                onGoToLookup = onGoToLookup,
            )
        }
    }
}

@Composable
private fun WritingEmptyCard(
    hasSavedFrames: Boolean,
    totalCount: Int,
    onAddWriting: () -> Unit,
    onPracticeAll: () -> Unit,
) {
    EditorialCard(contentPadding = PaddingValues(24.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NuanceIcon(
                iconRes = if (hasSavedFrames) NuanceIcons.CheckCircle else NuanceIcons.Sparkles,
                contentDescription = null,
                modifier = Modifier.size(38.dp),
                tint = if (hasSavedFrames) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
            )
            Text(
                text = if (hasSavedFrames) "Xong khung Writing hôm nay" else "Chưa có khung câu Writing nào",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (hasSavedFrames) {
                    "Bạn đang có $totalCount khung câu đã lưu. Muốn luyện thêm ngay trước khi viết?"
                } else {
                    "Dán 1 câu mẫu hay hoặc cả danh sách khung câu để AI tự tách và tạo bài luyện phản xạ Writing."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (hasSavedFrames) {
                Button(
                    onClick = onPracticeAll,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text("Luyện thêm khung câu", style = MaterialTheme.typography.titleSmall)
                }
                OutlinedButton(
                    onClick = onAddWriting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Thêm khung câu")
                }
            } else {
                Button(
                    onClick = onAddWriting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text("Thêm khung câu Writing", style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LearnExerciseCard(
    learn: LearnSessionUiState,
    entry: LearnQueueEntry,
    audioState: AudioPlaybackState,
    onSelectListenOption: (String) -> Unit,
    onTypedAnswerChange: (String) -> Unit,
    onRequestHint: () -> Unit,
    onSubmitTypedAnswer: () -> Unit,
    onGiveUpTypedAnswer: () -> Unit,
    onApplySentenceChange: (String) -> Unit,
    onEvaluateApply: () -> Unit,
    onMuteAudio: () -> Unit,
    onUnmuteAudio: () -> Unit,
    onRevealBlindFrameHint: () -> Unit,
    onToggleOverride: () -> Unit,
    onOverrideRating: (Int) -> Unit,
    onAdvance: () -> Unit,
    onPlayLearnAudio: (String, String?) -> Unit,
) {
    val haptics = rememberNuanceHaptics()
    val card = entry.card.card
    val fsrs = entry.card.fsrsState
    val outcome = learn.outcome
    val displayStage = outcome?.transition?.newStage ?: MasteryStage.fromApiValue(fsrs?.masteryStage)
    val displayStreak = outcome?.transition?.newStreak ?: (fsrs?.stageStreak ?: 0)
    val queueLabel = "${(learn.currentIndex + 1).coerceAtMost(learn.queue.size)} / ${learn.queue.size}"

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Phiên Learn · Thẻ $queueLabel",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (learn.audioMutedForSession) {
                    Surface(
                        onClick = onUnmuteAudio,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            NuanceIcon(
                                iconRes = NuanceIcons.Volume,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Bật lại loa",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                if (entry.isRetry) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "Làm lại",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        EditorialCard(
            modifier = Modifier.animateContentSize(animationSpec = NuanceMotion.ExpandSpring),
            contentPadding = PaddingValues(18.dp),
        ) {
            // Card top row: MasteryStageBadge + exercise type pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MasteryStageBadge(stage = displayStage, streak = displayStreak)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        text = exerciseBadgeLabel(entry.effectiveType),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            when (entry.effectiveType) {
                LearnExerciseType.LISTEN_CHOICE -> ListenChoiceBody(
                    entry = entry,
                    accent = learn.accent,
                    audioState = audioState,
                    outcome = outcome,
                    onPlayLearnAudio = onPlayLearnAudio,
                    onMuteAudio = onMuteAudio,
                    onSelectOption = { id ->
                        haptics.softConfirm()
                        onSelectListenOption(id)
                    },
                )

                LearnExerciseType.GUIDED_CLOZE,
                LearnExerciseType.TYPING_CLOZE,
                LearnExerciseType.LISTEN_TYPE,
                LearnExerciseType.FRAME_CLOZE,
                -> TypingExerciseBody(
                    entry = entry,
                    accent = learn.accent,
                    audioState = audioState,
                    typedAnswer = learn.typedAnswer,
                    hintsUsed = learn.hintsUsed,
                    grammarRetryPrompt = learn.grammarRetryPrompt,
                    outcome = outcome,
                    onPlayLearnAudio = onPlayLearnAudio,
                    onMuteAudio = onMuteAudio,
                    onTypedAnswerChange = onTypedAnswerChange,
                    onRequestHint = onRequestHint,
                    onSubmitTypedAnswer = {
                        haptics.softConfirm()
                        onSubmitTypedAnswer()
                    },
                    onGiveUpTypedAnswer = onGiveUpTypedAnswer,
                )

                LearnExerciseType.CONTEXTUAL_APPLY -> ContextualApplyBody(
                    entry = entry,
                    accent = learn.accent,
                    audioState = audioState,
                    applySentence = learn.applySentence,
                    isEvaluating = learn.isEvaluatingApply,
                    applyError = learn.applyError,
                    outcome = outcome,
                    onPlayLearnAudio = onPlayLearnAudio,
                    onApplySentenceChange = onApplySentenceChange,
                    onEvaluateApply = onEvaluateApply,
                )

                LearnExerciseType.GUIDED_FRAME_APPLY,
                LearnExerciseType.BLIND_FRAME_APPLY,
                -> WritingFrameApplyBody(
                    entry = entry,
                    accent = learn.accent,
                    audioState = audioState,
                    frameHintRevealed = learn.frameHintRevealed,
                    applySentence = learn.applySentence,
                    isEvaluating = learn.isEvaluatingApply,
                    applyError = learn.applyError,
                    outcome = outcome,
                    onPlayLearnAudio = onPlayLearnAudio,
                    onRevealFrameHint = onRevealBlindFrameHint,
                    onApplySentenceChange = onApplySentenceChange,
                    onEvaluateApply = onEvaluateApply,
                )
            }

            AnimatedVisibility(
                visible = outcome != null,
                enter = expandVertically(NuanceMotion.ExpandSpring) + fadeIn(tween(200)),
                exit = NuanceMotion.collapseExit(),
            ) {
                val resolved = outcome ?: return@AnimatedVisibility
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (resolved.transition?.promoted == true) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                NuanceIcon(
                                    iconRes = NuanceIcons.Sparkles,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.secondary,
                                )
                                Text(
                                    text = "Thăng bậc lên ${resolved.transition.newStage.labelVi}!",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    if (!entry.effectiveType.isApply) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (resolved.isCorrect) "Chính xác · ${card.term}" else "Đáp án: ${entry.item.expectedAnswer}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (resolved.isCorrect) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "“${entry.item.sentenceEn}”",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontStyle = FontStyle.Italic,
                            )
                            Text(
                                text = entry.item.sentenceVi,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (entry.item.explanationVi.isNotBlank()) {
                                Text(
                                    text = entry.item.explanationVi,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = outcome != null,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 6 },
            exit = fadeOut(tween(120)),
        ) {
            val resolved = outcome ?: return@AnimatedVisibility
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!resolved.isRetry) {
                    AutoGradeBar(
                        outcome = resolved,
                        onToggleOverride = onToggleOverride,
                        onSelectOverrideRating = { rating ->
                            haptics.softConfirm()
                            onOverrideRating(rating)
                        },
                    )
                } else {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = if (resolved.isCorrect) {
                                "Đã sửa đúng · FSRS giữ nguyên kết quả lượt đầu."
                            } else {
                                "Chưa đúng · Thẻ sẽ quay lại cuối phiên để bạn làm chắc hơn."
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Button(
                    onClick = {
                        haptics.softConfirm()
                        onAdvance()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text("Tiếp tục", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.size(6.dp))
                    NuanceIcon(
                        iconRes = NuanceIcons.ArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ListenChoiceBody(
    entry: LearnQueueEntry,
    accent: Accent,
    audioState: AudioPlaybackState,
    outcome: LearnAnswerOutcome?,
    onPlayLearnAudio: (String, String?) -> Unit,
    onMuteAudio: () -> Unit,
    onSelectOption: (String) -> Unit,
) {
    val audioText = entry.item.audioText ?: entry.item.sentenceEn
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Nghe câu ngữ cảnh và chọn đúng sắc thái",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        ListeningAudioRow(
            accent = accent,
            audioText = audioText,
            audioUrl = entry.item.audioUrl,
            audioState = audioState,
            showMuteButton = outcome == null,
            onPlayLearnAudio = onPlayLearnAudio,
            onMuteAudio = onMuteAudio,
        )

        val options = entry.item.options.orEmpty()
        Column(verticalArrangement = Arrangement.spacedBy(if (outcome != null) 6.dp else 8.dp)) {
            options.forEach { option ->
                ListenOptionTile(
                    option = option,
                    isSelected = outcome?.selectedOptionId == option.id,
                    isCorrect = option.id == entry.item.correctOptionId,
                    revealed = outcome != null,
                    onClick = { onSelectOption(option.id) },
                )
            }
        }
    }
}

@Composable
private fun ListenOptionTile(
    option: LearnExerciseOption,
    isSelected: Boolean,
    isCorrect: Boolean,
    revealed: Boolean,
    onClick: () -> Unit,
) {
    val bgColor = when {
        revealed && isCorrect -> MaterialTheme.colorScheme.secondaryContainer
        revealed && isSelected && !isCorrect -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.background
    }
    val borderColor = when {
        revealed && isCorrect -> MaterialTheme.colorScheme.secondary
        revealed && isSelected && !isCorrect -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val textColor = when {
        revealed && isCorrect -> MaterialTheme.colorScheme.secondary
        revealed && isSelected && !isCorrect -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interactionSource = interactionSource, pressedScale = 0.985f, enabled = !revealed)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !revealed,
                onClick = onClick,
            ),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(if (revealed && (isCorrect || isSelected)) 1.5.dp else 1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = if (revealed) 9.dp else 11.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = borderColor.copy(alpha = if (revealed && (isCorrect || isSelected)) 0.18f else 0.10f),
                ) {
                    Text(
                        text = option.id.uppercase(),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                    )
                }
                Text(
                    text = option.labelVi,
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColor,
                    fontWeight = if (revealed && isCorrect) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
            if (revealed && option.nuanceNoteVi.isNotBlank()) {
                Text(
                    text = option.nuanceNoteVi,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 32.dp),
                )
            }
        }
    }
}

@Composable
private fun TypingExerciseBody(
    entry: LearnQueueEntry,
    accent: Accent,
    audioState: AudioPlaybackState,
    typedAnswer: String,
    hintsUsed: Int,
    grammarRetryPrompt: String?,
    outcome: LearnAnswerOutcome?,
    onPlayLearnAudio: (String, String?) -> Unit,
    onMuteAudio: () -> Unit,
    onTypedAnswerChange: (String) -> Unit,
    onRequestHint: () -> Unit,
    onSubmitTypedAnswer: () -> Unit,
    onGiveUpTypedAnswer: () -> Unit,
) {
    val isListenType = entry.effectiveType == LearnExerciseType.LISTEN_TYPE
    val isGuided = entry.effectiveType == LearnExerciseType.GUIDED_CLOZE
    val audioText = entry.item.audioText ?: entry.item.sentenceEn

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = if (isListenType) {
                "Nghe câu và gõ lại đúng cụm từ còn thiếu"
            } else {
                entry.item.contextPromptVi
            },
            style = MaterialTheme.typography.titleMedium.copy(lineHeight = 26.sp),
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (isListenType) {
            ListeningAudioRow(
                accent = accent,
                audioText = audioText,
                audioUrl = entry.item.audioUrl,
                audioState = audioState,
                showMuteButton = outcome == null,
                onPlayLearnAudio = onPlayLearnAudio,
                onMuteAudio = onMuteAudio,
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Text(
                text = entry.item.blankedSentenceEn,
                modifier = Modifier.padding(14.dp),
                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
                color = MaterialTheme.colorScheme.onSurface,
                fontStyle = FontStyle.Italic,
            )
        }

        if (isGuided || hintsUsed > 0) {
            val extraLetters = if (isGuided) hintsUsed else (hintsUsed - 1).coerceAtLeast(0)
            val mask = TypingEvaluator.buildGuidedMask(entry.item.expectedAnswer, extraLetters)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "GỢI Ý",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = mask,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.5.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        if (outcome == null) {
            OutlinedTextField(
                value = typedAnswer,
                onValueChange = onTypedAnswerChange,
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyLarge,
                singleLine = true,
                placeholder = {
                    Text(
                        text = "Gõ đúng dạng từ trong câu…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSubmitTypedAnswer() }),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.background,
                    unfocusedContainerColor = MaterialTheme.colorScheme.background,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = if (grammarRetryPrompt != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                ),
            )

            AnimatedVisibility(
                visible = grammarRetryPrompt != null,
                enter = NuanceMotion.expandEnter(),
                exit = NuanceMotion.collapseExit(),
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = grammarRetryPrompt.orEmpty(),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onRequestHint,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text("Gợi ý chữ")
                }
                TextButton(
                    onClick = onGiveUpTypedAnswer,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "Bỏ qua",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = onSubmitTypedAnswer,
                    enabled = typedAnswer.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text("Kiểm tra")
                }
            }
        }
    }
}

@Composable
private fun ContextualApplyBody(
    entry: LearnQueueEntry,
    accent: Accent,
    audioState: AudioPlaybackState,
    applySentence: String,
    isEvaluating: Boolean,
    applyError: String?,
    outcome: LearnAnswerOutcome?,
    onPlayLearnAudio: (String, String?) -> Unit,
    onApplySentenceChange: (String) -> Unit,
    onEvaluateApply: () -> Unit,
) {
    val card = entry.card.card
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = card.term,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            AccentAudioPill(
                accent = accent,
                text = card.term,
                audioState = audioState,
                onClick = { onPlayLearnAudio(card.term, null) },
            )
        }
        Text(
            text = "Tình huống: ${entry.item.contextPromptVi}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (outcome == null) {
            OutlinedTextField(
                value = applySentence,
                onValueChange = onApplySentenceChange,
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyMedium,
                minLines = 2,
                maxLines = 4,
                placeholder = {
                    Text(
                        text = "Viết câu tiếng Anh tự nhiên dùng “${card.term}”…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.background,
                    unfocusedContainerColor = MaterialTheme.colorScheme.background,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                ),
            )
            Button(
                onClick = onEvaluateApply,
                enabled = applySentence.isNotBlank() && !isEvaluating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                if (isEvaluating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Claude đang chấm câu…")
                } else {
                    NuanceIcon(
                        iconRes = NuanceIcons.Sparkles,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Chấm câu với AI")
                }
            }
            if (!applyError.isNullOrBlank()) {
                Text(
                    text = applyError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        } else {
            val feedback = outcome.applyFeedback
            if (feedback != null) {
                ApplyFeedbackBody(
                    feedback = feedback,
                    preferredAccent = accent,
                    audioState = audioState,
                    onPlayAudio = { text, _ -> onPlayLearnAudio(text, null) },
                    showRecommendedRating = ENABLE_LEARN_FSRS_OVERRIDE,
                )
            }
        }
    }
}

@Composable
private fun WritingFrameApplyBody(
    entry: LearnQueueEntry,
    accent: Accent,
    audioState: AudioPlaybackState,
    frameHintRevealed: Boolean,
    applySentence: String,
    isEvaluating: Boolean,
    applyError: String?,
    outcome: LearnAnswerOutcome?,
    onPlayLearnAudio: (String, String?) -> Unit,
    onRevealFrameHint: () -> Unit,
    onApplySentenceChange: (String) -> Unit,
    onEvaluateApply: () -> Unit,
) {
    val card = entry.card.card
    val isBlind = entry.effectiveType == LearnExerciseType.BLIND_FRAME_APPLY
    val showSkeleton = !isBlind || frameHintRevealed || outcome != null

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = if (isBlind) "PHẢN XẠ PHÒNG THI · ẨN KHUNG" else "VIẾT THEO KHUNG GỢI Ý",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isBlind) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
            if (card.cueVi.isNotBlank()) {
                Text(
                    text = "Mục tiêu: ${card.cueVi}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = entry.item.contextPromptVi,
                style = MaterialTheme.typography.titleMedium.copy(lineHeight = 26.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (showSkeleton) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "KHUNG CÂU XƯƠNG SỐNG",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = card.term,
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (card.nuanceVi.isNotBlank()) {
                        Text(
                            text = card.nuanceVi,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            OutlinedButton(
                onClick = onRevealFrameHint,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                NuanceIcon(
                    iconRes = NuanceIcons.Eye,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = "Hé lộ khung câu (giới hạn mức Khó)",
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }

        if (outcome == null) {
            OutlinedTextField(
                value = applySentence,
                onValueChange = onApplySentenceChange,
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                maxLines = 6,
                placeholder = {
                    Text(
                        text = "Viết 1 câu tiếng Anh học thuật hoàn chỉnh theo dữ liệu trên…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.background,
                    unfocusedContainerColor = MaterialTheme.colorScheme.background,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                ),
            )

            if (!applyError.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Text(
                        text = applyError,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Button(
                onClick = onEvaluateApply,
                enabled = applySentence.isNotBlank() && !isEvaluating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                if (isEvaluating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Đang chấm câu…")
                } else {
                    NuanceIcon(
                        iconRes = NuanceIcons.Sparkles,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Chấm Writing với AI")
                }
            }
        } else if (outcome.applyFeedback != null) {
            ApplyFeedbackBody(
                feedback = outcome.applyFeedback,
                preferredAccent = accent,
                audioState = audioState,
                onPlayAudio = { text, _ -> onPlayLearnAudio(text, null) },
                showRecommendedRating = ENABLE_LEARN_FSRS_OVERRIDE,
            )
        }
    }
}

@Composable
private fun ListeningAudioRow(
    accent: Accent,
    audioText: String,
    audioUrl: String?,
    audioState: AudioPlaybackState,
    showMuteButton: Boolean,
    onPlayLearnAudio: (String, String?) -> Unit,
    onMuteAudio: () -> Unit,
) {
    val playbackKey = AudioPlaybackState.keyFor(audioText, accent)
    val isLoading = audioState.loadingKey == playbackKey
    val isPlaying = audioState.playingKey == playbackKey
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = { onPlayLearnAudio(audioText, audioUrl) },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isPlaying) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primaryContainer,
                contentColor = if (isPlaying) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.primary,
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                NuanceIcon(
                    iconRes = if (isPlaying) NuanceIcons.AudioPlaying else NuanceIcons.Volume,
                    contentDescription = "Nghe câu",
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = if (isPlaying) "Đang phát (${accent.name})" else "Nghe câu (${accent.name})",
                style = MaterialTheme.typography.labelLarge,
            )
        }
        if (showMuteButton) {
            Spacer(modifier = Modifier.weight(1f))
            TextButton(
                onClick = onMuteAudio,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "Đang không bật loa",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AutoGradeBar(
    outcome: LearnAnswerOutcome,
    onToggleOverride: () -> Unit,
    onSelectOverrideRating: (Int) -> Unit,
    allowOverride: Boolean = ENABLE_LEARN_FSRS_OVERRIDE,
) {
    val gradeLabel = ratingLabel(outcome.rating)
    val badgeColor = when (outcome.rating) {
        1 -> MaterialTheme.colorScheme.error
        2 -> MaterialTheme.colorScheme.primary
        3 -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = if (allowOverride) 8.dp else 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Tự chấm:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (outcome.usedFramePeek) {
                            "$gradeLabel (xem khung)"
                        } else {
                            gradeLabel
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = badgeColor,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "· hẹn lại ${outcome.nextIntervalLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (allowOverride) {
                    TextButton(
                        onClick = onToggleOverride,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (outcome.isOverrideExpanded) "Đóng" else "Sửa mức",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = allowOverride && outcome.isOverrideExpanded,
            enter = NuanceMotion.expandEnter(),
            exit = NuanceMotion.collapseExit(),
        ) {
            FsrsRatingRow(
                previews = outcome.intervalPreviews,
                recommendedRating = outcome.rating,
                onSelectRating = onSelectOverrideRating,
            )
        }
    }
}

@Composable
private fun LearnSummaryCard(
    isWritingTrack: Boolean,
    learn: LearnSessionUiState,
    onContinueNextBatch: () -> Unit,
    onPracticeAllFrames: () -> Unit,
    onOpenAddWriting: () -> Unit,
    onGoToLookup: () -> Unit,
) {
    val total = learn.totalInitialCards.coerceAtLeast(1)
    EditorialCard(contentPadding = PaddingValues(22.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NuanceIcon(
                iconRes = NuanceIcons.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = "Xong phiên Learn!",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Đúng ngay lần đầu: ${learn.firstTryCorrectCount} / $total thẻ",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (learn.promotedWords.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "VỪA THĂNG BẬC",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        learn.promotedWords.forEach { word ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = word.term,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                MasteryStageBadge(
                                    stage = word.newStage,
                                    streak = 0,
                                    showStreakDots = false,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            if (learn.hasMoreDueAfterBatch) {
                Button(
                    onClick = onContinueNextBatch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text(
                        text = "Học tiếp ${learn.nextBatchCount.coerceAtLeast(1)} thẻ nữa",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            } else if (isWritingTrack) {
                Button(
                    onClick = onPracticeAllFrames,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text("Luyện thêm khung câu", style = MaterialTheme.typography.titleMedium)
                }
                OutlinedButton(
                    onClick = onOpenAddWriting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Thêm khung câu")
                }
            } else {
                Button(
                    onClick = onGoToLookup,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text("Sang tab Tra cứu", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlashcardSection(
    state: ReviewUiState,
    audioState: AudioPlaybackState,
    onRevealAnswer: () -> Unit,
    onSubmitRating: (Int) -> Unit,
    onPlayAudio: (String, Accent, String?) -> Unit,
    onGoToLookup: () -> Unit,
) {
    val haptics = rememberNuanceHaptics()
    val item = state.currentCard
    if (item == null) {
        ReviewEmptyCard(
            reviewedToday = state.reviewedToday,
            dailyCap = state.dailyCap,
            onGoToLookup = onGoToLookup,
        )
        return
    }
    val card = item.card
    val tags = card.tagsList()
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        EditorialCard(
            modifier = Modifier.animateContentSize(animationSpec = NuanceMotion.ExpandSpring),
            contentPadding = PaddingValues(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MasteryStageBadge(
                    stage = MasteryStage.fromApiValue(item.fsrsState?.masteryStage),
                    streak = item.fsrsState?.stageStreak ?: 0,
                )
                if (item.fsrsState != null && item.fsrsState.reps > 0) {
                    Text(
                        text = "Đã ôn ${item.fsrsState.reps} lần",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = card.cueVi,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    text = card.clozePrompt,
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontStyle = FontStyle.Italic,
                )
            }

            if (tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tags.forEach { TagChip(it) }
                }
            }

            AnimatedVisibility(
                visible = state.isAnswerRevealed,
                enter = NuanceMotion.expandEnter(),
                exit = NuanceMotion.collapseExit(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = card.term,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        IpaMetadataLine(
                            ipa = card.ipa,
                            metadata = "${card.partOfSpeech} · ${card.register}",
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccentAudioPill(
                            accent = Accent.US,
                            text = card.term,
                            audioState = audioState,
                            onClick = { onPlayAudio(card.term, Accent.US, card.id) },
                        )
                        AccentAudioPill(
                            accent = Accent.UK,
                            text = card.term,
                            audioState = audioState,
                            onClick = { onPlayAudio(card.term, Accent.UK, card.id) },
                        )
                    }
                    Text(
                        text = card.nuanceVi,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = "“${card.exampleEn}”",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontStyle = FontStyle.Italic,
                            )
                            Text(
                                text = card.exampleVi,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        AnimatedContent(
            targetState = state.isAnswerRevealed,
            transitionSpec = {
                (fadeIn(tween(220)) +
                    slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 4 }) togetherWith
                    (fadeOut(tween(140)) +
                        slideOutVertically(tween(180)) { -it / 6 }) using
                    SizeTransform(clip = false)
            },
            label = "reviewCtaSwap",
        ) { revealed ->
            if (!revealed) {
                val revealInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        haptics.softConfirm()
                        onRevealAnswer()
                    },
                    interactionSource = revealInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .pressScale(interactionSource = revealInteraction, pressedScale = 0.97f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    NuanceIcon(
                        iconRes = NuanceIcons.Eye,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Hiện đáp án", style = MaterialTheme.typography.titleMedium)
                }
            } else {
                FsrsRatingRow(
                    previews = state.intervalPreviews,
                    recommendedRating = null,
                    onSelectRating = onSubmitRating,
                )
            }
        }
    }
}

@Composable
private fun ManualApplySection(
    state: ReviewUiState,
    audioState: AudioPlaybackState,
    preferredAccent: Accent,
    onApplySentenceChange: (String) -> Unit,
    onEvaluateApply: () -> Unit,
    onSubmitRating: (Int) -> Unit,
    onPlayAudio: (String, Accent, String?) -> Unit,
    onGoToLookup: () -> Unit,
) {
    val item = state.currentCard
    if (item == null) {
        ReviewEmptyCard(
            reviewedToday = state.reviewedToday,
            dailyCap = state.dailyCap,
            onGoToLookup = onGoToLookup,
        )
        return
    }
    val card = item.card
    var lastApplyError by remember { mutableStateOf(state.applyError) }
    if (state.applyError != null) lastApplyError = state.applyError
    var lastFeedback by remember { mutableStateOf(state.applyFeedback) }
    if (state.applyFeedback != null) lastFeedback = state.applyFeedback

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        EditorialCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MasteryStageBadge(
                    stage = MasteryStage.fromApiValue(item.fsrsState?.masteryStage),
                    streak = item.fsrsState?.stageStreak ?: 0,
                )
                AccentAudioPill(
                    accent = preferredAccent,
                    text = card.term,
                    audioState = audioState,
                    onClick = { onPlayAudio(card.term, preferredAccent, card.id) },
                )
            }
            Text(
                text = card.term,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Tình huống: ${card.cueVi}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = state.applySentence,
                onValueChange = onApplySentenceChange,
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyMedium,
                minLines = 2,
                maxLines = 4,
                placeholder = {
                    Text(
                        text = "Đặt một câu tiếng Anh tự nhiên dùng “${card.term}”…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.background,
                    unfocusedContainerColor = MaterialTheme.colorScheme.background,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                ),
            )
            val evalEnabled = state.applySentence.isNotBlank() && !state.isEvaluating
            val evalInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = onEvaluateApply,
                enabled = evalEnabled,
                interactionSource = evalInteraction,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .pressScale(
                        interactionSource = evalInteraction,
                        pressedScale = 0.97f,
                        enabled = evalEnabled,
                    ),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                if (state.isEvaluating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Claude đang chấm câu…")
                } else {
                    NuanceIcon(
                        iconRes = NuanceIcons.Sparkles,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Chấm câu với AI", style = MaterialTheme.typography.titleSmall)
                }
            }
            AnimatedVisibility(
                visible = state.applyError != null,
                enter = NuanceMotion.expandEnter(),
                exit = NuanceMotion.collapseExit(),
            ) {
                Text(
                    text = lastApplyError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        AnimatedVisibility(
            visible = state.applyFeedback != null,
            enter = expandVertically(NuanceMotion.ExpandSpring) +
                fadeIn(tween(240)) +
                slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 8 },
            exit = NuanceMotion.collapseExit(),
        ) {
            val feedback = lastFeedback ?: return@AnimatedVisibility
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                EditorialCard(contentPadding = PaddingValues(14.dp)) {
                    ApplyFeedbackBody(
                        feedback = feedback,
                        preferredAccent = preferredAccent,
                        audioState = audioState,
                        onPlayAudio = { text, accent -> onPlayAudio(text, accent, null) },
                    )
                }
                FsrsRatingRow(
                    previews = state.intervalPreviews,
                    recommendedRating = feedback.recommendedRating,
                    onSelectRating = onSubmitRating,
                )
            }
        }
    }
}

@Composable
private fun ApplyFeedbackBody(
    feedback: ApplyEvaluateResponse,
    preferredAccent: Accent,
    audioState: AudioPlaybackState,
    onPlayAudio: (String, Accent) -> Unit,
    showRecommendedRating: Boolean = true,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = if (feedback.score >= 8.0) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
            ) {
                Text(
                    text = "${"%.1f".format(feedback.score).removeSuffix(".0")}/10",
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (feedback.score >= 8.0) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
            Column {
                Text(
                    text = feedback.verdict,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (showRecommendedRating) {
                    Text(
                        text = "Gợi ý mức ôn: ${ratingLabel(feedback.recommendedRating)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (feedback.diffBefore.isNotBlank() && feedback.diffAfter.isNotBlank() &&
            feedback.diffBefore != feedback.diffAfter
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = "GỢI Ý CHỈNH",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            text = "−  ${feedback.diffBefore}",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textDecoration = TextDecoration.LineThrough,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = "+  ${feedback.diffAfter}",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        Text(
            text = feedback.explanationVi,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "CÂU TỰ NHIÊN HƠN",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    AccentAudioPill(
                        accent = preferredAccent,
                        text = feedback.polishedEn,
                        audioState = audioState,
                        onClick = { onPlayAudio(feedback.polishedEn, preferredAccent) },
                    )
                }
                Text(
                    text = "“${feedback.polishedEn}”",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontStyle = FontStyle.Italic,
                )
            }
        }
    }
}

@Composable
private fun ReviewEmptyCard(
    reviewedToday: Int,
    dailyCap: Int,
    onGoToLookup: () -> Unit,
) {
    EditorialCard(contentPadding = PaddingValues(24.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NuanceIcon(
                iconRes = NuanceIcons.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(38.dp),
                tint = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = "Hôm nay nhẹ nhàng vậy là đủ",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (reviewedToday >= dailyCap) {
                    "Bạn đã chạm nhịp tối đa $dailyCap thẻ/ngày. Quay lại sáng mai lúc 07:00 AM nhé."
                } else {
                    "Kho FSRS hiện chưa có thẻ nào đến hạn. Thử tra thêm vài cụm từ hay hôm nay."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onGoToLookup,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text("Sang tab Tra cứu")
            }
        }
    }
}

@Composable
private fun FsrsRatingRow(
    previews: Map<Int, String>,
    recommendedRating: Int?,
    onSelectRating: (Int) -> Unit,
) {
    val options = listOf(
        1 to ("Quên" to MaterialTheme.colorScheme.error),
        2 to ("Khó" to MaterialTheme.colorScheme.primary),
        3 to ("Tốt" to MaterialTheme.colorScheme.secondary),
        4 to ("Dễ" to MaterialTheme.colorScheme.onSurface),
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "CHỌN NHỊP ÔN FSRS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (rating, labelColor) ->
                val (label, accentColor) = labelColor
                val isRecommended = recommendedRating == rating
                val interactionSource = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = { onSelectRating(rating) },
                    interactionSource = interactionSource,
                    modifier = Modifier
                        .weight(1f)
                        .pressScale(interactionSource = interactionSource, pressedScale = 0.96f),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(vertical = 10.dp, horizontal = 4.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isRecommended) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        contentColor = accentColor,
                    ),
                    border = BorderStroke(
                        width = if (isRecommended) 1.5.dp else 1.dp,
                        color = if (isRecommended) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                    ),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = if (isRecommended) "★ $label" else label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isRecommended) MaterialTheme.colorScheme.secondary else accentColor,
                        )
                        Text(
                            text = previews[rating] ?: "—",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun exerciseBadgeLabel(type: LearnExerciseType): String = when (type) {
    LearnExerciseType.LISTEN_CHOICE -> "NGHE NHẬN DIỆN"
    LearnExerciseType.GUIDED_CLOZE -> "ĐIỀN CÓ GỢI Ý"
    LearnExerciseType.TYPING_CLOZE -> "TỰ GÕ NGỮ CẢNH"
    LearnExerciseType.LISTEN_TYPE -> "NGHE CHÉP"
    LearnExerciseType.CONTEXTUAL_APPLY -> "TỰ ĐẶT CÂU"
    LearnExerciseType.FRAME_CLOZE -> "ĐIỀN KHỚP KHUNG"
    LearnExerciseType.GUIDED_FRAME_APPLY -> "VIẾT THEO KHUNG"
    LearnExerciseType.BLIND_FRAME_APPLY -> "PHẢN XẠ WRITING"
}

private fun ratingLabel(rating: Int): String = when (rating) {
    1 -> "Quên"
    2 -> "Khó"
    3 -> "Tốt"
    4 -> "Dễ"
    else -> "Tốt"
}
