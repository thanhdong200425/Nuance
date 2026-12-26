package com.nuance.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.nuance.app.data.model.SituationSentence

@Composable
fun EditorialCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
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

@Composable
fun AccentAudioPill(
    accent: Accent,
    text: String,
    audioState: AudioPlaybackState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val key = AudioPlaybackState.keyFor(text, accent)
    val isLoading = audioState.loadingKey == key
    val isPlaying = audioState.playingKey == key
    val label = if (accent == Accent.UK) "UK" else "US"

    val bgColor = if (isPlaying) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val fgColor = if (isPlaying) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val border = if (isPlaying) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
    } else {
        null
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(enabled = !isLoading, onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = border,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.6.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                NuanceIcon(
                    iconRes = if (isPlaying) NuanceIcons.AudioPlaying else NuanceIcons.Volume,
                    contentDescription = "Nghe giọng $label",
                    modifier = Modifier.size(14.dp),
                    tint = fgColor,
                )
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
    val bgColor = if (isSaved) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val fgColor = if (isSaved) {
        MaterialTheme.colorScheme.onSecondary
    } else {
        MaterialTheme.colorScheme.primary
    }
    val border = if (isSaved) {
        null
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(enabled = !isSaved, onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = border,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            NuanceIcon(
                iconRes = if (isSaved) NuanceIcons.Check else NuanceIcons.BookmarkPlus,
                contentDescription = if (isSaved) "Đã lưu" else "Lưu thẻ",
                modifier = Modifier.size(15.dp),
                tint = fgColor,
            )
            Text(
                text = if (isSaved) "Đã lưu" else "Lưu",
                style = MaterialTheme.typography.labelLarge,
                color = fgColor,
            )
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
    val annotated = buildAnnotatedString {
        pushStyle(SpanStyle(fontFamily = FontFamily.SansSerif))
        append(ipa)
        pop()
        if (metadata.isNotBlank()) {
            append(" · ")
            append(metadata)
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

    val annotated = buildAnnotatedString {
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
