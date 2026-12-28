package com.nuance.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuance.app.data.audio.AudioPlaybackState
import com.nuance.app.data.fsrs.FsrsScheduler
import com.nuance.app.data.local.CardWithFsrs
import com.nuance.app.data.model.Accent
import com.nuance.app.data.model.CardType
import com.nuance.app.data.model.MasteryStage
import com.nuance.app.ui.CardTypeFilter
import com.nuance.app.ui.VaultUiState
import com.nuance.app.ui.components.AccentAudioPill
import com.nuance.app.ui.components.EditorialCard
import com.nuance.app.ui.components.IpaMetadataLine
import com.nuance.app.ui.components.LiquidScrollableTagBar
import com.nuance.app.ui.components.MasteryStageBadge
import com.nuance.app.ui.components.NuanceIcon
import com.nuance.app.ui.components.NuanceIcons
import com.nuance.app.ui.components.TagChip
import java.time.Duration
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VaultScreen(
    state: VaultUiState,
    audioState: AudioPlaybackState,
    preferredAccent: Accent,
    onSearchChange: (String) -> Unit,
    onSelectTag: (String?) -> Unit,
    onOpenCard: (String?) -> Unit,
    onPlayAudio: (String, Accent, String?) -> Unit,
    onPracticeApply: (String) -> Unit,
    onDeleteCard: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    onSelectCardType: (CardTypeFilter) -> Unit = {},
    onOpenAddWriting: () -> Unit = {},
) {
    val now = remember(state.cards, state.dueCount) { Instant.now() }
    val tagItems = remember(state.availableTags) {
        listOf(null to "Tất cả") + state.availableTags.map { it to "#$it" }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "vault_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Kho từ",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "${state.totalCount} thẻ đã lưu · ${state.dueCount} đến hạn ôn hôm nay",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = onOpenAddWriting,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "+ Writing",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        item(key = "vault_type_filter") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CardTypeFilter.entries.forEach { filter ->
                    val isSelected = state.cardTypeFilter == filter
                    val pillShape = RoundedCornerShape(999.dp)
                    Box(
                        modifier = Modifier
                            .height(32.dp)
                            .clip(pillShape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surface,
                                pillShape,
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outlineVariant,
                                shape = pillShape,
                            )
                            .semantics {
                                role = Role.Tab
                                selected = isSelected
                            }
                            .clickable { onSelectCardType(filter) }
                            .padding(horizontal = 13.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = filter.labelVi,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.background
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        item(key = "vault_search") {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyMedium,
                placeholder = {
                    Text(
                        text = "Lọc trong kho từ, sắc thái, ví dụ…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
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
                    AnimatedVisibility(
                        visible = state.searchQuery.isNotEmpty(),
                        enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.75f, animationSpec = tween(160)),
                        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.75f, animationSpec = tween(120)),
                    ) {
                        IconButton(onClick = { onSearchChange("") }) {
                            NuanceIcon(
                                iconRes = NuanceIcons.Close,
                                contentDescription = "Xóa lọc",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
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
            )
        }

        if (state.availableTags.isNotEmpty()) {
            item(key = "vault_tags") {
                LiquidScrollableTagBar(
                    items = tagItems,
                    selectedKey = state.selectedTag,
                    onSelect = onSelectTag,
                )
            }
        }

        if (state.cards.isEmpty()) {
            item(key = "vault_empty") {
                EditorialCard(contentPadding = PaddingValues(24.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NuanceIcon(
                            iconRes = NuanceIcons.VaultBook,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (state.totalCount == 0) {
                                "Kho từ chưa có thẻ nào"
                            } else {
                                "Không tìm thấy thẻ phù hợp"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (state.totalCount == 0) {
                                "Tra cứu ở tab Tra cứu hoặc bôi đen chữ ở bất kỳ app nào rồi chọn “Tra với Nuance” để lưu 1 chạm."
                            } else {
                                "Thử đổi từ khóa hoặc chọn tag khác."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(
                items = state.cards,
                key = { it.card.id },
            ) { item ->
                VaultCardRow(
                    item = item,
                    now = now,
                    preferredAccent = preferredAccent,
                    audioState = audioState,
                    onClick = { onOpenCard(item.card.id) },
                    onPlayAudio = { onPlayAudio(item.card.term, preferredAccent, item.card.id) },
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(200),
                        placementSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
                        fadeOutSpec = tween(160),
                    ),
                )
            }
        }

        item(key = "vault_bottom_spacer") { Spacer(modifier = Modifier.height(4.dp)) }
    }

    val selected = state.selectedCard
    if (selected != null) {
        ModalBottomSheet(
            onDismissRequest = { onOpenCard(null) },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        val isFrame = CardType.fromApiValue(selected.card.cardType) == CardType.FRAME
                        if (isFrame && selected.card.cueVi.isNotBlank()) {
                            Text(
                                text = "WRITING · ${selected.card.cueVi}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(
                            text = selected.card.term,
                            style = if (isFrame) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        IpaMetadataLine(
                            ipa = selected.card.ipa,
                            metadata = "${selected.card.partOfSpeech} · ${selected.card.register}",
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DueStatusBadge(item = selected, now = now)
                        MasteryStageBadge(
                            stage = MasteryStage.fromApiValue(selected.fsrsState?.masteryStage),
                            streak = selected.fsrsState?.stageStreak ?: 0,
                        )
                    }
                }

                if (CardType.fromApiValue(selected.card.cardType) == CardType.VOCAB) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccentAudioPill(
                            accent = Accent.US,
                            text = selected.card.term,
                            audioState = audioState,
                            onClick = { onPlayAudio(selected.card.term, Accent.US, selected.card.id) },
                        )
                        AccentAudioPill(
                            accent = Accent.UK,
                            text = selected.card.term,
                            audioState = audioState,
                            onClick = { onPlayAudio(selected.card.term, Accent.UK, selected.card.id) },
                        )
                    }
                }

                Text(
                    text = selected.card.nuanceVi,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "“${selected.card.exampleEn}”",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontStyle = FontStyle.Italic,
                        )
                        Text(
                            text = selected.card.exampleVi,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Text(
                    text = "Gợi nhớ: ${selected.card.cueVi}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                val tags = selected.card.tagsList()
                if (tags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        tags.forEach { TagChip(it) }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { onPracticeApply(selected.card.id) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                        ),
                    ) {
                        NuanceIcon(
                            iconRes = NuanceIcons.Sparkles,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Luyện Apply")
                    }
                    OutlinedButton(
                        onClick = { onDeleteCard(selected.card.id, selected.card.term) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    ) {
                        NuanceIcon(
                            iconRes = NuanceIcons.Trash,
                            contentDescription = "Xóa thẻ",
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Xóa")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VaultCardRow(
    item: CardWithFsrs,
    now: Instant,
    preferredAccent: Accent,
    audioState: AudioPlaybackState,
    onClick: () -> Unit,
    onPlayAudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val card = item.card
    val tags = card.tagsList()
    val isFrame = CardType.fromApiValue(card.cardType) == CardType.FRAME
    EditorialCard(modifier = modifier, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (isFrame) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "Writing · ${card.cueVi}",
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = card.term,
                    style = if (isFrame) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = if (isFrame) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!isFrame) {
                    IpaMetadataLine(
                        ipa = card.ipa,
                        metadata = card.register,
                        maxLines = 1,
                    )
                }
            }
            DueStatusBadge(item = item, now = now)
        }

        Text(
            text = card.nuanceVi,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                tags.take(3).forEach { TagChip(it) }
            }
            AccentAudioPill(
                accent = preferredAccent,
                text = card.term,
                audioState = audioState,
                onClick = onPlayAudio,
            )
        }
    }
}

@Composable
private fun DueStatusBadge(item: CardWithFsrs, now: Instant) {
    val dueAtRaw = item.fsrsState?.dueAt
    val dueAt = remember(dueAtRaw) {
        dueAtRaw?.let { runCatching { Instant.parse(it) }.getOrNull() }
    }
    val isDue = dueAt == null || !dueAt.isAfter(now)
    val label = if (isDue) {
        "Đến hạn"
    } else {
        "Còn ${FsrsScheduler.formatIntervalVi(Duration.between(now, dueAt))}"
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isDue) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isDue) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.secondary
            },
        )
    }
}
