package com.kosic.app.frontend.screens.equalizer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kosic.app.R
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Spacious, comfortable vertical EQ fader with center-zero fill, larger touch area,
 * synchronized highlight, and double-tap to zero.
 */
@Composable
internal fun VerticalEqBandSlider(
    label: String,
    valueDb: Float,
    minDb: Float,
    maxDb: Float,
    accentColor: Color,
    active: Boolean,
    highlighted: Boolean = false,
    onDragFocusChange: (Boolean) -> Unit = {},
    onValueChange: (Float) -> Unit,
) {
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFocus by rememberUpdatedState(onDragFocusChange)
    val haptic = LocalHapticFeedback.current
    var trackHeightPx by remember { mutableIntStateOf(1) }

    val clamped = valueDb.coerceIn(minDb, maxDb)
    val activeColor = if (active) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    fun yToDb(yPx: Float): Float {
        val norm = (1f - (yPx / trackHeightPx.toFloat())).coerceIn(0f, 1f)
        val raw = minDb + norm * (maxDb - minDb)
        val snapped = (raw * 2f).roundToInt() / 2f
        return if (abs(snapped) < 0.35f) 0f else snapped.coerceIn(minDb, maxDb)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .width(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                else Color.Transparent
            )
            .padding(vertical = 8.dp),
    ) {
        Text(
            text = formatShortDb(clamped),
            style = MaterialTheme.typography.labelSmall,
            color = if (abs(clamped) > 0.1f && active) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )

        Canvas(
            modifier = Modifier
                .width(42.dp)
                .height(212.dp)
                .onSizeChanged { trackHeightPx = it.height.coerceAtLeast(1) }
                .pointerInput(minDb, maxDb) {
                    detectTapGestures(
                        onDoubleTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnChange(0f)
                        },
                        onTap = { offset -> currentOnChange(yToDb(offset.y)) },
                    )
                }
                .pointerInput(minDb, maxDb) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            currentOnFocus(true)
                            currentOnChange(yToDb(offset.y))
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            currentOnChange(yToDb(change.position.y))
                        },
                        onDragEnd = { currentOnFocus(false) },
                        onDragCancel = { currentOnFocus(false) },
                    )
                },
        ) {
            val centerX = size.width / 2f
            val trackW = 8.dp.toPx()
            val padY = 12.dp.toPx()
            val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
            val zeroY = padY + ((maxDb - 0f) / (maxDb - minDb)) * usableH
            val thumbY = padY + ((maxDb - clamped) / (maxDb - minDb)) * usableH

            drawRoundRect(
                color = trackColor,
                topLeft = Offset(centerX - trackW / 2f, padY),
                size = Size(trackW, usableH),
                cornerRadius = CornerRadius(trackW / 2f, trackW / 2f),
            )
            drawLine(
                color = activeColor.copy(alpha = 0.45f),
                start = Offset(centerX - 12.dp.toPx(), zeroY),
                end = Offset(centerX + 12.dp.toPx(), zeroY),
                strokeWidth = 1.3.dp.toPx(),
            )
            val fillTop = minOf(zeroY, thumbY)
            val fillH = abs(thumbY - zeroY).coerceAtLeast(2f)
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(centerX - trackW / 2f, fillTop),
                size = Size(trackW, fillH),
                cornerRadius = CornerRadius(trackW / 2f, trackW / 2f),
            )
            val thumbW = if (highlighted) 28.dp.toPx() else 24.dp.toPx()
            val thumbH = if (highlighted) 15.dp.toPx() else 13.dp.toPx()
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(centerX - thumbW / 2f, thumbY - thumbH / 2f),
                size = Size(thumbW, thumbH),
                cornerRadius = CornerRadius(thumbH / 2f, thumbH / 2f),
            )
        }

        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlighted) activeColor else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}

@Composable
internal fun ToneControlRow(
    title: String,
    subtitle: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onReset: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(valueLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                if (abs(value) > 0.04f) {
                    TextButton(
                        onClick = onReset,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(stringResource(R.string.action_reset), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
        )
    }
}

internal fun formatDb(db: Float): String {
    val snapped = (db * 10f).roundToInt() / 10f
    return when {
        snapped > 0.05f -> "+%.1f dB".format(snapped)
        snapped < -0.05f -> "%.1f dB".format(snapped)
        else -> "0.0 dB"
    }
}

internal fun formatShortDb(db: Float): String {
    val snapped = (db * 10f).roundToInt() / 10f
    return when {
        snapped > 0.05f -> "+%.1f".format(snapped)
        snapped < -0.05f -> "%.1f".format(snapped)
        else -> "0"
    }
}
