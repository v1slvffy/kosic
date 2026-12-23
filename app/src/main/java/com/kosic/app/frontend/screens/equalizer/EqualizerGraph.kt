package com.kosic.app.frontend.screens.equalizer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kosic.app.R
import com.kosic.app.backend.dsp.EqualizerDspMath
import com.kosic.app.backend.model.EqualizerConfig
import com.kosic.app.backend.model.EqualizerDefaults
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Spacious, smooth cubic-Bezier EQ frequency response graph with direct touch/drag
 * band sculpting and synchronized highlight with the sliders below.
 */
@Composable
internal fun EqualizerResponseGraphCard(
    config: EqualizerConfig,
    activeBandIndex: Int?,
    onActiveBandChange: (Int?) -> Unit,
    onSetBand: (Int, Float) -> Unit,
) {
    val curveColor = if (config.enabled) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    }
    val guideColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    val zeroLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
    val nodeOuterColor = MaterialTheme.colorScheme.surfaceContainerLow
    val nodeHaloColor = MaterialTheme.colorScheme.primaryContainer

    val currentOnSetBand by rememberUpdatedState(onSetBand)
    val currentOnActiveChange by rememberUpdatedState(onActiveBandChange)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    var draggingBand by remember { mutableIntStateOf(-1) }

    val padLeftPx = with(density) { 30.dp.toPx() }
    val padRightPx = with(density) { 12.dp.toPx() }
    val padTopPx = with(density) { 14.dp.toPx() }
    val padBottomPx = with(density) { 14.dp.toPx() }

    val minLog = remember { ln(20.0) }
    val maxLog = remember { ln(20000.0) }
    val maxDbRange = 18f

    fun nearestBandForX(xPx: Float): Int {
        val plotW = (canvasSize.width - padLeftPx - padRightPx).coerceAtLeast(1f)
        var bestIdx = 0
        var bestDist = Float.MAX_VALUE
        EqualizerDefaults.BAND_FREQUENCIES_HZ.forEachIndexed { idx, hz ->
            val norm = ((ln(hz.toDouble()) - minLog) / (maxLog - minLog)).toFloat().coerceIn(0f, 1f)
            val bx = padLeftPx + norm * plotW
            val d = abs(xPx - bx)
            if (d < bestDist) {
                bestDist = d
                bestIdx = idx
            }
        }
        return bestIdx
    }

    fun yToBandDb(yPx: Float): Float {
        val plotH = (canvasSize.height - padTopPx - padBottomPx).coerceAtLeast(1f)
        val norm = ((yPx - padTopPx) / plotH).coerceIn(0f, 1f)
        val raw = maxDbRange - norm * (2f * maxDbRange)
        val snapped = (raw * 2f).roundToInt() / 2f
        return if (abs(snapped) < 0.35f) 0f else snapped.coerceIn(-15f, 15f)
    }

    val prebuiltFilters = remember(config) {
        if (config.enabled) EqualizerDspMath.buildFilters(config, 48_000) else emptyArray()
    }

    val responsePoints = remember(config, prebuiltFilters) {
        val sampleCount = 96
        FloatArray(sampleCount) { i ->
            val t = i.toDouble() / (sampleCount - 1).toDouble()
            val freq = exp(minLog + t * (maxLog - minLog))
            if (config.enabled) {
                EqualizerDspMath.evaluateResponseDb(prebuiltFilters, config.preampDb, freq)
            } else 0f
        }
    }

    val bandNodeDbs = remember(config, prebuiltFilters) {
        FloatArray(EqualizerDefaults.BAND_FREQUENCIES_HZ.size) { i ->
            if (config.enabled) {
                EqualizerDspMath.evaluateResponseDb(
                    prebuiltFilters,
                    config.preampDb,
                    EqualizerDefaults.BAND_FREQUENCIES_HZ[i].toDouble(),
                )
            } else 0f
        }
    }

    val peakDb = remember(responsePoints) { responsePoints.maxOrNull() ?: 0f }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(stringResource(R.string.eq_graph_title), style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = stringResource(R.string.eq_drag_graph_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (activeBandIndex != null && activeBandIndex in EqualizerDefaults.BAND_LABELS.indices) {
                    val hzLbl = EqualizerDefaults.BAND_LABELS[activeBandIndex]
                    val dbVal = config.bandGainsDb.getOrElse(activeBandIndex) { 0f }
                    MetricChip(
                        text = "$hzLbl Hz · ${formatDb(dbVal)}",
                        highlighted = true,
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MetricChip(stringResource(R.string.eq_metric_pre, formatDb(config.preampDb)))
                        MetricChip(stringResource(R.string.eq_metric_peak, formatDb(peakDb)))
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = { offset ->
                                    val idx = nearestBandForX(offset.x)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentOnSetBand(idx, 0f)
                                },
                                onTap = { offset ->
                                    val idx = nearestBandForX(offset.x)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentOnActiveChange(idx)
                                    currentOnSetBand(idx, yToBandDb(offset.y))
                                },
                            )
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val idx = nearestBandForX(offset.x)
                                    draggingBand = idx
                                    currentOnActiveChange(idx)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentOnSetBand(idx, yToBandDb(offset.y))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val idx = nearestBandForX(change.position.x)
                                    if (idx != draggingBand) {
                                        draggingBand = idx
                                        currentOnActiveChange(idx)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    currentOnSetBand(idx, yToBandDb(change.position.y))
                                },
                                onDragEnd = {
                                    draggingBand = -1
                                    currentOnActiveChange(null)
                                },
                                onDragCancel = {
                                    draggingBand = -1
                                    currentOnActiveChange(null)
                                },
                            )
                        },
                ) {
                    val plotW = (size.width - padLeftPx - padRightPx).coerceAtLeast(1f)
                    val plotH = (size.height - padTopPx - padBottomPx).coerceAtLeast(1f)

                    fun dbToY(db: Float): Float {
                        val norm = (maxDbRange - db.coerceIn(-maxDbRange, maxDbRange)) / (2f * maxDbRange)
                        return padTopPx + norm * plotH
                    }

                    fun freqToX(hz: Double): Float {
                        val norm = ((ln(hz) - minLog) / (maxLog - minLog)).toFloat().coerceIn(0f, 1f)
                        return padLeftPx + norm * plotW
                    }

                    // Horizontal reference lines
                    val dash = PathEffect.dashPathEffect(floatArrayOf(5f, 7f), 0f)
                    listOf(12f, 6f, 0f, -6f, -12f).forEach { db ->
                        val y = dbToY(db)
                        drawLine(
                            color = if (db == 0f) zeroLineColor else gridColor,
                            start = Offset(padLeftPx, y),
                            end = Offset(padLeftPx + plotW, y),
                            strokeWidth = if (db == 0f) 1.4.dp.toPx() else 0.75.dp.toPx(),
                            pathEffect = if (db == 0f) null else dash,
                        )
                    }

                    // Subtle vertical octave grid lines
                    listOf(31.0, 125.0, 500.0, 2000.0, 8000.0, 16000.0).forEach { hz ->
                        val x = freqToX(hz)
                        drawLine(
                            color = gridColor.copy(alpha = 0.45f),
                            start = Offset(x, padTopPx),
                            end = Offset(x, padTopPx + plotH),
                            strokeWidth = 0.7.dp.toPx(),
                        )
                    }

                    // Smooth cubic Bezier path through response points
                    val zeroY = dbToY(0f)
                    val count = responsePoints.size
                    val pts = Array(count) { i ->
                        Offset(
                            x = padLeftPx + (i.toFloat() / (count - 1).toFloat()) * plotW,
                            y = dbToY(responsePoints[i]),
                        )
                    }

                    val curvePath = Path()
                    val fillPath = Path()
                    curvePath.moveTo(pts[0].x, pts[0].y)
                    fillPath.moveTo(pts[0].x, zeroY)
                    fillPath.lineTo(pts[0].x, pts[0].y)

                    for (i in 0 until count - 1) {
                        val p0 = pts[(i - 1).coerceAtLeast(0)]
                        val p1 = pts[i]
                        val p2 = pts[i + 1]
                        val p3 = pts[(i + 2).coerceAtMost(count - 1)]

                        val cp1x = p1.x + (p2.x - p0.x) / 6f
                        val cp1y = p1.y + (p2.y - p0.y) / 6f
                        val cp2x = p2.x - (p3.x - p1.x) / 6f
                        val cp2y = p2.y - (p3.y - p1.y) / 6f

                        curvePath.cubicTo(cp1x, cp1y, cp2x, cp2y, p2.x, p2.y)
                        fillPath.cubicTo(cp1x, cp1y, cp2x, cp2y, p2.x, p2.y)
                    }
                    fillPath.lineTo(pts.last().x, zeroY)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(curveColor.copy(alpha = 0.22f), curveColor.copy(alpha = 0.03f)),
                            startY = padTopPx,
                            endY = padTopPx + plotH,
                        ),
                    )
                    drawPath(
                        path = curvePath,
                        color = curveColor,
                        style = Stroke(width = 3.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )

                    // Vertical focus line on active band
                    if (activeBandIndex != null && activeBandIndex in EqualizerDefaults.BAND_FREQUENCIES_HZ.indices) {
                        val ax = freqToX(EqualizerDefaults.BAND_FREQUENCIES_HZ[activeBandIndex].toDouble())
                        drawLine(
                            color = guideColor,
                            start = Offset(ax, padTopPx),
                            end = Offset(ax, padTopPx + plotH),
                            strokeWidth = 1.6.dp.toPx(),
                        )
                    }

                    // 10 draggable control nodes
                    for (i in EqualizerDefaults.BAND_FREQUENCIES_HZ.indices) {
                        val cx = freqToX(EqualizerDefaults.BAND_FREQUENCIES_HZ[i].toDouble())
                        val cy = dbToY(bandNodeDbs[i])
                        val isSelected = activeBandIndex == i
                        if (isSelected) {
                            drawCircle(color = nodeHaloColor, radius = 11.dp.toPx(), center = Offset(cx, cy))
                        }
                        drawCircle(
                            color = nodeOuterColor,
                            radius = if (isSelected) 7.dp.toPx() else 5.2.dp.toPx(),
                            center = Offset(cx, cy),
                        )
                        drawCircle(
                            color = curveColor,
                            radius = if (isSelected) 4.6.dp.toPx() else 3.4.dp.toPx(),
                            center = Offset(cx, cy),
                        )
                    }
                }

                // Clean left dB labels
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("+15", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("-15", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 30.dp, end = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf("31Hz", "125", "500", "2kHz", "8kHz", "16kHz").forEach { lbl ->
                    Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun MetricChip(
    text: String,
    highlighted: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}
