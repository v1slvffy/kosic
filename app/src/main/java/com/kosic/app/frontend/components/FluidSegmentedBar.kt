package com.kosic.app.frontend.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Monolyst-inspired fluid segmented selector with a frame-0 zero-glitch
 * spring-gliding indicator, tap support, and horizontal finger scrubbing.
 */
@Composable
fun <T> FluidSegmentedBar(
    items: List<T>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    indicatorColor: Color = MaterialTheme.colorScheme.primaryContainer,
    selectedContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    unselectedContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    height: Dp = 44.dp,
    cornerRadius: Dp = 22.dp,
    innerPadding: Dp = 4.dp,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    itemContent: @Composable (item: T, selected: Boolean, contentColor: Color) -> Unit,
) {
    if (items.isEmpty()) return

    val count = items.size
    val currentOnSelect by rememberUpdatedState(onSelect)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFloat by remember { mutableFloatStateOf(selectedIndex.coerceIn(0, count - 1).toFloat()) }
    var lastHapticIdx by remember { mutableIntStateOf(selectedIndex) }

    val hasActivePill = isScrubbing || selectedIndex in 0 until count
    val safeSelected = selectedIndex.coerceIn(0, count - 1)

    val animatedIndex by animateFloatAsState(
        targetValue = if (isScrubbing) scrubFloat else safeSelected.toFloat(),
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 500f),
        label = "fluidPillPos",
    )

    val pillScale by animateFloatAsState(
        targetValue = if (isScrubbing) 0.96f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "fluidPillScale",
    )

    val displayPos = (if (isScrubbing) scrubFloat else animatedIndex).coerceIn(0f, (count - 1).toFloat())
    val activeHighlightIndex = if (isScrubbing) {
        scrubFloat.roundToInt().coerceIn(0, count - 1)
    } else {
        selectedIndex
    }

    val safeCorner = cornerRadius.coerceAtLeast(0.dp)
    val safePillCorner = (cornerRadius - innerPadding).coerceAtLeast(8.dp)

    Surface(
        shape = RoundedCornerShape(safeCorner),
        color = containerColor,
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation,
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val innerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val slotWidthDp = maxWidth / count
            val slotWidthPx = innerWidthPx / count.toFloat()

            val gestureModifier = if (enabled) {
                Modifier
                    .pointerInput(count, innerWidthPx) {
                        detectTapGestures { offset ->
                            val idx = (offset.x / slotWidthPx).toInt().coerceIn(0, count - 1)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnSelect(idx)
                        }
                    }
                    .pointerInput(count, innerWidthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val startPos = ((offset.x / slotWidthPx) - 0.5f).coerceIn(0f, (count - 1).toFloat())
                                isScrubbing = true
                                scrubFloat = startPos
                                lastHapticIdx = startPos.roundToInt().coerceIn(0, count - 1)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val pos = ((change.position.x / slotWidthPx) - 0.5f).coerceIn(0f, (count - 1).toFloat())
                                scrubFloat = pos
                                val snapped = pos.roundToInt().coerceIn(0, count - 1)
                                if (snapped != lastHapticIdx) {
                                    lastHapticIdx = snapped
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                            onDragEnd = {
                                val finalIdx = scrubFloat.roundToInt().coerceIn(0, count - 1)
                                isScrubbing = false
                                currentOnSelect(finalIdx)
                            },
                            onDragCancel = { isScrubbing = false },
                        )
                    }
            } else {
                Modifier
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(gestureModifier),
            ) {
                if (hasActivePill) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset((displayPos * slotWidthPx).roundToInt(), 0) }
                            .width(slotWidthDp)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = pillScale
                                scaleY = pillScale
                            }
                            .clip(RoundedCornerShape(safePillCorner))
                            .background(indicatorColor),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items.forEachIndexed { idx, item ->
                        val isSelected = idx == activeHighlightIndex
                        val tint by animateColorAsState(
                            targetValue = if (isSelected) selectedContentColor else unselectedContentColor,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "fluidItemTint_$idx",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center,
                        ) {
                            itemContent(item, isSelected, tint)
                        }
                    }
                }
            }
        }
    }
}
