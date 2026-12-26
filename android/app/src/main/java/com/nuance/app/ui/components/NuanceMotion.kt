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
import androidx.compose.animation.togetherWith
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

object NuanceMotion {
    val LiquidLeadSpring: SpringSpec<Float> = spring(dampingRatio = 0.80f, stiffness = 560f)
    val LiquidTrailSpring: SpringSpec<Float> = spring(dampingRatio = 0.84f, stiffness = 320f)
    val DragLiftSpring: SpringSpec<Float> = spring(dampingRatio = 0.76f, stiffness = 500f)
    val PressScaleSpring: SpringSpec<Float> = spring(dampingRatio = 0.72f, stiffness = 620f)
    val ProgressSpring: SpringSpec<Float> = spring(dampingRatio = 0.88f, stiffness = 280f)
    val ExpandSpring: SpringSpec<IntSize> = spring(dampingRatio = 0.84f, stiffness = 420f)
    val CollapseSpring: SpringSpec<IntSize> = spring(dampingRatio = 0.90f, stiffness = 480f)
    val ColorSpec: TweenSpec<Color> = tween(durationMillis = 220, easing = FastOutSlowInEasing)

    fun directionalSlideFade(
        movingForward: Boolean,
        slideFraction: Float = 0.08f,
    ): ContentTransform {
        val enter = slideInHorizontally(
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        ) { fullWidth ->
            val offset = (fullWidth * slideFraction).roundToInt()
            if (movingForward) offset else -offset
        } + fadeIn(
            animationSpec = tween(durationMillis = 220, easing = LinearOutSlowInEasing),
        )
        val exit = slideOutHorizontally(
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        ) { fullWidth ->
            val offset = (fullWidth * (slideFraction * 0.75f)).roundToInt()
            if (movingForward) -offset else offset
        } + fadeOut(
            animationSpec = tween(durationMillis = 150, easing = FastOutLinearInEasing),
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
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) pressedScale else 1f,
        animationSpec = NuanceMotion.PressScaleSpring,
        label = "pressScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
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
    var pendingIndex by remember { mutableStateOf<Int?>(null) }
    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var trackHeightPx by remember { mutableFloatStateOf(0f) }

    val currentItems by rememberUpdatedState(items)
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentTouchSlop by rememberUpdatedState(viewConfig.touchSlop)

    LaunchedEffect(selectedIndex) {
        if (pendingIndex == selectedIndex) {
            pendingIndex = null
        }
    }

    LaunchedEffect(selectedIndex, items.size, isDragging, pendingIndex) {
        if (isDragging) return@LaunchedEffect
        val maxIdx = (items.size - 1).coerceAtLeast(0)
        val targetIndex = (pendingIndex ?: selectedIndex).coerceIn(0, maxIdx)
        val targetLeft = targetIndex.toFloat()
        val targetRight = targetLeft + 1f
        if (pillLeft.value > maxIdx.toFloat() || pillRight.value > items.size.toFloat()) {
            pillLeft.snapTo(targetLeft)
            pillRight.snapTo(targetRight)
            return@LaunchedEffect
        }
        val movingRight = targetLeft > pillLeft.value
        val leftSpec = if (movingRight) NuanceMotion.LiquidTrailSpring else NuanceMotion.LiquidLeadSpring
        val rightSpec = if (movingRight) NuanceMotion.LiquidLeadSpring else NuanceMotion.LiquidTrailSpring
        launch { pillLeft.animateTo(targetLeft, leftSpec) }
        launch { pillRight.animateTo(targetRight, rightSpec) }
    }

    val dragScale by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.035f
            isPressed -> 0.985f
            else -> 1f
        },
        animationSpec = NuanceMotion.DragLiftSpring,
        label = "segmentedDragScale",
    )
    val dragSheenAlpha = ((dragScale - 1f) / 0.035f).coerceIn(0f, 1f) * 0.14f

    val containerWidthModifier = if (equalWidth) Modifier else Modifier.width(IntrinsicSize.Max)

    Box(
        modifier = modifier
            .then(containerWidthModifier)
            .clip(trackShape)
            .background(trackColor, trackShape)
            .border(1.dp, trackBorderColor, trackShape)
            .padding(trackPadding),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged {
                    trackWidthPx = it.width.toFloat()
                    trackHeightPx = it.height.toFloat()
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val list = currentItems
                        if (trackWidthPx <= 0f || list.isEmpty()) return@awaitEachGesture
                        val slotWidth = trackWidthPx / list.size
                        val startPos = down.position
                        var prevX = down.position.x
                        var hoveredIndex = (down.position.x / slotWidth).toInt().coerceIn(0, list.lastIndex)
                        var localDragging = false
                        var abortedForScroll = false
                        var committedIndex: Int? = null
                        isPressed = true

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (localDragging) {
                                        change.consume()
                                        committedIndex = hoveredIndex
                                        if (hoveredIndex != currentSelectedIndex) {
                                            pendingIndex = hoveredIndex
                                            haptics.selectionCommit()
                                            currentOnSelect(list[hoveredIndex])
                                        }
                                    } else if (change.position.y in -24f..(trackHeightPx + 24f)) {
                                        val tappedIndex = (change.position.x / slotWidth)
                                            .toInt()
                                            .coerceIn(0, list.lastIndex)
                                        committedIndex = tappedIndex
                                        if (tappedIndex != currentSelectedIndex) {
                                            pendingIndex = tappedIndex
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
                                    val centerSlot = (change.position.x / slotWidth)
                                        .coerceIn(0.5f, list.size - 0.5f)
                                    val stretch = ((change.position.x - prevX) / slotWidth * 0.25f)
                                        .coerceIn(-0.08f, 0.08f)
                                    prevX = change.position.x
                                    val dragL = (centerSlot - 0.5f + minOf(0f, stretch))
                                        .coerceIn(0f, (list.size - 1).toFloat())
                                    val dragR = (centerSlot + 0.5f + maxOf(0f, stretch))
                                        .coerceIn(1f, list.size.toFloat())
                                    scope.launch {
                                        pillLeft.snapTo(dragL)
                                        pillRight.snapTo(dragR)
                                    }
                                    val newHover = centerSlot.toInt().coerceIn(0, list.lastIndex)
                                    if (newHover != hoveredIndex) {
                                        hoveredIndex = newHover
                                        haptics.boundaryTick()
                                    }
                                }
                            }
                        } finally {
                            isDragging = false
                            isPressed = false
                            if (!abortedForScroll && localDragging) {
                                val settleIdx = (committedIndex ?: currentSelectedIndex)
                                    .coerceIn(0, list.lastIndex)
                                val targetL = settleIdx.toFloat()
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
                    val slotWidth = size.width / items.size
                    val leftPx = pillLeft.value * slotWidth
                    val rightPx = pillRight.value * slotWidth
                    val pillW = (rightPx - leftPx).coerceAtLeast(0f)
                    if (pillW > 0f) {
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
                                        brush = Brush.verticalGradient(
                                            listOf(
                                                Color.White.copy(alpha = dragSheenAlpha),
                                                Color.Transparent,
                                            ),
                                        ),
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
                    val overlap = (minOf(pillRight.value, index + 1f) - maxOf(pillLeft.value, index.toFloat()))
                        .coerceIn(0f, 1f)
                    val contentColor = lerp(unselectedTextColor, selectedTextColor, overlap)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .semantics(mergeDescendants = true) {
                                role = Role.Tab
                                selected = index == selectedIndex
                                onClick {
                                    if (index != selectedIndex) {
                                        pendingIndex = index
                                        haptics.selectionCommit()
                                        onSelect(item)
                                    }
                                    true
                                }
                            }
                            .padding(itemPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = labelOf(item),
                            style = textStyle,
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
    val bounds = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }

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

    val activeBounds = bounds[selectedIndex]
    val pillColor = MaterialTheme.colorScheme.primary
    val chipSurface = MaterialTheme.colorScheme.surface
    val chipBorder = MaterialTheme.colorScheme.outline
    val selectedTextColor = MaterialTheme.colorScheme.onPrimary
    val unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    LaunchedEffect(items.size) {
        if (items.size != lastItemCount) {
            lastItemCount = items.size
            bounds.keys.filter { it >= items.size }.toList().forEach { bounds.remove(it) }
        }
    }

    LaunchedEffect(selectedIndex, activeBounds, viewportWidthPx) {
        val (left, width) = activeBounds ?: return@LaunchedEffect
        val right = left + width
        if (!hasInitializedPill) {
            pillLeftPx.snapTo(left)
            pillRightPx.snapTo(right)
            hasInitializedPill = true
        } else {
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
                val chipBounds = bounds[index]
                val overlap = if (hasInitializedPill && chipBounds != null && chipBounds.second > 0f) {
                    val (l, w) = chipBounds
                    ((minOf(pillRightPx.value, l + w) - maxOf(pillLeftPx.value, l)) / w).coerceIn(0f, 1f)
                } else {
                    if (index == selectedIndex) 1f else 0f
                }

                val shape = RoundedCornerShape(999.dp)
                val staticSelected = !hasInitializedPill && index == selectedIndex
                val chipBg = if (staticSelected) {
                    pillColor
                } else {
                    chipSurface.copy(alpha = (1f - overlap).coerceIn(0f, 1f))
                }
                val chipBorderAlpha = if (staticSelected) 0f else (1f - overlap).coerceIn(0f, 1f)
                val textColor = lerp(unselectedTextColor, selectedTextColor, overlap)

                Box(
                    modifier = Modifier
                        .onPlaced { coordinates ->
                            bounds[index] = coordinates.positionInParent().x to coordinates.size.width.toFloat()
                        }
                        .pressScale(interactionSource = interactionSource, pressedScale = 0.95f)
                        .clip(shape)
                        .background(chipBg, shape)
                        .then(
                            if (chipBorderAlpha > 0.01f) {
                                Modifier.border(1.dp, chipBorder.copy(alpha = chipBorderAlpha), shape)
                            } else {
                                Modifier
                            },
                        )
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
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
