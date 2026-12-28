package com.nuance.app.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.nuance.app.data.model.Accent
import com.nuance.app.data.model.HealthResponse
import com.nuance.app.data.model.ThemeMode
import com.nuance.app.ui.SettingsUiState
import com.nuance.app.ui.components.EditorialCard
import com.nuance.app.ui.components.LiquidSegmentedControl
import com.nuance.app.ui.components.NuanceIcon
import com.nuance.app.ui.components.NuanceIcons
import com.nuance.app.ui.components.NuanceMotion
import java.util.Locale

private data class HealthBannerState(
    val result: HealthResponse?,
    val error: String?,
)

private val SettingsAccentOptions = listOf(Accent.US, Accent.UK)
private val SettingsThemeModeOptions = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK)

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onSaveApiUrl: (String) -> Unit,
    onSaveToken: (String) -> Unit,
    onCheckConnection: (String) -> Unit,
    onSyncNow: () -> Unit,
    onDailyCapChange: (Int) -> Unit,
    onReminderChange: (Boolean, Int, Int) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onAccentChange: (Accent) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val context = LocalContext.current
    val s = state.settings
    var apiUrlInput by remember(s.apiBaseUrl) { mutableStateOf(s.apiBaseUrl) }
    var tokenInput by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }

    val formattedTime = String.format(Locale.US, "%02d:%02d", s.reminderHour, s.reminderMinute)

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "settings_header") {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Cài đặt",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Kết nối Cloudflare Workers, nhịp ôn tập & giao diện",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Section 1: Backend Connection
        item(key = "settings_backend") {
            EditorialCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "KẾT NỐI BACKEND",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedTextField(
                    value = apiUrlInput,
                    onValueChange = { apiUrlInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Cloudflare Worker URL") },
                    textStyle = MaterialTheme.typography.bodySmall,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    ),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Personal Bearer Token",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (state.hasToken) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                NuanceIcon(
                                    iconRes = NuanceIcons.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.secondary,
                                )
                                Text(
                                    text = "Đã lưu Keystore",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodySmall,
                    placeholder = {
                        Text(
                            if (state.hasToken) "Nhập token mới để thay thế…" else "Dán PERSONAL_API_TOKEN…",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    singleLine = true,
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showToken = !showToken }) {
                            NuanceIcon(
                                iconRes = if (showToken) NuanceIcons.EyeOff else NuanceIcons.Eye,
                                contentDescription = if (showToken) "Ẩn token" else "Hiện token",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    ),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            onSaveApiUrl(apiUrlInput)
                            if (tokenInput.isNotBlank()) {
                                onSaveToken(tokenInput)
                                tokenInput = ""
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                        ),
                    ) {
                        Text("Lưu cấu hình")
                    }
                    OutlinedButton(
                        onClick = { onCheckConnection(apiUrlInput) },
                        enabled = !state.isCheckingHealth,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        if (state.isCheckingHealth) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 1.8.dp,
                            )
                        } else {
                            Text("Kiểm tra", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }

                AnimatedContent(
                    targetState = HealthBannerState(
                        result = state.healthResult,
                        error = state.healthError,
                    ),
                    contentKey = {
                        when {
                            it.result != null -> "ok:${it.result.timestamp}"
                            it.error != null -> "err:${it.error}"
                            else -> "none"
                        }
                    },
                    transitionSpec = {
                        (fadeIn(tween(200)) + expandVertically(NuanceMotion.ExpandSpring)) togetherWith
                            (fadeOut(tween(130)) + shrinkVertically(NuanceMotion.CollapseSpring)) using
                            SizeTransform(clip = false)
                    },
                    label = "settingsHealthBanner",
                ) { banner ->
                    when {
                        banner.result != null -> {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    NuanceIcon(
                                        iconRes = NuanceIcons.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.secondary,
                                    )
                                    Text(
                                        text = "Hoạt động · AI: ${banner.result.aiProvider} · TTS: ${banner.result.ttsProvider}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }

                        banner.error != null -> {
                            Text(
                                text = banner.error,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Đồng bộ 2 chiều (D1)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = state.syncStatusMessage
                                ?: s.lastSyncAt?.let { "Lần cuối: ${it.take(19).replace("T", " ")}" }
                                ?: "Chưa đồng bộ lần nào",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = onSyncNow,
                        enabled = !state.isSyncing,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        if (state.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 1.8.dp,
                            )
                        } else {
                            NuanceIcon(
                                iconRes = NuanceIcons.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.size(5.dp))
                            Text("Đồng bộ", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        // Section 2: Review Rhythm
        item(key = "settings_rhythm") {
            EditorialCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "NHỊP ÔN TẬP NHẸ NHÀNG",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Giới hạn thẻ mỗi ngày",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${s.dailyCap} thẻ",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = s.dailyCap.toFloat(),
                    onValueChange = { onDailyCapChange(kotlin.math.round(it).toInt()) },
                    valueRange = 5f..30f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Nhắc ôn mỗi ngày",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Nhắc hằng ngày và gửi thông báo khi có hơn 5 thẻ đến hạn (Từ vựng + Writing)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = s.reminderEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) onRequestNotificationPermission()
                            onReminderChange(enabled, s.reminderHour, s.reminderMinute)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }

                val missingNotifPermission = s.reminderEnabled &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED
                if (missingNotifPermission) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Chưa bật quyền thông báo trên thiết bị.",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            OutlinedButton(
                                onClick = onRequestNotificationPermission,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "Cấp quyền thông báo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = s.reminderEnabled,
                    enter = NuanceMotion.expandEnter(),
                    exit = NuanceMotion.collapseExit(),
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                TimePickerDialog(
                                    context,
                                    { _, hour, minute ->
                                        onReminderChange(true, hour, minute)
                                    },
                                    s.reminderHour,
                                    s.reminderMinute,
                                    true,
                                ).show()
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                NuanceIcon(
                                    iconRes = NuanceIcons.Clock,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Giờ nhắc hàng ngày",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = formattedTime,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        // Section 3: Voice & Theme
        item(key = "settings_appearance") {
            EditorialCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "PHÁT ÂM & GIAO DIỆN",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Giọng đọc ElevenLabs mặc định",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                LiquidSegmentedControl(
                    items = SettingsAccentOptions,
                    selectedItem = s.preferredAccent,
                    onSelect = onAccentChange,
                    labelOf = { accent ->
                        if (accent == Accent.US) "US · Elara" else "UK · Eldrin"
                    },
                    modifier = Modifier.fillMaxWidth(),
                    trackShape = RoundedCornerShape(14.dp),
                    thumbShape = RoundedCornerShape(10.dp),
                    trackPadding = 4.dp,
                    thumbBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = "Chế độ màu",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                LiquidSegmentedControl(
                    items = SettingsThemeModeOptions,
                    selectedItem = s.themeMode,
                    onSelect = onThemeChange,
                    labelOf = { mode ->
                        when (mode) {
                            ThemeMode.SYSTEM -> "Hệ thống"
                            ThemeMode.LIGHT -> "Giấy ấm"
                            ThemeMode.DARK -> "Than ấm"
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    trackShape = RoundedCornerShape(14.dp),
                    thumbShape = RoundedCornerShape(10.dp),
                    trackPadding = 4.dp,
                    thumbBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                )
            }
        }

        item(key = "settings_bottom_spacer") { Spacer(modifier = Modifier.height(4.dp)) }
    }
}
