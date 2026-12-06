package com.shidda.app.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.shidda.app.domain.PrEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Phase 6 — progress chart, drawn with Canvas (no chart library).
 *
 * Rule 3: a single recorded session is NOT an empty chart. One point
 * is drawn large, with its value and date labelled clearly, plus the
 * note "جلسة واحدة مسجلة — هذه بدايتك". Two or more points draw a
 * line with dots and value labels.
 */
@Composable
fun ProgressChart(
    points: List<PrEngine.ProgressPoint>,
    valueSelector: (PrEngine.ProgressPoint) -> Double,
    valueLabel: String,
    unit: String,
) {
    val textMeasurer = rememberTextMeasurer()
    // drawText's `style` takes a TextStyle (not a SpanStyle).
    val textStyle = MaterialTheme.typography.bodySmall
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val dateFormat = SimpleDateFormat("d/M", Locale("ar", "EG"))

    Column(Modifier.fillMaxWidth()) {
        Text("$valueLabel ($unit)", style = MaterialTheme.typography.titleMedium)
        if (points.isEmpty()) {
            Text(
                "لا توجد جلسات مكتملة لهذا التمرين بعد — أكمل مجموعة واحدة وستظهر هنا.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
            return
        }
        if (points.size == 1) {
            val point = points[0]
            val value = valueSelector(point)
            Text(
                "جلسة واحدة مسجلة — هذه بدايتك 💪",
                style = MaterialTheme.typography.bodyMedium,
                color = primary,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                "${dateFormat.format(Date(point.startedAt))} — $value $unit",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Canvas(
            modifier = Modifier.fillMaxWidth().height(180.dp).padding(top = 8.dp),
        ) {
            val values = points.map(valueSelector)
            val minValue = (values.minOrNull() ?: 0.0).coerceAtMost(0.0)
            val maxValue = values.maxOrNull() ?: 0.0
            val range = (maxValue - minValue).takeIf { it > 0 } ?: 1.0
            val leftPad = 48f
            val rightPad = 16f
            val topPad = 24f
            val bottomPad = 28f
            val plotWidth = size.width - leftPad - rightPad
            val plotHeight = size.height - topPad - bottomPad

            fun xFor(index: Int): Float =
                if (points.size == 1) leftPad + plotWidth / 2
                else leftPad + plotWidth * index / (points.size - 1)

            fun yFor(value: Double): Float =
                (topPad + plotHeight * (1 - (value - minValue) / range)).toFloat()

            // Baseline.
            drawLine(
                color = onSurface.copy(alpha = 0.3f),
                start = Offset(leftPad, topPad + plotHeight),
                end = Offset(leftPad + plotWidth, topPad + plotHeight),
                strokeWidth = 2f,
            )
            // Max label.
            drawText(
                textMeasurer, maxValue.toInt().toString(),
                topLeft = Offset(0f, topPad - 8f), style = textStyle,
            )
            // Line through points (only when there are 2+).
            if (points.size > 1) {
                val path = Path().apply {
                    points.forEachIndexed { index, point ->
                        val x = xFor(index)
                        val y = yFor(valueSelector(point))
                        if (index == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
                drawPath(path, color = primary, style = Stroke(width = 5f))
            }
            // Points + value labels + dates.
            points.forEachIndexed { index, point ->
                val x = xFor(index)
                val y = yFor(valueSelector(point))
                val radius = if (points.size == 1) 14f else 9f
                drawCircle(color = primary, radius = radius, center = Offset(x, y))
                drawCircle(color = Color.White, radius = radius * 0.45f, center = Offset(x, y))
                val valueText = valueSelector(point).toInt().toString()
                drawText(
                    textMeasurer, valueText,
                    topLeft = Offset((x - 12f).coerceAtLeast(0f), (y - 28f).coerceAtLeast(0f)),
                    style = textStyle,
                )
                drawText(
                    textMeasurer, dateFormat.format(Date(point.startedAt)),
                    topLeft = Offset((x - 16f).coerceAtLeast(0f), topPad + plotHeight + 6f),
                    style = textStyle,
                )
            }
        }
    }
}
