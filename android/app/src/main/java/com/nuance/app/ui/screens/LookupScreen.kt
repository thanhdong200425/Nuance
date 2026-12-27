package com.nuance.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuance.app.data.audio.AudioPlaybackState
import com.nuance.app.data.model.Accent
import com.nuance.app.data.model.LookupCandidate
import com.nuance.app.data.model.LookupMode
import com.nuance.app.data.model.LookupResponse
import com.nuance.app.ui.LookupUiState
import com.nuance.app.ui.components.ComparisonCallout
import com.nuance.app.ui.components.EditorialCard
import com.nuance.app.ui.components.LiquidSegmentedControl
import com.nuance.app.ui.components.LookupCandidateCard
import com.nuance.app.ui.components.ModeBadge
import com.nuance.app.ui.components.NuanceIcon
import com.nuance.app.ui.components.NuanceIcons
import com.nuance.app.ui.components.NuanceMotion
import com.nuance.app.ui.components.SituationSentenceCard
import com.nuance.app.ui.components.pressScale
import com.nuance.app.ui.components.rememberNuanceHaptics

private val QuickExamples = listOf(
    "sự tiện lợi trong tiếng anh là gì",
    "tình huống: muốn từ chối lịch sự cuộc họp vì trùng lịch",
    "low-hanging fruit nghĩa và sắc thái thật sự là gì",
)

private sealed interface LookupBodyKey {
    data object Loading : LookupBodyKey
    data class Error(val message: String) : LookupBodyKey
    data class Result(val id: String) : LookupBodyKey
    data object Idle : LookupBodyKey
}

private fun lookupBodyKey(state: LookupUiState): LookupBodyKey = when {
    state.isLoading -> LookupBodyKey.Loading
    state.error != null -> LookupBodyKey.Error(state.error)
    state.result != null -> LookupBodyKey.Result(state.result.id)
    else -> LookupBodyKey.Idle
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LookupScreen(
    state: LookupUiState,
    audioState: AudioPlaybackState,
    onQueryChange: (String) -> Unit,
    onSubmitQuery: (String) -> Unit,
    onClear: () -> Unit,
    onToggleAccent: (Accent) -> Unit,
    onOpenHistory: (LookupResponse) -> Unit,
    onSaveCandidate: (LookupCandidate, String) -> Unit,
    onPlayAudio: (String, Accent) -> Unit,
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
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Nuance",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Tra cách diễn đạt theo ngữ cảnh & sắc thái",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AccentSegmentedToggle(
                    selected = state.preferredAccent,
                    onSelect = onToggleAccent,
                )
            }
        }

        item(key = "search") {
            val canSubmit = state.query.isNotBlank() && !state.isLoading
            val submitBg by animateColorAsState(
                targetValue = if (state.query.isNotBlank()) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                animationSpec = NuanceMotion.ColorSpec,
                label = "lookupSubmitBg",
            )
            val submitTint by animateColorAsState(
                targetValue = if (state.query.isNotBlank()) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = NuanceMotion.ColorSpec,
                label = "lookupSubmitTint",
            )
            val submitInteraction = remember { MutableInteractionSource() }

            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyMedium,
                placeholder = {
                    Text(
                        text = "Ý niệm, tình huống giao tiếp, hoặc cụm Anh…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    NuanceIcon(
                        iconRes = NuanceIcons.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 6.dp),
                    ) {
                        AnimatedVisibility(
                            visible = state.query.isNotEmpty(),
                            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.75f, animationSpec = tween(160)),
                            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.75f, animationSpec = tween(120)),
                        ) {
                            IconButton(
                                onClick = onClear,
                                modifier = Modifier.size(32.dp),
                            ) {
                                NuanceIcon(
                                    iconRes = NuanceIcons.Close,
                                    contentDescription = "Xóa",
                                    modifier = Modifier.size(17.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .size(34.dp)
                                .pressScale(
                                    interactionSource = submitInteraction,
                                    pressedScale = 0.92f,
                                    enabled = canSubmit,
                                )
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = submitInteraction,
                                    indication = LocalIndication.current,
                                    enabled = canSubmit,
                                    onClick = {
                                        haptics.boundaryTick()
                                        onSubmitQuery(state.query)
                                    },
                                ),
                            shape = CircleShape,
                            color = submitBg,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                NuanceIcon(
                                    iconRes = NuanceIcons.ArrowRight,
                                    contentDescription = "Tra cứu",
                                    modifier = Modifier.size(17.dp),
                                    tint = submitTint,
                                )
                            }
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (canSubmit) {
                            onSubmitQuery(state.query)
                        }
                    },
                ),
            )
        }

        item(key = "lookup_body") {
            AnimatedContent(
                targetState = state,
                contentKey = ::lookupBodyKey,
                transitionSpec = { NuanceMotion.contentStateTransition() },
                label = "lookupBody",
            ) { bodyState ->
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    when {
                        bodyState.isLoading -> {
                            EditorialCard {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Đang phân tích sắc thái…",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "Claude Haiku 5.5 đang chọn cách diễn đạt tự nhiên nhất.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        bodyState.error != null -> {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
                            ) {
                                Text(
                                    text = bodyState.error,
                                    modifier = Modifier.padding(14.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }

                        bodyState.result != null -> {
                            val result = bodyState.result
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                ModeBadge(mode = result.mode)
                                Text(
                                    text = "${result.candidates.size} gợi ý đắt giá",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            if (result.mode == LookupMode.VI_SITUATION && !result.situationSentences.isNullOrEmpty()) {
                                result.situationSentences.forEach { sentence ->
                                    SituationSentenceCard(
                                        situation = sentence,
                                        preferredAccent = bodyState.preferredAccent,
                                        audioState = audioState,
                                        onPlayAudio = onPlayAudio,
                                    )
                                }
                            }

                            ComparisonCallout(noteVi = result.comparisonNoteVi)

                            if (result.mode == LookupMode.VI_SITUATION && result.candidates.isNotEmpty()) {
                                Text(
                                    text = "CỤM TỪ ĐÁNG LƯU",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }

                            result.candidates.forEach { candidate ->
                                LookupCandidateCard(
                                    candidate = candidate,
                                    isSaved = candidate.term.trim().lowercase() in bodyState.savedTerms,
                                    audioState = audioState,
                                    onSave = { onSaveCandidate(candidate, result.query) },
                                    onPlayAudio = onPlayAudio,
                                )
                            }
                        }

                        else -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "THỬ TRA NHANH",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    QuickExamples.forEach { sample ->
                                        val chipInteraction = remember { MutableInteractionSource() }
                                        Surface(
                                            modifier = Modifier
                                                .pressScale(
                                                    interactionSource = chipInteraction,
                                                    pressedScale = 0.97f,
                                                )
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable(
                                                    interactionSource = chipInteraction,
                                                    indication = LocalIndication.current,
                                                    onClick = { onSubmitQuery(sample) },
                                                ),
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        ) {
                                            Text(
                                                text = sample,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }

                            if (bodyState.recentLookups.isNotEmpty()) {
                                Text(
                                    text = "TRA GẦN ĐÂY (OFFLINE)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                                bodyState.recentLookups.forEach { historyItem ->
                                    EditorialCard(
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                        onClick = { onOpenHistory(historyItem) },
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            NuanceIcon(
                                                iconRes = NuanceIcons.History,
                                                contentDescription = null,
                                                modifier = Modifier.size(17.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Text(
                                                    text = historyItem.query,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = historyItem.candidates.take(3).joinToString(" · ") { it.term },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(4.dp)) }
    }
}

private val AccentOptions = listOf(Accent.US, Accent.UK)

@Composable
private fun AccentSegmentedToggle(
    selected: Accent,
    onSelect: (Accent) -> Unit,
) {
    LiquidSegmentedControl(
        items = AccentOptions,
        selectedItem = selected,
        onSelect = onSelect,
        labelOf = { if (it == Accent.US) "US" else "UK" },
        modifier = Modifier.width(84.dp),
        trackShape = CircleShape,
        thumbShape = CircleShape,
        trackPadding = 3.dp,
        textStyle = MaterialTheme.typography.labelSmall,
        itemPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
    )
}
