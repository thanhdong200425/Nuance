package com.nuance.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuance.app.ui.theme.NuanceFonts
import kotlinx.coroutines.launch
import kotlin.math.abs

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
    onReselectTab: (Int) -> Unit = {},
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
            onReselectTab = onReselectTab,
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
    onReselectTab: (Int) -> Unit = {},
) {
    val haptics = rememberNuanceHaptics()
    val scope = rememberCoroutineScope()
    val viewConfig = LocalViewConfiguration.current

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

    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val pillFillColor = if (isDark) primaryContainer.copy(alpha = 0.9f) else primaryContainer
    val pillBorderColor = primaryColor.copy(alpha = if (isDark) 0.26f else 0.16f)

    val safeSelectedTab = selectedTab.coerceIn(0, NuanceNavTabs.lastIndex)
    val pillLeft = remember { Animatable(safeSelectedTab.toFloat()) }
    val pillRight = remember { Animatable((safeSelectedTab + 1).toFloat()) }

    var isDragging by remember { mutableStateOf(false) }
    var pressedTabIndex by remember { mutableStateOf<Int?>(null) }
    var pendingTabIndex by remember { mutableStateOf<Int?>(null) }
    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var trackHeightPx by remember { mutableFloatStateOf(0f) }

    val currentSelectedTab by rememberUpdatedState(safeSelectedTab)
    val currentOnSelectTab by rememberUpdatedState(onSelectTab)
    val currentOnReselectTab by rememberUpdatedState(onReselectTab)
    val currentTouchSlop by rememberUpdatedState(viewConfig.touchSlop)

    LaunchedEffect(safeSelectedTab) {
        if (pendingTabIndex == safeSelectedTab) {
            pendingTabIndex = null
        }
    }

    LaunchedEffect(safeSelectedTab, isDragging, pendingTabIndex) {
        if (isDragging) return@LaunchedEffect
        val targetTab = (pendingTabIndex ?: safeSelectedTab).coerceIn(0, NuanceNavTabs.lastIndex)
        val targetLeft = targetTab.toFloat()
        val targetRight = targetLeft + 1f
        val movingRight = targetLeft > pillLeft.value
        val leftSpec = if (movingRight) NuanceMotion.LiquidTrailSpring else NuanceMotion.LiquidLeadSpring
        val rightSpec = if (movingRight) NuanceMotion.LiquidLeadSpring else NuanceMotion.LiquidTrailSpring
        launch { pillLeft.animateTo(targetLeft, leftSpec) }
        launch { pillRight.animateTo(targetRight, rightSpec) }
    }

    val dragScale by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.045f
            pressedTabIndex != null -> 0.985f
            else -> 1f
        },
        animationSpec = NuanceMotion.DragLiftSpring,
        label = "navPillDragScale",
    )
    val dragSheenAlpha = ((dragScale - 1f) / 0.045f).coerceIn(0f, 1f) * 0.10f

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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 5.dp, vertical = 5.dp)
                .onSizeChanged {
                    trackWidthPx = it.width.toFloat()
                    trackHeightPx = it.height.toFloat()
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (trackWidthPx <= 0f) return@awaitEachGesture
                        val tabCount = NuanceNavTabs.size
                        val slotWidth = trackWidthPx / tabCount
                        val startPos = down.position
                        var prevX = down.position.x
                        var hoveredIndex = (down.position.x / slotWidth).toInt().coerceIn(0, tabCount - 1)
                        var localDragging = false
                        var committedTab: Int? = null
                        pressedTabIndex = hoveredIndex

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (localDragging) {
                                        change.consume()
                                        committedTab = hoveredIndex
                                        if (hoveredIndex != currentSelectedTab) {
                                            pendingTabIndex = hoveredIndex
                                            haptics.selectionCommit()
                                            currentOnSelectTab(hoveredIndex)
                                        }
                                    } else if (change.position.y in -24f..(trackHeightPx + 24f)) {
                                        val tappedIndex = (change.position.x / slotWidth)
                                            .toInt()
                                            .coerceIn(0, tabCount - 1)
                                        committedTab = tappedIndex
                                        if (tappedIndex != currentSelectedTab) {
                                            pendingTabIndex = tappedIndex
                                            haptics.selectionCommit()
                                            currentOnSelectTab(tappedIndex)
                                        } else {
                                            haptics.boundaryTick()
                                            currentOnReselectTab(tappedIndex)
                                        }
                                    }
                                    break
                                }

                                val dx = change.position.x - startPos.x
                                val dy = change.position.y - startPos.y
                                val slop = currentTouchSlop

                                if (!localDragging && abs(dx) > slop && abs(dx) >= abs(dy) * 0.7f) {
                                    localDragging = true
                                    isDragging = true
                                    change.consume()
                                }

                                if (localDragging) {
                                    change.consume()
                                    val centerSlot = (change.position.x / slotWidth)
                                        .coerceIn(0.5f, tabCount - 0.5f)
                                    val stretch = ((change.position.x - prevX) / slotWidth * 0.25f)
                                        .coerceIn(-0.08f, 0.08f)
                                    prevX = change.position.x
                                    val dragL = (centerSlot - 0.5f + minOf(0f, stretch))
                                        .coerceIn(0f, (tabCount - 1).toFloat())
                                    val dragR = (centerSlot + 0.5f + maxOf(0f, stretch))
                                        .coerceIn(1f, tabCount.toFloat())
                                    scope.launch {
                                        pillLeft.snapTo(dragL)
                                        pillRight.snapTo(dragR)
                                    }
                                    val newHover = centerSlot.toInt().coerceIn(0, tabCount - 1)
                                    if (newHover != hoveredIndex) {
                                        hoveredIndex = newHover
                                        pressedTabIndex = newHover
                                        haptics.boundaryTick()
                                    }
                                }
                            }
                        } finally {
                            isDragging = false
                            pressedTabIndex = null
                            if (localDragging) {
                                val settleTab = (committedTab ?: currentSelectedTab).coerceIn(0, tabCount - 1)
                                val targetL = settleTab.toFloat()
                                val targetR = targetL + 1f
                                val movingRight = targetL > pillLeft.value
                                val lSpec = if (movingRight) NuanceMotion.LiquidTrailSpring else NuanceMotion.LiquidLeadSpring
                                val rSpec = if (movingRight) NuanceMotion.LiquidLeadSpring else NuanceMotion.LiquidTrailSpring
                                scope.launch { pillLeft.animateTo(targetL, lSpec) }
                                scope.launch { pillRight.animateTo(targetR, rSpec) }
                            }
                        }
                    }
                }
                .drawBehind {
                    val slotWidth = size.width / NuanceNavTabs.size
                    val leftPx = pillLeft.value * slotWidth
                    val rightPx = pillRight.value * slotWidth
                    val pillW = (rightPx - leftPx).coerceAtLeast(0f)
                    if (pillW > 0f) {
                        val centerX = (leftPx + rightPx) / 2f
                        val radius = CornerRadius(size.height / 2f, size.height / 2f)
                        val strokePx = 0.75.dp.toPx()
                        scale(
                            scaleX = dragScale,
                            scaleY = dragScale,
                            pivot = Offset(centerX, size.height / 2f),
                        ) {
                            drawRoundRect(
                                color = pillFillColor,
                                topLeft = Offset(leftPx, 0f),
                                size = Size(pillW, size.height),
                                cornerRadius = radius,
                            )
                            if (dragSheenAlpha > 0.001f) {
                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        listOf(
                                            Color.White.copy(alpha = dragSheenAlpha),
                                            Color.Transparent,
                                        ),
                                    ),
                                    topLeft = Offset(leftPx, 0f),
                                    size = Size(pillW, size.height),
                                    cornerRadius = radius,
                                )
                            }
                            drawRoundRect(
                                color = pillBorderColor,
                                topLeft = Offset(leftPx + strokePx / 2f, strokePx / 2f),
                                size = Size(
                                    (pillW - strokePx).coerceAtLeast(0f),
                                    (size.height - strokePx).coerceAtLeast(0f),
                                ),
                                cornerRadius = radius,
                                style = Stroke(width = strokePx),
                            )
                        }
                    }
                },
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NuanceNavTabs.forEachIndexed { index, tab ->
                    val badgeCount = if (index == 1) dueCount else 0
                    var displayedBadgeCount by remember { mutableIntStateOf(badgeCount) }
                    if (badgeCount > 0) {
                        displayedBadgeCount = badgeCount
                    }

                    val overlap = (minOf(pillRight.value, index + 1f) - maxOf(pillLeft.value, index.toFloat()))
                        .coerceIn(0f, 1f)
                    val contentColor = lerp(mutedColor, primaryColor, overlap)
                    val cutoutColor = lerp(barSolid, primaryContainer, overlap)

                    val activeIconScale = 1f + 0.06f * overlap
                    val pressDip = if (!isDragging && pressedTabIndex == index) 0.94f else 1f
                    val itemScale by animateFloatAsState(
                        targetValue = activeIconScale * pressDip,
                        animationSpec = NuanceMotion.PressScaleSpring,
                        label = "tabItemScale",
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics(mergeDescendants = true) {
                                role = Role.Tab
                                selected = index == safeSelectedTab
                                onClick {
                                    if (index != safeSelectedTab) {
                                        pendingTabIndex = index
                                        haptics.selectionCommit()
                                        onSelectTab(index)
                                    } else {
                                        haptics.boundaryTick()
                                        onReselectTab(index)
                                    }
                                    true
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(
                                modifier = Modifier.graphicsLayer {
                                    scaleX = itemScale
                                    scaleY = itemScale
                                },
                                contentAlignment = Alignment.Center,
                            ) {
                                NuanceIcon(
                                    iconRes = tab.iconRes,
                                    contentDescription = tab.label,
                                    modifier = Modifier.size(19.dp),
                                    tint = contentColor,
                                )
                                if (index == 1) {
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = badgeCount > 0,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 8.dp, y = (-4).dp),
                                        enter = scaleIn(
                                            initialScale = 0.5f,
                                            animationSpec = NuanceMotion.DragLiftSpring,
                                        ) + fadeIn(tween(180)),
                                        exit = scaleOut(
                                            targetScale = 0.5f,
                                            animationSpec = tween(140),
                                        ) + fadeOut(tween(140)),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 15.dp, minHeight = 15.dp)
                                                .background(primaryColor, CircleShape)
                                                .border(1.5.dp, cutoutColor, CircleShape)
                                                .padding(horizontal = 3.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = displayedBadgeCount.coerceAtMost(99).toString(),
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
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                fontFamily = NuanceFonts.UiSans,
                                fontSize = 10.5.sp,
                                lineHeight = 12.sp,
                                letterSpacing = (-0.1).sp,
                                fontWeight = if (overlap > 0.5f) FontWeight.SemiBold else FontWeight.Medium,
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
}
