package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.example.domain.DataPoint
import com.example.domain.DetectedPeak
import com.example.domain.LinearRegressionResult
import com.example.domain.SpectrumPoint
import com.example.domain.TitrationPoint
import com.example.ui.theme.LabAmber
import com.example.ui.theme.LabBgDeep
import com.example.ui.theme.LabBorder
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabRose

@Composable
fun SpectrumCanvasChart(
    points: List<SpectrumPoint>,
    peaks: List<DetectedPeak>,
    xUnit: String,
    invertX: Boolean,
    modifier: Modifier = Modifier
) {
    if (points.size < 2) return
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(230.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(LabBgDeep)
            .border(1.dp, LabBorder, RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val padLeft = 42f
            val padRight = 18f
            val padTop = 26f
            val padBottom = 34f
            val w = size.width - padLeft - padRight
            val h = size.height - padTop - padBottom
            if (w <= 0f || h <= 0f) return@Canvas

            val minX = points.minOf { it.x }
            val maxX = points.maxOf { it.x }
            val minY = points.minOf { it.y }
            val maxY = points.maxOf { it.y }
            val rangeX = (maxX - minX).takeIf { it > 1e-12 } ?: 1.0
            val rangeY = (maxY - minY).takeIf { it > 1e-12 } ?: 1.0

            fun mapX(x: Double): Float {
                val frac = ((x - minX) / rangeX).toFloat()
                return padLeft + (if (invertX) 1f - frac else frac) * w
            }
            fun mapY(y: Double): Float = padTop + (1f - ((y - minY) / rangeY).toFloat()) * h

            // Grid lines
            for (i in 0..4) {
                val y = padTop + h * i / 4f
                drawLine(Color(0xFF1C2B45), Offset(padLeft, y), Offset(padLeft + w, y), strokeWidth = 1f)
            }
            for (i in 0..4) {
                val x = padLeft + w * i / 4f
                drawLine(Color(0xFF1C2B45), Offset(x, padTop), Offset(x, padTop + h), strokeWidth = 1f)
            }

            // Spectrum curve
            val path = Path()
            val fillPath = Path()
            val ordered = if (invertX) points.sortedByDescending { it.x } else points.sortedBy { it.x }
            ordered.forEachIndexed { idx, p ->
                val px = mapX(p.x)
                val py = mapY(p.y)
                if (idx == 0) {
                    path.moveTo(px, py)
                    fillPath.moveTo(px, padTop + h)
                    fillPath.lineTo(px, py)
                } else {
                    path.lineTo(px, py)
                    fillPath.lineTo(px, py)
                }
            }
            fillPath.lineTo(mapX(ordered.last().x), padTop + h)
            fillPath.close()

            drawPath(
                fillPath,
                brush = Brush.verticalGradient(
                    listOf(LabCyan.copy(alpha = 0.28f), Color.Transparent),
                    startY = padTop,
                    endY = padTop + h
                )
            )
            drawPath(path, color = LabCyan, style = Stroke(width = 3f, cap = StrokeCap.Round))

            // Peaks markers + labels
            val textPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.parseColor("#F59E0B")
                textSize = 23f
                isAntiAlias = true
                textAlign = android.graphics.Paint.Align.CENTER
            }
            val axisPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.parseColor("#94A3B8")
                textSize = 22f
                isAntiAlias = true
            }
            peaks.take(8).forEach { pk ->
                val px = mapX(pk.x)
                val py = mapY(pk.y)
                drawCircle(LabAmber, radius = 6f, center = Offset(px, py))
                drawContext.canvas.nativeCanvas.drawText("%.0f".format(pk.x), px, (py - 10f).coerceAtLeast(18f), textPaint)
            }

            // Axis labels
            axisPaint.textAlign = android.graphics.Paint.Align.LEFT
            val leftLabel = if (invertX) "%.0f".format(maxX) else "%.0f".format(minX)
            val rightLabel = if (invertX) "%.0f".format(minX) else "%.0f".format(maxX)
            drawContext.canvas.nativeCanvas.drawText(leftLabel, padLeft, size.height - 8f, axisPaint)
            axisPaint.textAlign = android.graphics.Paint.Align.RIGHT
            drawContext.canvas.nativeCanvas.drawText("$rightLabel $xUnit", padLeft + w, size.height - 8f, axisPaint)
            axisPaint.textAlign = android.graphics.Paint.Align.LEFT
            drawContext.canvas.nativeCanvas.drawText("%.2f".format(maxY), 2f, padTop + 8f, axisPaint)
            drawContext.canvas.nativeCanvas.drawText("%.2f".format(minY), 2f, padTop + h, axisPaint)
        }
    }
}

@Composable
fun RegressionCanvasChart(
    points: List<DataPoint>,
    outliers: Set<DataPoint>,
    regression: LinearRegressionResult?,
    modifier: Modifier = Modifier
) {
    if (points.size < 2) return
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(LabBgDeep)
            .border(1.dp, LabBorder, RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val padLeft = 46f
            val padRight = 18f
            val padTop = 18f
            val padBottom = 32f
            val w = size.width - padLeft - padRight
            val h = size.height - padTop - padBottom
            if (w <= 0f || h <= 0f) return@Canvas

            val minX = points.minOf { it.x }
            val maxX = points.maxOf { it.x }
            val regVals = regression?.let { listOf(it.slope * minX + it.intercept, it.slope * maxX + it.intercept) }.orEmpty()
            val minY = minOf(points.minOf { it.y }, regVals.minOrNull() ?: Double.MAX_VALUE)
            val maxY = maxOf(points.maxOf { it.y }, regVals.maxOrNull() ?: -Double.MAX_VALUE)
            val rangeX = (maxX - minX).takeIf { it > 1e-12 } ?: 1.0
            val rangeY = (maxY - minY).takeIf { it > 1e-12 } ?: 1.0

            fun mapX(x: Double) = padLeft + (((x - minX) / rangeX).toFloat()) * w
            fun mapY(y: Double) = padTop + (1f - ((y - minY) / rangeY).toFloat()) * h

            for (i in 0..4) {
                val y = padTop + h * i / 4f
                drawLine(Color(0xFF1C2B45), Offset(padLeft, y), Offset(padLeft + w, y), strokeWidth = 1f)
            }

            if (regression != null) {
                drawLine(
                    color = LabEmerald,
                    start = Offset(mapX(minX), mapY(regression.slope * minX + regression.intercept)),
                    end = Offset(mapX(maxX), mapY(regression.slope * maxX + regression.intercept)),
                    strokeWidth = 4f
                )
            }

            points.forEach { p ->
                val isOut = p in outliers
                drawCircle(
                    color = if (isOut) LabRose else LabCyan,
                    radius = if (isOut) 9f else 7f,
                    center = Offset(mapX(p.x), mapY(p.y))
                )
            }

            val axisPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.parseColor("#94A3B8")
                textSize = 22f
                isAntiAlias = true
            }
            drawContext.canvas.nativeCanvas.drawText("%.2f".format(minX), padLeft, size.height - 8f, axisPaint)
            axisPaint.textAlign = android.graphics.Paint.Align.RIGHT
            drawContext.canvas.nativeCanvas.drawText("%.2f".format(maxX), padLeft + w, size.height - 8f, axisPaint)
            axisPaint.textAlign = android.graphics.Paint.Align.LEFT
            drawContext.canvas.nativeCanvas.drawText("%.2f".format(maxY), 2f, padTop + 8f, axisPaint)
            drawContext.canvas.nativeCanvas.drawText("%.2f".format(minY), 2f, padTop + h, axisPaint)
        }
    }
}

@Composable
fun TitrationCanvasChart(
    curve: List<TitrationPoint>,
    equivalenceVolMl: Double,
    equivalencePh: Double,
    currentVolMl: Double,
    currentPh: Double,
    experimentalPoints: List<TitrationPoint>,
    modifier: Modifier = Modifier
) {
    if (curve.size < 2) return
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(235.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(LabBgDeep)
            .border(1.dp, LabBorder, RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val padLeft = 40f
            val padRight = 18f
            val padTop = 20f
            val padBottom = 32f
            val w = size.width - padLeft - padRight
            val h = size.height - padTop - padBottom
            if (w <= 0f || h <= 0f) return@Canvas

            val maxV = maxOf(curve.maxOf { it.volumeMl }, experimentalPoints.maxOfOrNull { it.volumeMl } ?: 0.0).coerceAtLeast(1.0)
            fun mapX(v: Double) = padLeft + (v / maxV).toFloat().coerceIn(0f, 1f) * w
            fun mapY(ph: Double) = padTop + (1f - (ph / 14.0).toFloat().coerceIn(0f, 1f)) * h

            // pH grid lines (0, 3.5, 7, 10.5, 14)
            val axisPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.parseColor("#94A3B8")
                textSize = 22f
                isAntiAlias = true
            }
            listOf(0, 4, 7, 10, 14).forEach { phVal ->
                val y = mapY(phVal.toDouble())
                drawLine(
                    color = if (phVal == 7) LabEmerald.copy(alpha = 0.45f) else Color(0xFF1C2B45),
                    start = Offset(padLeft, y),
                    end = Offset(padLeft + w, y),
                    strokeWidth = if (phVal == 7) 2f else 1f
                )
                drawContext.canvas.nativeCanvas.drawText("$phVal", 6f, y + 7f, axisPaint)
            }

            // Equivalence dashed vertical line
            val eqX = mapX(equivalenceVolMl)
            drawLine(
                color = LabAmber.copy(alpha = 0.7f),
                start = Offset(eqX, padTop),
                end = Offset(eqX, padTop + h),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
            )

            // Theoretical curve
            val path = Path()
            curve.forEachIndexed { idx, pt ->
                val x = mapX(pt.volumeMl)
                val y = mapY(pt.pH)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = LabCyan, style = Stroke(width = 4.5f, cap = StrokeCap.Round))

            // Equivalence dot
            drawCircle(LabAmber, radius = 8f, center = Offset(eqX, mapY(equivalencePh)))

            // Experimental points overlay (distinct coral diamond/circle)
            experimentalPoints.forEach { ep ->
                drawCircle(LabRose, radius = 7.5f, center = Offset(mapX(ep.volumeMl), mapY(ep.pH)))
                drawCircle(Color.White, radius = 3f, center = Offset(mapX(ep.volumeMl), mapY(ep.pH)))
            }

            // Active cursor
            drawCircle(Color.White, radius = 11f, center = Offset(mapX(currentVolMl), mapY(currentPh)))
            drawCircle(LabCyan, radius = 7f, center = Offset(mapX(currentVolMl), mapY(currentPh)))

            drawContext.canvas.nativeCanvas.drawText("0 mL", padLeft, size.height - 8f, axisPaint)
            axisPaint.textAlign = android.graphics.Paint.Align.RIGHT
            drawContext.canvas.nativeCanvas.drawText("%.1f mL".format(maxV), padLeft + w, size.height - 8f, axisPaint)
        }
    }
}

@Composable
fun FlaskIndicatorCanvas(
    liquidColor: Color,
    fillFraction: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val neckTop = h * 0.08f
        val neckBot = h * 0.34f
        val neckHalf = w * 0.14f
        val baseHalf = w * 0.42f
        val cx = w / 2f
        val bot = h * 0.92f

        val flaskPath = Path().apply {
            moveTo(cx - neckHalf, neckTop)
            lineTo(cx - neckHalf, neckBot)
            lineTo(cx - baseHalf, bot)
            lineTo(cx + baseHalf, bot)
            lineTo(cx + neckHalf, neckBot)
            lineTo(cx + neckHalf, neckTop)
        }

        // Liquid trapezoid inside conical flask
        val clamped = fillFraction.coerceIn(0.25f, 0.85f)
        val liquidTop = bot - (bot - neckBot) * clamped
        val progress = ((bot - liquidTop) / (bot - neckBot)).coerceIn(0f, 1f)
        val halfTopW = baseHalf - (baseHalf - neckHalf) * progress

        val liquidPath = Path().apply {
            moveTo(cx - halfTopW, liquidTop)
            lineTo(cx - baseHalf + 3f, bot - 3f)
            lineTo(cx + baseHalf - 3f, bot - 3f)
            lineTo(cx + halfTopW, liquidTop)
            close()
        }

        drawPath(liquidPath, color = liquidColor)
        drawLine(
            Color.White.copy(alpha = 0.45f),
            Offset(cx - halfTopW, liquidTop),
            Offset(cx + halfTopW, liquidTop),
            strokeWidth = 3f
        )
        drawPath(flaskPath, color = Color(0xFF94A3B8), style = Stroke(width = 4f, cap = StrokeCap.Round))
        drawLine(
            Color(0xFFCBD5E1),
            Offset(cx - neckHalf - 5f, neckTop),
            Offset(cx + neckHalf + 5f, neckTop),
            strokeWidth = 5f,
            cap = StrokeCap.Round
        )
    }
}
