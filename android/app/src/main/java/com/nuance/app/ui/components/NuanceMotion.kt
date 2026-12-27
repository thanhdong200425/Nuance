package com.nuance.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val PillCapsuleShape = RoundedCornerShape(999.dp)

object NuanceMotion {
    val LiquidLeadSpring: SpringSpec<Float> = spring(dampingRatio = 0.82f, stiffness = 700f)
    val LiquidTrailSpring: SpringSpec<Float> = spring(dampingRatio = 0.85f, stiffness = 420f)
    val DragLiftSpring: SpringSpec<Float> = spring(dampingRatio = 0.78f, stiffness = 580f)
    val PressScaleSpring: SpringSpec<Float> = spring(dampingRatio = 0.76f, stiffness = 700f)
    val ProgressSpring: SpringSpec<Float> = spring(dampingRatio = 0.88f, stiffness = 280f)
    val ExpandSpring: SpringSpec<IntSize> = spring(dampingRatio = 0.84f, stiffness = 420f)
    val CollapseSpring: SpringSpec<IntSize> = spring(dampingRatio = 0.90f, stiffness = 480f)
    val ColorSpec: TweenSpec<Color> = tween(durationMillis = 220, easing = FastOutSlowInEasing)
    val TabTransitionSpec: TweenSpec<Float> = tween(durationMillis = 175, easing = FastOutSlowInEasing)

    fun directionalSlideFade(
        movingForward: Boolean,
        slideFraction: Float = 0.08f,
    ): ContentTransform {
        val enter = slideInHorizontally(
            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        ) { fullWidth ->
            val offset = (fullWidth * slideFraction).roundToInt()
            if (movingForward) offset else -offset
        } + fadeIn(
            animationSpec = tween(durationMillis = 170, easing = LinearOutSlowInEasing),
        )
        val exit = slideOutHorizontally(
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        ) { fullWidth ->
            val offset = (fullWidth * (slideFraction * 0.75f)).roundToInt()
            if (movingForward) -offset else offset
        } + fadeOut(
            animationSpec = tween(durationMillis = 120, easing = FastOutLinearInEasing),
        )
        return ContentTransform(
            targetContentEnter = enter,
            initialContentExit = exit,
            sizeTransform = SizeTransform(clip = false),
        )
    }

    fun contentStateTransition(): ContentTransform = ContentTransform(
        targetContentEnter = fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
            scaleIn(
                initialScale = 0.985f,
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
            ),
        initialContentExit = fadeOut(tween(durationMillis = 140, easing = FastOutLinearInEasing)),
        sizeTransform = SizeTransform(clip = false),
    )

    fun expandEnter(): EnterTransition =
        expandVertically(animationSpec = ExpandSpring) +
            fadeIn(tween(durationMillis = 210, easing = FastOutSlowInEasing))

    fun collapseExit(): ExitTransition =
        shrinkVertically(animationSpec = CollapseSpring) +
            fadeOut(tween(durationMillis = 140, easing = FastOutLinearInEasing))
}

class NuanceHaptics(private val view: View) {
    fun boundaryTick() {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        runCatching { view.performHapticFeedback(constant) }
    }

    fun selectionCommit() {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_TICK
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        runCatching { view.performHapticFeedback(constant) }
    }

    fun softConfirm() {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        runCatching { view.performHapticFeedback(constant) }
    }
}

@Composable
fun rememberNuanceHaptics(): NuanceHaptics {
    val view = LocalView.current
    return remember(view) { NuanceHaptics(view) }
}

fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.965f,
    enabled: Boolean = true,
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (enabled && isPressed) pressedScale else 1f,
        animationSpec = NuanceMotion.PressScaleSpring,
        label = "pressScale",
    )
    graphicsLayer {
        val s = scaleState.value
        scaleX = s
        scaleY = s
    }
}

@Composable
fun <T> LiquidSegmentedControl(
    items: List<T>,
    selectedItem: T,
    onSelect: (T) -> Unit,
    labelOf: (T) -> String,
    modifier: Modifier = Modifier,
    trackShape: Shape = RoundedCornerShape(14.dp),
    thumbShape: Shape = RoundedCornerShape(10.dp),
    trackPadding: Dp = 4.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    trackBorderColor: Color = MaterialTheme.colorScheme.outline,
    thumbColor: Color = MaterialTheme.colorScheme.surface,
    thumbBorderColor: Color? = null,
    selectedTextColor: Color = MaterialTheme.colorScheme.primary,
    unselectedTextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    textStyle: TextStyle = MaterialTheme.typography.labelLarge,
    itemPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
    equalWidth: Boolean = true,
) {
    if (items.isEmpty()) return

    val haptics = rememberNuanceHaptics()
    val scope = rememberCoroutineScope()
    val viewConfig = LocalViewConfiguration.current

    val selectedIndex = items.indexOf(selectedItem).coerceAtLeast(0)
    val pillLeft = remember { Animatable(selectedIndex.toFloat()) }
    val pillRight = remember { Animatable((selectedIndex + 1).toFloat()) }

    var isDragging by remember { mutableStateOf(false) }
    var isPressed by remember { mutableStateOf(false) }
    var targetIndex by remember { mutableIntStateOf(selectedIndex) }
    var hoveredIndexState by remember { mutableIntStateOf(selectedIndex) }

    val currentItems by rememberUpdatedState(items)
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentTouchSlop by rememberUpdatedState(viewConfig.touchSlop)
    val currentTrackPadding by rememberUpdatedState(trackPadding)

    val sheenBrush = remember {
        Brush.verticalGradient(
            listOf(
                Color.White,
                Color.Transparent,
            ),
        )
    }

    LaunchedEffect(selectedIndex) {
        targetIndex = selectedIndex
    }

    LaunchedEffect(targetIndex, items.size, isDragging) {
        if (isDragging) return@LaunchedEffect
        val maxIdx = (items.size - 1).coerceAtLeast(0)
        val clampedTarget = targetIndex.coerceIn(0, maxIdx)
        val targetLeft = clampedTarget.toFloat()
        val targetRight = targetLeft + 1f
        if (pillLeft.value > maxIdx.toFloat() || pillRight.value > items.size.toFloat()) {
            pillLeft.snapTo(targetLeft)
            pillRight.snapTo(targetRight)
            return@LaunchedEffect
        }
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
            isDragging -> 1.035f
            isPressed -> 0.985f
            else -> 1f
        },
        animationSpec = NuanceMotion.DragLiftSpring,
        label = "segmentedDragScale",
    )

    val containerWidthModifier = if (equalWidth) Modifier else Modifier.width(IntrinsicSize.Max)

    Box(
        modifier = modifier
            .then(containerWidthModifier)
            .clip(trackShape)
            .background(trackColor, trackShape)
            .border(1.dp, trackBorderColor, trackShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val list = currentItems
                    val padPx = currentTrackPadding.toPx()
                    val innerWidth = (size.width - 2f * padPx).coerceAtLeast(1f)
                    val verticalSlopPx = 24.dp.toPx()
                    if (size.width <= 0 || list.isEmpty()) return@awaitEachGesture

                    val slotWidth = innerWidth / list.size
                    val startPos = down.position
                    var prevX = down.position.x - padPx
                    var hoveredIndex = ((down.position.x - padPx) / slotWidth)
                        .toInt()
                        .coerceIn(0, list.lastIndex)
                    var localDragging = false
                    var abortedForScroll = false
                    var committedIndex: Int? = null
                    var dragSnapJob: Job? = null
                    hoveredIndexState = hoveredIndex
                    isPressed = true

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (localDragging) {
                                    change.consume()
                                    committedIndex = hoveredIndex
                                    targetIndex = hoveredIndex
                                    if (hoveredIndex != currentSelectedIndex) {
                                        haptics.selectionCommit()
                                        currentOnSelect(list[hoveredIndex])
                                    }
                                } else if (change.position.y in -verticalSlopPx..(size.height + verticalSlopPx)) {
                                    val tappedIndex = ((change.position.x - padPx) / slotWidth)
                                        .toInt()
                                        .coerceIn(0, list.lastIndex)
                                    committedIndex = tappedIndex
                                    if (tappedIndex != currentSelectedIndex) {
                                        targetIndex = tappedIndex
                                        haptics.selectionCommit()
                                        currentOnSelect(list[tappedIndex])
                                    }
                                }
                                break
                            }

                            val dx = change.position.x - startPos.x
                            val dy = change.position.y - startPos.y
                            val slop = currentTouchSlop

                            if (!localDragging) {
                                if (abs(dy) > slop && abs(dy) > abs(dx)) {
                                    abortedForScroll = true
                                    break
                                }
                                if (abs(dx) > slop && abs(dx) >= abs(dy)) {
                                    localDragging = true
                                    isDragging = true
                                    change.consume()
                                }
                            }

                            if (localDragging) {
                                change.consume()
                                val localX = change.position.x - padPx
                                val centerSlot = (localX / slotWidth)
                                    .coerceIn(0.5f, list.size - 0.5f)
                                val stretch = ((localX - prevX) / slotWidth * 0.25f)
                                    .coerceIn(-0.08f, 0.08f)
                                prevX = localX
                                val dragL = (centerSlot - 0.5f + minOf(0f, stretch))
                                    .coerceIn(0f, (list.size - 1).toFloat())
                                val dragR = (centerSlot + 0.5f + maxOf(0f, stretch))
                                    .coerceIn(1f, list.size.toFloat())
                                dragSnapJob?.cancel()
                                dragSnapJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    pillLeft.snapTo(dragL)
                                    pillRight.snapTo(dragR)
                                }
                                val newHover = centerSlot.toInt().coerceIn(0, list.lastIndex)
                                if (newHover != hoveredIndex) {
                                    hoveredIndex = newHover
                                    hoveredIndexState = newHover
                                    haptics.boundaryTick()
                                }
                            }
                        }
                    } finally {
                        dragSnapJob?.cancel()
                        if (!abortedForScroll && localDragging) {
                            targetIndex = (committedIndex ?: currentSelectedIndex)
                                .coerceIn(0, list.lastIndex)
                        }
                        isDragging = false
                        isPressed = false
                    }
                }
            }
            .padding(trackPadding),
    ) {
        val visualSelectedIndex = if (isDragging) hoveredIndexState else targetIndex
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val slotWidth = size.width / items.size
                    val leftPx = pillLeft.value * slotWidth
                    val rightPx = pillRight.value * slotWidth
                    val pillW = (rightPx - leftPx).coerceAtLeast(0f)
                    if (pillW > 0f) {
                        val dragScale = dragScaleState.value
                        val dragSheenAlpha = ((dragScale - 1f) / 0.035f).coerceIn(0f, 1f) * 0.14f
                        val centerX = (leftPx + rightPx) / 2f
                        scale(
                            scaleX = dragScale,
                            scaleY = dragScale,
                            pivot = Offset(centerX, size.height / 2f),
                        ) {
                            translate(left = leftPx, top = 0f) {
                                val outline = thumbShape.createOutline(
                                    size = Size(pillW, size.height),
                                    layoutDirection = layoutDirection,
                                    density = this,
                                )
                                drawOutline(outline = outline, color = thumbColor)
                                if (dragSheenAlpha > 0.001f) {
                                    drawOutline(
                                        outline = outline,
                                        brush = sheenBrush,
                                        alpha = dragSheenAlpha,
                                    )
                                }
                                if (thumbBorderColor != null) {
                                    drawOutline(
                                        outline = outline,
                                        color = thumbBorderColor,
                                        style = Stroke(width = 0.75.dp.toPx()),
                                    )
                                }
                            }
                        }
                    }
                },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    val isVisualSelected = index == visualSelectedIndex
                    val resolvedStyle = remember(textStyle, isVisualSelected) {
                        textStyle.copy(
                            fontWeight = if (isVisualSelected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .semantics(mergeDescendants = true) {
                                role = Role.Tab
                                selected = index == selectedIndex
                                onClick {
                                    if (index != selectedIndex) {
                                        targetIndex = index
                                        haptics.selectionCommit()
                                        onSelect(item)
                                    }
                                    true
                                }
                            }
                            .padding(itemPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = labelOf(item),
                            style = resolvedStyle,
                            color = {
                                val overlap = (minOf(pillRight.value, index + 1f) - maxOf(pillLeft.value, index.toFloat()))
                                    .coerceIn(0f, 1f)
                                lerp(unselectedTextColor, selectedTextColor, overlap)
                            },
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LiquidScrollableTagBar(
    items: List<Pair<String?, String>>,
    selectedKey: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    val haptics = rememberNuanceHaptics()
    val scrollState = rememberScrollState()
    val bounds = remember { HashMap<Int, Pair<Float, Float>>() }
    var boundsVersion by remember { mutableIntStateOf(0) }

    var viewportWidthPx by remember { mutableFloatStateOf(0f) }
    var hasInitializedPill by remember { mutableStateOf(false) }
    var lastItemCount by remember { mutableIntStateOf(items.size) }

    val selectedIndex = items.indexOfFirst { (key, _) ->
        if (key == null && selectedKey == null) {
            true
        } else {
            key != null && selectedKey != null && key.equals(selectedKey, ignoreCase = true)
        }
    }.coerceAtLeast(0)

    val pillLeftPx = remember { Animatable(0f) }
    val pillRightPx = remember { Animatable(0f) }

    val pillColor = MaterialTheme.colorScheme.primary
    val chipSurface = MaterialTheme.colorScheme.surface
    val chipBorder = MaterialTheme.colorScheme.outline
    val selectedTextColor = MaterialTheme.colorScheme.onPrimary
    val unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val tagTextStyle = MaterialTheme.typography.labelLarge

    LaunchedEffect(items.size) {
        if (items.size != lastItemCount) {
            lastItemCount = items.size
            val removed = bounds.keys.removeAll { it >= items.size }
            if (removed) {
                boundsVersion += 1
            }
        }
    }

    LaunchedEffect(selectedIndex, boundsVersion, viewportWidthPx) {
        val (left, width) = bounds[selectedIndex] ?: return@LaunchedEffect
        val right = left + width
        if (!hasInitializedPill) {
            pillLeftPx.snapTo(left)
            pillRightPx.snapTo(right)
            hasInitializedPill = true
        } else if (abs(pillLeftPx.value - left) > 0.5f || abs(pillRightPx.value - right) > 0.5f) {
            val movingRight = left > pillLeftPx.value
            val leftSpec = if (movingRight) NuanceMotion.LiquidTrailSpring else NuanceMotion.LiquidLeadSpring
            val rightSpec = if (movingRight) NuanceMotion.LiquidLeadSpring else NuanceMotion.LiquidTrailSpring
            launch { pillLeftPx.animateTo(left, leftSpec) }
            launch { pillRightPx.animateTo(right, rightSpec) }
        }

        if (viewportWidthPx > 0f && scrollState.maxValue > 0) {
            val targetScroll = ((left + width / 2f) - viewportWidthPx / 2f)
                .roundToInt()
                .coerceIn(0, scrollState.maxValue)
            scrollState.animateScrollTo(
                value = targetScroll,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            )
        }
    }

    fun chipOverlap(index: Int): Float {
        val chipBounds = bounds[index]
        return if (hasInitializedPill && chipBounds != null && chipBounds.second > 0f) {
            val (l, w) = chipBounds
            ((minOf(pillRightPx.value, l + w) - maxOf(pillLeftPx.value, l)) / w).coerceIn(0f, 1f)
        } else {
            if (index == selectedIndex) 1f else 0f
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { viewportWidthPx = it.width.toFloat() },
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(scrollState)
                .drawBehind {
                    if (hasInitializedPill) {
                        val left = pillLeftPx.value
                        val width = (pillRightPx.value - left).coerceAtLeast(0f)
                        if (width > 0f) {
                            drawRoundRect(
                                color = pillColor,
                                topLeft = Offset(left, 0f),
                                size = Size(width, size.height),
                                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                            )
                        }
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, (key, label) ->
                val interactionSource = remember { MutableInteractionSource() }

                Box(
                    modifier = Modifier
                        .onPlaced { coordinates ->
                            val x = coordinates.positionInParent().x
                            val w = coordinates.size.width.toFloat()
                            val prev = bounds[index]
                            if (prev == null || abs(prev.first - x) > 0.5f || abs(prev.second - w) > 0.5f) {
                                bounds[index] = x to w
                                boundsVersion += 1
                            }
                        }
                        .pressScale(interactionSource = interactionSource, pressedScale = 0.95f)
                        .clip(PillCapsuleShape)
                        .drawBehind {
                            val overlap = chipOverlap(index)
                            val staticSelected = !hasInitializedPill && index == selectedIndex
                            val bgColor = if (staticSelected) {
                                pillColor
                            } else {
                                chipSurface.copy(alpha = (1f - overlap).coerceIn(0f, 1f))
                            }
                            val borderAlpha = if (staticSelected) 0f else (1f - overlap).coerceIn(0f, 1f)
                            val cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                            drawRoundRect(
                                color = bgColor,
                                cornerRadius = cornerRadius,
                            )
                            if (borderAlpha > 0.01f) {
                                val strokePx = 1.dp.toPx()
                                drawRoundRect(
                                    color = chipBorder.copy(alpha = borderAlpha),
                                    topLeft = Offset(strokePx / 2f, strokePx / 2f),
                                    size = Size(
                                        (size.width - strokePx).coerceAtLeast(0f),
                                        (size.height - strokePx).coerceAtLeast(0f),
                                    ),
                                    cornerRadius = cornerRadius,
                                    style = Stroke(width = strokePx),
                                )
                            }
                        }
                        .semantics {
                            role = Role.Tab
                            selected = index == selectedIndex
                        }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = {
                                haptics.selectionCommit()
                                onSelect(key)
                            },
                        )
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = label,
                        style = tagTextStyle,
                        color = { lerp(unselectedTextColor, selectedTextColor, chipOverlap(index)) },
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
