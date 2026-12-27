package com.nuance.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.nuance.app.data.audio.AudioPlaybackState
import com.nuance.app.data.model.Accent
import com.nuance.app.ui.ReviewTabMode
import com.nuance.app.ui.ReviewUiState
import com.nuance.app.ui.components.AccentAudioPill
import com.nuance.app.ui.components.EditorialCard
import com.nuance.app.ui.components.IpaMetadataLine
import com.nuance.app.ui.components.LiquidSegmentedControl
import com.nuance.app.ui.components.NuanceIcon
import com.nuance.app.ui.components.NuanceIcons
import com.nuance.app.ui.components.NuanceMotion
import com.nuance.app.ui.components.TagChip
import com.nuance.app.ui.components.pressScale
import com.nuance.app.ui.components.rememberNuanceHaptics

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReviewScreen(
    state: ReviewUiState,
    audioState: AudioPlaybackState,
    preferredAccent: Accent,
    onModeChange: (ReviewTabMode) -> Unit,
    onRevealAnswer: () -> Unit,
    onApplySentenceChange: (String) -> Unit,
    onEvaluateApply: () -> Unit,
    onSubmitRating: (Int) -> Unit,
    onPlayAudio: (String, Accent, String?) -> Unit,
    onGoToLookup: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val haptics = rememberNuanceHaptics()

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 108.dp),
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

        item(key = "review_mode_toggle") {
            ReviewModeToggle(
                selected = state.mode,
                onSelect = onModeChange,
            )
        }

        item(key = "review_body") {
            AnimatedContent(
                targetState = state,
                contentKey = { it.currentCard?.card?.id to it.mode },
                transitionSpec = {
                    val movingForward = when {
                        targetState.mode != initialState.mode -> targetState.mode == ReviewTabMode.APPLY
                        else -> true
                    }
                    NuanceMotion.directionalSlideFade(movingForward = movingForward, slideFraction = 0.10f)
                },
                label = "reviewCardAndMode",
            ) { pageState ->
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val item = pageState.currentCard
                    if (item == null) {
                        EditorialCard(
                            contentPadding = PaddingValues(24.dp),
                        ) {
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
                                    text = if (pageState.reviewedToday >= pageState.dailyCap) {
                                        "Bạn đã chạm nhịp tối đa ${pageState.dailyCap} thẻ/ngày. Quay lại sáng mai lúc 07:00 AM nhé."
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
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                    ),
                                ) {
                                    Text("Sang tab Tra cứu")
                                }
                            }
                        }
                    } else if (pageState.mode == ReviewTabMode.QUICK) {
                        val card = item.card
                        val tags = card.tagsList()
                        EditorialCard(
                            modifier = Modifier.animateContentSize(animationSpec = NuanceMotion.ExpandSpring),
                            contentPadding = PaddingValues(20.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        text = "TẦNG 1 · NHỚ NHANH / CLOZE",
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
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
                                visible = pageState.isAnswerRevealed,
                                enter = NuanceMotion.expandEnter(),
                                exit = NuanceMotion.collapseExit(),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        modifier = Modifier.padding(vertical = 4.dp),
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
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
                            targetState = pageState.isAnswerRevealed,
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
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                    ),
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
                                    previews = pageState.intervalPreviews,
                                    recommendedRating = null,
                                    onSelectRating = { rating ->
                                        haptics.softConfirm()
                                        onSubmitRating(rating)
                                    },
                                )
                            }
                        }
                    } else {
                        // APPLY mode (Tier 2)
                        val card = item.card
                        var lastApplyError by remember { mutableStateOf(pageState.applyError) }
                        if (pageState.applyError != null) {
                            lastApplyError = pageState.applyError
                        }
                        var lastFeedback by remember { mutableStateOf(pageState.applyFeedback) }
                        if (pageState.applyFeedback != null) {
                            lastFeedback = pageState.applyFeedback
                        }

                        EditorialCard(contentPadding = PaddingValues(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text = "TẦNG 2 · TỰ ĐẶT CÂU (APPLY)",
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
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
                                value = pageState.applySentence,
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
                            val evalEnabled = pageState.applySentence.isNotBlank() && !pageState.isEvaluating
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
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                ),
                            ) {
                                if (pageState.isEvaluating) {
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
                                visible = pageState.applyError != null,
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
                            visible = pageState.applyFeedback != null,
                            enter = expandVertically(NuanceMotion.ExpandSpring) +
                                fadeIn(tween(240)) +
                                slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 8 },
                            exit = NuanceMotion.collapseExit(),
                        ) {
                            val feedback = lastFeedback ?: return@AnimatedVisibility
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                EditorialCard(contentPadding = PaddingValues(14.dp)) {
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
                                            Text(
                                                text = "Gợi ý mức ôn: ${ratingLabel(feedback.recommendedRating)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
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
                                                    onClick = { onPlayAudio(feedback.polishedEn, preferredAccent, null) },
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

                                FsrsRatingRow(
                                    previews = pageState.intervalPreviews,
                                    recommendedRating = feedback.recommendedRating,
                                    onSelectRating = { rating ->
                                        haptics.softConfirm()
                                        onSubmitRating(rating)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "review_bottom_spacer") { Spacer(modifier = Modifier.height(4.dp)) }
    }
}

private val ReviewModeOptions = listOf(ReviewTabMode.QUICK, ReviewTabMode.APPLY)

@Composable
private fun ReviewModeToggle(
    selected: ReviewTabMode,
    onSelect: (ReviewTabMode) -> Unit,
) {
    LiquidSegmentedControl(
        items = ReviewModeOptions,
        selectedItem = selected,
        onSelect = onSelect,
        labelOf = { mode ->
            if (mode == ReviewTabMode.QUICK) "Ôn nhanh (Cloze)" else "Thực hành (Apply)"
        },
        modifier = Modifier.fillMaxWidth(),
        trackShape = RoundedCornerShape(14.dp),
        thumbShape = RoundedCornerShape(10.dp),
        trackPadding = 4.dp,
        thumbBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
    )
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

private fun ratingLabel(rating: Int): String = when (rating) {
    1 -> "Quên"
    2 -> "Khó"
    3 -> "Tốt"
    4 -> "Dễ"
    else -> "Tốt"
}
