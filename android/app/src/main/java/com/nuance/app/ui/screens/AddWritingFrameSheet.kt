package com.nuance.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nuance.app.data.model.ExtractedFrame
import com.nuance.app.ui.AddWritingFrameUiState
import com.nuance.app.ui.EditableExtractedFrame
import com.nuance.app.ui.components.NuanceIcon
import com.nuance.app.ui.components.NuanceIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddWritingFrameSheet(
    state: AddWritingFrameUiState,
    onDismiss: () -> Unit,
    onInputChange: (String) -> Unit,
    onContextHintChange: (String) -> Unit,
    onExtract: () -> Unit,
    onToggleDraftSelection: (String) -> Unit,
    onUpdateDraft: (String, (ExtractedFrame) -> ExtractedFrame) -> Unit,
    onSaveSelected: () -> Unit,
    onSaveManual: (ExtractedFrame) -> Unit,
) {
    if (!state.isOpen) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isManualTab by remember { mutableStateOf(false) }

    var manualFrame by remember { mutableStateOf("") }
    var manualFunction by remember { mutableStateOf("") }
    var manualCategory by remember { mutableStateOf("Task 1 · So sánh") }
    var manualNuance by remember { mutableStateOf("") }
    var manualExampleEn by remember { mutableStateOf("") }
    var manualExampleVi by remember { mutableStateOf("") }
    var manualCloze by remember { mutableStateOf("") }
    var manualTags by remember { mutableStateOf("Writing, Task1") }

    val selectedCount = state.drafts.count { it.selected && it.frame.frame.isNotBlank() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Thêm câu hay / Khung Writing",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Dán 1 câu mẫu hoặc cả đoạn nhiều khung câu — AI sẽ tự tách để bạn sửa nhanh trước khi lưu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // 2-way tab pill
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SheetModeTab(
                        label = "Dán & tách AI",
                        selected = !isManualTab,
                        modifier = Modifier.weight(1f),
                        onClick = { isManualTab = false },
                    )
                    SheetModeTab(
                        label = "Nhập tay",
                        selected = isManualTab,
                        modifier = Modifier.weight(1f),
                        onClick = { isManualTab = true },
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!isManualTab) {
                    OutlinedTextField(
                        value = state.rawInput,
                        onValueChange = onInputChange,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        maxLines = 7,
                        placeholder = {
                            Text(
                                text = "Ví dụ:\n• Xếp hạng nối tiếp: A ranked first at X%, followed by B (Y%) and C (Z%).\n• Bằng nhau: A, B, and C shared the same figure, at X%.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        ),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = state.contextHint,
                            onValueChange = onContextHintChange,
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text("Ngữ cảnh") },
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            ),
                        )
                        Button(
                            onClick = onExtract,
                            enabled = state.rawInput.isNotBlank() && !state.isExtracting,
                            modifier = Modifier.height(52.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        ) {
                            if (state.isExtracting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                NuanceIcon(
                                    iconRes = NuanceIcons.Sparkles,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Tách AI")
                            }
                        }
                    }

                    if (!state.extractError.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                        ) {
                            Text(
                                text = state.extractError,
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    if (state.drafts.isNotEmpty()) {
                        Text(
                            text = "ĐÃ TÁCH ${state.drafts.size} KHUNG CÂU (CÓ THỂ CHỈNH SỬA)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        state.drafts.forEach { draft ->
                            DraftFrameCard(
                                draft = draft,
                                onToggleSelection = { onToggleDraftSelection(draft.id) },
                                onUpdate = { updater -> onUpdateDraft(draft.id, updater) },
                            )
                        }
                    }
                } else {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CompactTextField("Khung câu / Câu hay *", manualFrame) { manualFrame = it }
                            CompactTextField("Chức năng (khi nào dùng) *", manualFunction) { manualFunction = it }
                            CompactTextField("Phân loại", manualCategory) { manualCategory = it }
                            CompactTextField("Ghi chú ngữ pháp / bẫy hay sai", manualNuance) { manualNuance = it }
                            CompactTextField("Ví dụ hoàn chỉnh", manualExampleEn) { manualExampleEn = it }
                            CompactTextField("Dịch ví dụ (tùy chọn)", manualExampleVi) { manualExampleVi = it }
                            CompactTextField("Câu đục lỗ (dùng ______)", manualCloze) { manualCloze = it }
                            CompactTextField("Tags (cách nhau dấu phẩy)", manualTags) { manualTags = it }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Hủy")
                }
                if (!isManualTab) {
                    Button(
                        onClick = onSaveSelected,
                        enabled = selectedCount > 0,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    ) {
                        Text("Lưu $selectedCount khung câu")
                    }
                } else {
                    val canSave = manualFrame.isNotBlank() && manualFunction.isNotBlank()
                    Button(
                        onClick = {
                            val tags = manualTags
                                .split(",")
                                .map { it.trim().removePrefix("#") }
                                .filter { it.isNotEmpty() }
                                .ifEmpty { listOf("Writing") }
                            onSaveManual(
                                ExtractedFrame(
                                    frame = manualFrame.trim(),
                                    functionVi = manualFunction.trim(),
                                    category = manualCategory.trim().ifEmpty { "Writing" },
                                    register = "Học thuật / Writing",
                                    registerLevel = 5,
                                    nuanceVi = manualNuance.trim().ifEmpty { manualFunction.trim() },
                                    exampleEn = manualExampleEn.trim().ifEmpty { manualFrame.trim() },
                                    exampleVi = manualExampleVi.trim(),
                                    clozePrompt = manualCloze.trim(),
                                    suggestedTags = tags,
                                ),
                            )
                        },
                        enabled = canSave,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    ) {
                        Text("Lưu vào kho")
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetModeTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text = label,
            modifier = Modifier
                .padding(vertical = 8.dp)
                .fillMaxWidth(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun DraftFrameCard(
    draft: EditableExtractedFrame,
    onToggleSelection: () -> Unit,
    onUpdate: ((ExtractedFrame) -> ExtractedFrame) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (draft.selected) 1f else 0.6f),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (draft.selected) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Checkbox(
                    checked = draft.selected,
                    onCheckedChange = { onToggleSelection() },
                )
                Column(modifier = Modifier.weight(1f)) {
                    CompactTextField(
                        label = "Chức năng",
                        value = draft.frame.functionVi,
                    ) { updated -> onUpdate { it.copy(functionVi = updated) } }
                }
            }
            CompactTextField(
                label = "Khung câu xương sống",
                value = draft.frame.frame,
            ) { updated -> onUpdate { it.copy(frame = updated) } }
            CompactTextField(
                label = "Ghi chú ngữ pháp / bẫy hay sai",
                value = draft.frame.nuanceVi,
            ) { updated -> onUpdate { it.copy(nuanceVi = updated) } }
            CompactTextField(
                label = "Ví dụ hoàn chỉnh",
                value = draft.frame.exampleEn,
            ) { updated -> onUpdate { it.copy(exampleEn = updated) } }
            CompactTextField(
                label = "Tags (cách nhau dấu phẩy)",
                value = draft.frame.suggestedTags.joinToString(", "),
            ) { updated ->
                val tags = updated
                    .split(",")
                    .map { it.trim().removePrefix("#") }
                    .filter { it.isNotEmpty() }
                onUpdate { it.copy(suggestedTags = tags.ifEmpty { listOf("Writing") }) }
            }
        }
    }
}

@Composable
private fun CompactTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        textStyle = MaterialTheme.typography.bodySmall,
        maxLines = 3,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.background,
            unfocusedContainerColor = MaterialTheme.colorScheme.background,
        ),
    )
}
