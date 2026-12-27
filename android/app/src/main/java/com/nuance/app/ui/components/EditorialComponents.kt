package com.nuance.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuance.app.data.audio.AudioPlaybackState
import com.nuance.app.data.model.Accent
import com.nuance.app.data.model.LookupCandidate
import com.nuance.app.data.model.LookupMode
import com.nuance.app.data.model.MasteryStage
import com.nuance.app.data.model.SituationSentence

private val EditorialCardShape = RoundedCornerShape(20.dp)

@Composable
fun EditorialCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = EditorialCardShape
    val clickModifier = if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Modifier
            .pressScale(interactionSource = interactionSource, pressedScale = 0.985f)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            )
    } else {
        Modifier
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(clickModifier),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
fun ModeBadge(mode: LookupMode, modifier: Modifier = Modifier) {
    val label = when (mode) {
        LookupMode.VI_CONCEPT -> "KHÁI NIỆM VIỆT → ANH"
        LookupMode.VI_SITUATION -> "TÌNH HUỐNG GIAO TIẾP"
        LookupMode.EN_EXPLAIN -> "GIẢI THÍCH CỤM ANH"
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun MasteryStageBadge(
    stage: MasteryStage,
    streak: Int,
    modifier: Modifier = Modifier,
    showStreakDots: Boolean = true,
) {
    val (bg, fg) = when (stage) {
        MasteryStage.PASSIVE -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        MasteryStage.PROMPTED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        MasteryStage.ACTIVE -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
    }
    val clampedStreak = streak.coerceIn(0, 2)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Text(
                text = stage.labelVi,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold,
            )
            if (showStreakDots && stage != MasteryStage.ACTIVE) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(2) { index ->
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(if (index < clampedStreak) fg else fg.copy(alpha = 0.25f)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TagChip(tag: String, modifier: Modifier = Modifier) {
    val clean = tag.trim().removePrefix("#")
    if (clean.isEmpty()) return
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text = "#$clean",
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private enum class AudioPillIconState { IDLE, LOADING, PLAYING }

@Composable
fun AccentAudioPill(
    accent: Accent,
    text: String,
    audioState: AudioPlaybackState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberNuanceHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val key = AudioPlaybackState.keyFor(text, accent)
    val isLoading = audioState.loadingKey == key
    val isPlaying = audioState.playingKey == key
    val iconState = when {
        isLoading -> AudioPillIconState.LOADING
        isPlaying -> AudioPillIconState.PLAYING
        else -> AudioPillIconState.IDLE
    }
    val label = if (accent == Accent.UK) "UK" else "US"

    val bgColor by animateColorAsState(
        targetValue = if (isPlaying) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        animationSpec = NuanceMotion.ColorSpec,
        label = "audioPillBg",
    )
    val fgColor by animateColorAsState(
        targetValue = if (isPlaying) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = NuanceMotion.ColorSpec,
        label = "audioPillFg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isPlaying) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        } else {
            Color.Transparent
        },
        animationSpec = NuanceMotion.ColorSpec,
        label = "audioPillBorder",
    )

    Surface(
        modifier = modifier
            .pressScale(
                interactionSource = interactionSource,
                pressedScale = 0.94f,
                enabled = !isLoading,
            )
            .clip(RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = !isLoading,
                onClick = {
                    haptics.boundaryTick()
                    onClick()
                },
            ),
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AnimatedContent(
                targetState = iconState,
                transitionSpec = {
                    (fadeIn(tween(160)) + scaleIn(initialScale = 0.72f, animationSpec = tween(180))) togetherWith
                        (fadeOut(tween(120)) + scaleOut(targetScale = 0.72f, animationSpec = tween(120))) using
                        SizeTransform(clip = false)
                },
                label = "audioPillIcon",
            ) { state ->
                when (state) {
                    AudioPillIconState.LOADING -> CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.6.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    AudioPillIconState.PLAYING -> {
                        val pulseTransition = rememberInfiniteTransition(label = "audioPlayingPulse")
                        val pulseScale by pulseTransition.animateFloat(
                            initialValue = 1f,
                            targetValue = 1.12f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 520),
                                repeatMode = RepeatMode.Reverse,
                            ),
                            label = "audioPulseScale",
                        )
                        NuanceIcon(
                            iconRes = NuanceIcons.AudioPlaying,
                            contentDescription = "Nghe giọng $label",
                            modifier = Modifier
                                .size(14.dp)
                                .graphicsLayer {
                                    scaleX = pulseScale
                                    scaleY = pulseScale
                                },
                            tint = fgColor,
                        )
                    }

                    AudioPillIconState.IDLE -> NuanceIcon(
                        iconRes = NuanceIcons.Volume,
                        contentDescription = "Nghe giọng $label",
                        modifier = Modifier.size(14.dp),
                        tint = fgColor,
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun SaveCandidateButton(
    isSaved: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberNuanceHaptics()
    val interactionSource = remember { MutableInteractionSource() }

    val bgColor by animateColorAsState(
        targetValue = if (isSaved) {
            MaterialTheme.colorScheme.secondary
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        animationSpec = NuanceMotion.ColorSpec,
        label = "saveBtnBg",
    )
    val fgColor by animateColorAsState(
        targetValue = if (isSaved) {
            MaterialTheme.colorScheme.onSecondary
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = NuanceMotion.ColorSpec,
        label = "saveBtnFg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSaved) {
            Color.Transparent
        } else {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        },
        animationSpec = NuanceMotion.ColorSpec,
        label = "saveBtnBorder",
    )

    Surface(
        modifier = modifier
            .pressScale(
                interactionSource = interactionSource,
                pressedScale = 0.94f,
                enabled = !isSaved,
            )
            .clip(RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = !isSaved,
                onClick = {
                    haptics.softConfirm()
                    onClick()
                },
            ),
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        AnimatedContent(
            targetState = isSaved,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(initialScale = 0.88f, animationSpec = tween(200))) togetherWith
                    (fadeOut(tween(120)) + scaleOut(targetScale = 0.88f, animationSpec = tween(120))) using
                    SizeTransform(clip = false)
            },
            label = "saveBtnContent",
        ) { saved ->
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                NuanceIcon(
                    iconRes = if (saved) NuanceIcons.Check else NuanceIcons.BookmarkPlus,
                    contentDescription = if (saved) "Đã lưu" else "Lưu thẻ",
                    modifier = Modifier.size(15.dp),
                    tint = fgColor,
                )
                Text(
                    text = if (saved) "Đã lưu" else "Lưu",
                    style = MaterialTheme.typography.labelLarge,
                    color = fgColor,
                )
            }
        }
    }
}

@Composable
fun ComparisonCallout(
    noteVi: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary),
            )
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "SO SÁNH SẮC THÁI",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = noteVi,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
fun IpaMetadataLine(
    ipa: String,
    metadata: String,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    val annotated = remember(ipa, metadata) {
        buildAnnotatedString {
            pushStyle(SpanStyle(fontFamily = FontFamily.SansSerif))
            append(ipa)
            pop()
            if (metadata.isNotBlank()) {
                append(" · ")
                append(metadata)
            }
        }
    }
    Text(
        text = annotated,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LookupCandidateCard(
    candidate: LookupCandidate,
    isSaved: Boolean,
    audioState: AudioPlaybackState,
    onSave: () -> Unit,
    onPlayAudio: (text: String, accent: Accent) -> Unit,
    modifier: Modifier = Modifier,
) {
    EditorialCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = candidate.term,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IpaMetadataLine(
                    ipa = candidate.ipa,
                    metadata = candidate.partOfSpeech,
                )
            }
            SaveCandidateButton(
                isSaved = isSaved,
                onClick = onSave,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            ) {
                Text(
                    text = candidate.register,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            AccentAudioPill(
                accent = Accent.US,
                text = candidate.term,
                audioState = audioState,
                onClick = { onPlayAudio(candidate.term, Accent.US) },
            )
            AccentAudioPill(
                accent = Accent.UK,
                text = candidate.term,
                audioState = audioState,
                onClick = { onPlayAudio(candidate.term, Accent.UK) },
            )
        }

        Text(
            text = candidate.nuanceVi,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "“${candidate.exampleEn}”",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontStyle = FontStyle.Italic,
                )
                Text(
                    text = candidate.exampleVi,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (candidate.suggestedTags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                candidate.suggestedTags.forEach { TagChip(it) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SituationSentenceCard(
    situation: SituationSentence,
    preferredAccent: Accent,
    audioState: AudioPlaybackState,
    onPlayAudio: (text: String, accent: Accent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val toneLabel = when (situation.tone.lowercase()) {
        "casual" -> "THÂN MẬT"
        "work" -> "CÔNG VIỆC"
        "concise" -> "NGẮN GỌN"
        else -> situation.tone.uppercase()
    }
    val highlightBg = MaterialTheme.colorScheme.primaryContainer
    val highlightFg = MaterialTheme.colorScheme.primary

    val annotated = remember(situation.sentenceEn, situation.highlightedPhrases, highlightBg, highlightFg) {
        buildAnnotatedString {
            append(situation.sentenceEn)
            situation.highlightedPhrases.forEach { phrase ->
                val target = phrase.trim()
                if (target.isEmpty()) return@forEach
                val idx = situation.sentenceEn.indexOf(target, ignoreCase = true)
                if (idx >= 0) {
                    addStyle(
                        style = SpanStyle(
                            color = highlightFg,
                            background = highlightBg,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        start = idx,
                        end = idx + target.length,
                    )
                }
            }
        }
    }

    EditorialCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
                Text(
                    text = toneLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            AccentAudioPill(
                accent = preferredAccent,
                text = situation.sentenceEn,
                audioState = audioState,
                onClick = { onPlayAudio(situation.sentenceEn, preferredAccent) },
            )
        }
        Text(
            text = annotated,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = situation.sentenceVi,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (situation.highlightedPhrases.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                situation.highlightedPhrases.forEach { phrase ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            NuanceIcon(
                                iconRes = NuanceIcons.Sparkles,
                                contentDescription = null,
                                modifier = Modifier.size(11.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = phrase,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}
