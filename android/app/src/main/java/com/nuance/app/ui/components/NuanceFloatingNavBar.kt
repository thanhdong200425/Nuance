package com.nuance.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuance.app.ui.theme.NuanceFonts

private data class FloatingNavTab(
    val label: String,
    @DrawableRes val iconRes: Int,
)

private val NuanceNavTabs = listOf(
    FloatingNavTab("Tra cứu", NuanceIcons.Search),
    FloatingNavTab("Ôn tập", NuanceIcons.ReviewCards),
    FloatingNavTab("Kho từ", NuanceIcons.VaultBook),
    FloatingNavTab("Cài đặt", NuanceIcons.Settings),
)

@Composable
fun NuanceTabScaffold(
    selectedTab: Int,
    dueCount: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val bgColor = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            content()
        }

        // Soft vertical fade scrim under the floating capsule bar so scrolling cards ease out cleanly.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(108.dp)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.55f to bgColor.copy(alpha = 0.78f),
                        1.0f to bgColor.copy(alpha = 0.96f),
                    ),
                ),
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 92.dp, start = 16.dp, end = 16.dp),
        ) {
            snackbarHost()
        }

        NuanceFloatingNavBar(
            selectedTab = selectedTab,
            dueCount = dueCount,
            onSelectTab = onSelectTab,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
        )
    }
}

@Composable
fun NuanceFloatingNavBar(
    selectedTab: Int,
    dueCount: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val barSolid = if (isDark) Color(0xFF282521) else Color(0xFFFEFCFA)
    val barColor = if (isDark) barSolid.copy(alpha = 0.95f) else barSolid.copy(alpha = 0.94f)
    val borderBrush = if (isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.05f),
            ),
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.95f),
                Color(0xFFDCD3C5).copy(alpha = 0.75f),
            ),
        )
    }

    val ambientShadow = if (isDark) Color.Black.copy(alpha = 0.55f) else Color(0xFF3E2D20).copy(alpha = 0.14f)
    val spotShadow = if (isDark) Color.Black.copy(alpha = 0.65f) else Color(0xFF3E2D20).copy(alpha = 0.18f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .shadow(
                elevation = if (isDark) 18.dp else 14.dp,
                shape = CircleShape,
                ambientColor = ambientShadow,
                spotColor = spotShadow,
            ),
        shape = CircleShape,
        color = barColor,
        border = BorderStroke(1.dp, borderBrush),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 5.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NuanceNavTabs.forEachIndexed { index, tab ->
                val isSelected = selectedTab == index
                val badgeCount = if (index == 1) dueCount else 0

                val targetPillColor = if (isSelected) {
                    if (isDark) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                } else {
                    Color.Transparent
                }
                val pillColor by animateColorAsState(targetValue = targetPillColor, label = "tabPillColor")
                val targetContentColor = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                val contentColor by animateColorAsState(targetValue = targetContentColor, label = "tabContentColor")
                val pillBorder = if (isSelected) {
                    BorderStroke(
                        width = 0.75.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.26f else 0.16f),
                    )
                } else {
                    null
                }
                val cutoutColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else barSolid

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(pillColor)
                        .then(
                            if (pillBorder != null) {
                                Modifier.border(pillBorder, CircleShape)
                            } else {
                                Modifier
                            },
                        )
                        .clickable { onSelectTab(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            NuanceIcon(
                                iconRes = tab.iconRes,
                                contentDescription = tab.label,
                                modifier = Modifier.size(19.dp),
                                tint = contentColor,
                            )
                            if (badgeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 8.dp, y = (-4).dp)
                                        .defaultMinSize(minWidth = 15.dp, minHeight = 15.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                                        .border(1.5.dp, cutoutColor, CircleShape)
                                        .padding(horizontal = 3.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = badgeCount.coerceAtMost(99).toString(),
                                        fontFamily = NuanceFonts.UiSans,
                                        fontSize = 9.sp,
                                        lineHeight = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            fontFamily = NuanceFonts.UiSans,
                            fontSize = 10.5.sp,
                            lineHeight = 12.sp,
                            letterSpacing = (-0.1).sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}
