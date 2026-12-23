package com.kosic.app.frontend.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kosic.app.R
import com.kosic.app.backend.model.SmoothMixConfig
import com.kosic.app.backend.model.SmoothMixCurves

@Composable
fun SmoothMixCurveGraph(config: SmoothMixConfig) {
    val outColor = MaterialTheme.colorScheme.primary
    val inColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CurveLegendDot(stringResource(R.string.mix_legend_outro), outColor)
                    CurveLegendDot(stringResource(R.string.mix_legend_next_intro), inColor)
                }
                Text(
                    text = "${stringResource(R.string.duration_seconds_short, config.durationSec)} · ${stringResource(config.style.labelRes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp),
            ) {
                val padX = 6.dp.toPx()
                val padY = 8.dp.toPx()
                val plotW = (size.width - padX * 2f).coerceAtLeast(1f)
                val plotH = (size.height - padY * 2f).coerceAtLeast(1f)
                val dash = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)

                drawLine(
                    color = gridColor,
                    start = Offset(padX, padY + plotH * 0.5f),
                    end = Offset(padX + plotW, padY + plotH * 0.5f),
                    strokeWidth = 0.8.dp.toPx(),
                    pathEffect = dash,
                )
                drawLine(
                    color = gridColor,
                    start = Offset(padX + plotW * 0.5f, padY),
                    end = Offset(padX + plotW * 0.5f, padY + plotH),
                    strokeWidth = 0.8.dp.toPx(),
                    pathEffect = dash,
                )

                val steps = 64
                val outPath = Path()
                val outFill = Path()
                val inPath = Path()
                val inFill = Path()
                val bottomY = padY + plotH

                for (i in 0..steps) {
                    val t = i.toFloat() / steps.toFloat()
                    val (og, ig) = SmoothMixCurves.evaluateGains(t, config.style, config.curveBias)
                    val x = padX + t * plotW
                    val oy = padY + (1f - og) * plotH
                    val iy = padY + (1f - ig) * plotH

                    if (i == 0) {
                        outPath.moveTo(x, oy)
                        outFill.moveTo(x, bottomY)
                        outFill.lineTo(x, oy)
                        inPath.moveTo(x, iy)
                        inFill.moveTo(x, bottomY)
                        inFill.lineTo(x, iy)
                    } else {
                        outPath.lineTo(x, oy)
                        outFill.lineTo(x, oy)
                        inPath.lineTo(x, iy)
                        inFill.lineTo(x, iy)
                    }
                }
                outFill.lineTo(padX + plotW, bottomY)
                outFill.close()
                inFill.lineTo(padX + plotW, bottomY)
                inFill.close()

                drawPath(
                    path = outFill,
                    brush = Brush.verticalGradient(
                        colors = listOf(outColor.copy(alpha = 0.16f), Color.Transparent),
                        startY = padY,
                        endY = bottomY,
                    ),
                )
                drawPath(
                    path = inFill,
                    brush = Brush.verticalGradient(
                        colors = listOf(inColor.copy(alpha = 0.16f), Color.Transparent),
                        startY = padY,
                        endY = bottomY,
                    ),
                )
                drawPath(
                    path = outPath,
                    color = outColor,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawPath(
                    path = inPath,
                    color = inColor,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
    }
}

@Composable
private fun CurveLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
