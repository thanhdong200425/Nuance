package com.nuance.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuance.app.ui.theme.NuanceFonts
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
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

private val NavBarLabelBaseStyle = TextStyle(
    fontFamily = NuanceFonts.UiSans,
    fontSize = 10.5.sp,
    lineHeight = 12.sp,
    letterSpacing = (-0.1).sp,
)

private val ActiveTabModifier = Modifier
    .fillMaxSize()
    .focusProperties { canFocus = true }

private val InactiveTabModifier = Modifier
    .fillMaxSize()
    .focusProperties { canFocus = false }
    .clearAndSetSemantics { }

@Composable
private fun NuanceTabSlot(
    tab: Int,
    isActive: Boolean,
    content: @Composable (Int) -> Unit,
) {
    val slotModifier = remember(tab, isActive) {
        Modifier
            .layoutId(tab)
            .then(if (isActive) ActiveTabModifier else InactiveTabModifier)
    }
    Box(modifier = slotModifier) {
        NuanceTabContent(tab = tab, content = content)
    }
}

@Composable
private fun NuanceTabContent(
    tab: Int,
    content: @Composable (Int) -> Unit,
) {
    content(tab)
}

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
    val scrimBrush = remember(bgColor) {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.55f to bgColor.copy(alpha = 0.78f),
            1.0f to bgColor.copy(alpha = 0.96f),
        )
    }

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
                .background(scrimBrush),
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
fun NuanceTabHost(
    selectedTab: Int,
    tabCount: Int,
    modifier: Modifier = Modifier,
    prewarmInactiveTabs: Boolean = true,
    content: @Composable (tab: Int) -> Unit,
) {
    if (tabCount <= 0) return
    val activeTab = selectedTab.coerceIn(0, tabCount - 1)
    val focusManager = LocalFocusManager.current
    val currentActiveTab by rememberUpdatedState(activeTab)

    var mountedMask by remember { mutableIntStateOf(1 shl activeTab) }
    val effectiveMountedMask = mountedMask or (1 shl activeTab)

    var previousActiveTab by remember { mutableIntStateOf(activeTab) }
    var animatingForTab by remember { mutableIntStateOf(activeTab) }
    var exitingTab by remember { mutableStateOf<Int?>(null) }
    var movingForward by remember { mutableStateOf(true) }
    val transitionProgress = remember { Animatable(1f) }

    LaunchedEffect(activeTab) {
        mountedMask = mountedMask or (1 shl activeTab)
        val prev = previousActiveTab
        if (activeTab == prev) return@LaunchedEffect

        focusManager.clearFocus(force = true)
        movingForward = activeTab > prev
        exitingTab = prev
        previousActiveTab = activeTab
        transitionProgress.snapTo(0f)
        animatingForTab = activeTab
        try {
            transitionProgress.animateTo(1f, NuanceMotion.TabTransitionSpec)
        } finally {
            if (previousActiveTab == activeTab) {
                exitingTab = null
            }
        }
    }

    if (prewarmInactiveTabs) {
        LaunchedEffect(tabCount) {
            withFrameNanos { }
            withFrameNanos { }
            for (tab in 0 until tabCount) {
                val bit = 1 shl tab
                if ((mountedMask and bit) != 0) continue
                snapshotFlow { exitingTab == null && animatingForTab == currentActiveTab }
                    .first { it }
                delay(80L)
                withFrameNanos { }
                mountedMask = mountedMask or bit
            }
        }
    }

    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            for (tab in 0 until tabCount) {
                if ((effectiveMountedMask and (1 shl tab)) != 0) {
                    key(tab) {
                        NuanceTabSlot(
                            tab = tab,
                            isActive = tab == activeTab,
                            content = content,
                        )
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val childConstraints = if (constraints.hasBoundedWidth && constraints.hasBoundedHeight) {
            Constraints.fixed(constraints.maxWidth, constraints.maxHeight)
        } else {
            constraints
        }

        val placeablesByTab = HashMap<Int, Placeable>(measurables.size)
        for (measurable in measurables) {
            val tabId = measurable.layoutId as? Int ?: continue
            placeablesByTab[tabId] = measurable.measure(childConstraints)
        }

        val width = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            placeablesByTab[activeTab]?.width ?: constraints.minWidth
        }
        val height = if (constraints.hasBoundedHeight) {
            constraints.maxHeight
        } else {
            placeablesByTab[activeTab]?.height ?: constraints.minHeight
        }

        layout(width, height) {
            val isTransitioning = animatingForTab != activeTab || exitingTab != null
            val currentExit = if (animatingForTab != activeTab) previousActiveTab else exitingTab
            val directionForward = if (animatingForTab != activeTab) activeTab > previousActiveTab else movingForward
            val slidePx = width * 0.045f

            if (!isTransitioning || currentExit == null || currentExit == activeTab) {
                placeablesByTab[activeTab]?.placeRelative(0, 0)
            } else {
                placeablesByTab[currentExit]?.placeRelativeWithLayer(0, 0, zIndex = 0f) {
                    val p = if (animatingForTab == activeTab) transitionProgress.value else 0f
                    alpha = (1f - p).coerceIn(0f, 1f)
                    translationX = (if (directionForward) -slidePx else slidePx) * p
                }
                placeablesByTab[activeTab]?.placeRelativeWithLayer(0, 0, zIndex = 1f) {
                    val p = if (animatingForTab == activeTab) transitionProgress.value else 0f
                    alpha = p.coerceIn(0f, 1f)
                    translationX = (if (directionForward) slidePx else -slidePx) * (1f - p)
                }
            }
        }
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
    val borderStroke = remember(isDark) {
        val brush = if (isDark) {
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
        BorderStroke(1.dp, brush)
    }
    val sheenBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color.White,
                Color.Transparent,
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
    var targetTab by remember { mutableIntStateOf(safeSelectedTab) }
    var hoveredTabIndex by remember { mutableIntStateOf(safeSelectedTab) }

    val currentSelectedTab by rememberUpdatedState(safeSelectedTab)
    val currentOnSelectTab by rememberUpdatedState(onSelectTab)
    val currentOnReselectTab by rememberUpdatedState(onReselectTab)
    val currentTouchSlop by rememberUpdatedState(viewConfig.touchSlop)

    LaunchedEffect(safeSelectedTab) {
        targetTab = safeSelectedTab
    }

    LaunchedEffect(targetTab, isDragging) {
        if (isDragging) return@LaunchedEffect
        val clampedTarget = targetTab.coerceIn(0, NuanceNavTabs.lastIndex)
        val targetLeft = clampedTarget.toFloat()
        val targetRight = targetLeft + 1f
        if (abs(pillLeft.value - targetLeft) < 0.0005f && abs(pillRight.value - targetRight) < 0.0005f) {
            return@LaunchedEffect
        }
        val movingRight = targetLeft > pillLeft.value
        val leftSpec = if (movingRight) NuanceMotion.LiquidTrailSpring else NuanceMotion.LiquidLeadSpring
        val rightSpec = if (movingRight) NuanceMotion.LiquidLeadSpring else NuanceMotion.LiquidTrailSpring
        launch { pillLeft.animateTo(targetLeft, leftSpec) }
        launch { pillRight.animateTo(targetRight, rightSpec) }
    }

    val dragScaleState = animateFloatAsState(
        targetValue = when {
            isDragging -> 1.045f
            pressedTabIndex != null -> 0.985f
            else -> 1f
        },
        animationSpec = NuanceMotion.DragLiftSpring,
        label = "navPillDragScale",
    )

    fun overlapFor(index: Int): Float =
        (minOf(pillRight.value, index + 1f) - maxOf(pillLeft.value, index.toFloat()))
            .coerceIn(0f, 1f)

    val visualActiveTab = if (isDragging) hoveredTabIndex else targetTab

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
        border = borderStroke,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (size.width <= 0) return@awaitEachGesture
                        val padPx = 5.dp.toPx()
                        val innerWidth = (size.width - 2f * padPx).coerceAtLeast(1f)
                        val verticalSlopPx = 28.dp.toPx()
                        val tabCount = NuanceNavTabs.size
                        val slotWidth = innerWidth / tabCount
                        val startPos = down.position
                        var prevX = down.position.x - padPx
                        var hoveredIndex = ((down.position.x - padPx) / slotWidth)
                            .toInt()
                            .coerceIn(0, tabCount - 1)
                        var localDragging = false
                        var committedTab: Int? = null
                        var dragSnapJob: Job? = null
                        hoveredTabIndex = hoveredIndex
                        pressedTabIndex = hoveredIndex

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (localDragging) {
                                        change.consume()
                                        committedTab = hoveredIndex
                                        targetTab = hoveredIndex
                                        if (hoveredIndex != currentSelectedTab) {
                                            haptics.selectionCommit()
                                            currentOnSelectTab(hoveredIndex)
                                        }
                                    } else if (change.position.y in -verticalSlopPx..(size.height + verticalSlopPx)) {
                                        val tappedIndex = ((change.position.x - padPx) / slotWidth)
                                            .toInt()
                                            .coerceIn(0, tabCount - 1)
                                        committedTab = tappedIndex
                                        if (tappedIndex != currentSelectedTab) {
                                            targetTab = tappedIndex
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
                                    val localX = change.position.x - padPx
                                    val centerSlot = (localX / slotWidth)
                                        .coerceIn(0.5f, tabCount - 0.5f)
                                    val stretch = ((localX - prevX) / slotWidth * 0.25f)
                                        .coerceIn(-0.08f, 0.08f)
                                    prevX = localX
                                    val dragL = (centerSlot - 0.5f + minOf(0f, stretch))
                                        .coerceIn(0f, (tabCount - 1).toFloat())
                                    val dragR = (centerSlot + 0.5f + maxOf(0f, stretch))
                                        .coerceIn(1f, tabCount.toFloat())
                                    dragSnapJob?.cancel()
                                    dragSnapJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        pillLeft.snapTo(dragL)
                                        pillRight.snapTo(dragR)
                                    }
                                    val newHover = centerSlot.toInt().coerceIn(0, tabCount - 1)
                                    if (newHover != hoveredIndex) {
                                        hoveredIndex = newHover
                                        hoveredTabIndex = newHover
                                        pressedTabIndex = newHover
                                        haptics.boundaryTick()
                                    }
                                }
                            }
                        } finally {
                            dragSnapJob?.cancel()
                            if (localDragging) {
                                targetTab = (committedTab ?: currentSelectedTab).coerceIn(0, tabCount - 1)
                            }
                            isDragging = false
                            pressedTabIndex = null
                        }
                    }
                }
                .padding(horizontal = 5.dp, vertical = 5.dp)
                .drawBehind {
                    val slotWidth = size.width / NuanceNavTabs.size
                    val leftPx = pillLeft.value * slotWidth
                    val rightPx = pillRight.value * slotWidth
                    val pillW = (rightPx - leftPx).coerceAtLeast(0f)
                    if (pillW > 0f) {
                        val dragScale = dragScaleState.value
                        val dragSheenAlpha = ((dragScale - 1f) / 0.045f).coerceIn(0f, 1f) * 0.10f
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
                                    brush = sheenBrush,
                                    topLeft = Offset(leftPx, 0f),
                                    size = Size(pillW, size.height),
                                    cornerRadius = radius,
                                    alpha = dragSheenAlpha,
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
                    if (index == 1) {
                        SideEffect {
                            if (badgeCount > 0 && displayedBadgeCount != badgeCount) {
                                displayedBadgeCount = badgeCount
                            }
                        }
                    }

                    val pressDipState = animateFloatAsState(
                        targetValue = if (!isDragging && pressedTabIndex == index) 0.94f else 1f,
                        animationSpec = NuanceMotion.PressScaleSpring,
                        label = "tabPressDip",
                    )

                    val isVisualActive = index == visualActiveTab
                    val labelStyle = remember(isVisualActive) {
                        NavBarLabelBaseStyle.copy(
                            fontWeight = if (isVisualActive) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                    val iconPainter = painterResource(id = tab.iconRes)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics(mergeDescendants = true) {
                                role = Role.Tab
                                selected = index == safeSelectedTab
                                onClick {
                                    if (index != safeSelectedTab) {
                                        targetTab = index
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
                                    val s = (1f + 0.06f * overlapFor(index)) * pressDipState.value
                                    scaleX = s
                                    scaleY = s
                                },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(19.dp)
                                        .semantics { contentDescription = tab.label }
                                        .drawBehind {
                                            val tint = lerp(mutedColor, primaryColor, overlapFor(index))
                                            with(iconPainter) {
                                                draw(
                                                    size = size,
                                                    colorFilter = ColorFilter.tint(tint),
                                                )
                                            }
                                        },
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
                                                .drawBehind {
                                                    val cutoutColor = lerp(barSolid, primaryContainer, overlapFor(1))
                                                    val strokePx = 1.5.dp.toPx()
                                                    val radius = size.minDimension / 2f
                                                    drawRoundRect(
                                                        color = cutoutColor,
                                                        cornerRadius = CornerRadius(radius, radius),
                                                    )
                                                    val innerW = (size.width - strokePx * 2f).coerceAtLeast(0f)
                                                    val innerH = (size.height - strokePx * 2f).coerceAtLeast(0f)
                                                    val innerR = (radius - strokePx).coerceAtLeast(0f)
                                                    drawRoundRect(
                                                        color = primaryColor,
                                                        topLeft = Offset(strokePx, strokePx),
                                                        size = Size(innerW, innerH),
                                                        cornerRadius = CornerRadius(innerR, innerR),
                                                    )
                                                }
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
                            BasicText(
                                text = tab.label,
                                style = labelStyle,
                                color = { lerp(mutedColor, primaryColor, overlapFor(index)) },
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
