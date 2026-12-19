package com.example.domain

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

data class DataPoint(val x: Double, val y: Double)

data class LinearRegressionResult(
    val slope: Double,
    val intercept: Double,
    val rSquared: Double,
    val slopeStdError: Double,
    val interceptStdError: Double,
    val residualStdDev: Double
)

data class StatsAnalysisResult(
    val points: List<DataPoint>,
    val count: Int,
    val meanY: Double,
    val medianY: Double,
    val varianceY: Double,
    val stdDevY: Double,
    val stdUncertaintyY: Double,
    val minY: Double,
    val maxY: Double,
    val q1Y: Double,
    val q3Y: Double,
    val iqrOutliers: List<DataPoint>,
    val regression: LinearRegressionResult?,
    val rmseVsTheory: Double?
)

object DataStatsEngine {
    fun parseCsv(rawText: String): Result<List<DataPoint>> {
        val points = mutableListOf<DataPoint>()
        for (line in rawText.lineSequence()) {
            val t = line.trim()
            if (t.isEmpty() || t.startsWith("#")) continue
            val cols = t.split(Regex("[,;\\t ]+")).filter { it.isNotEmpty() }
            if (cols.size >= 2) {
                val x = cols[0].toDoubleOrNull()
                val y = cols[1].toDoubleOrNull()
                if (x != null && y != null && x.isFinite() && y.isFinite()) {
                    points += DataPoint(x, y)
                }
            } else if (cols.size == 1) {
                val y = cols[0].toDoubleOrNull()
                if (y != null && y.isFinite()) {
                    points += DataPoint((points.size + 1).toDouble(), y)
                }
            }
        }
        if (points.size < 2) {
            return Result.failure(IllegalArgumentException("Cần ít nhất 2 dòng số liệu hợp lệ (x, y) hoặc danh sách y."))
        }
        return Result.success(points)
    }

    fun analyze(points: List<DataPoint>, theoreticalY: ((Double) -> Double)? = null): Result<StatsAnalysisResult> {
        if (points.size < 2) {
            return Result.failure(IllegalArgumentException("Cần tối thiểu 2 điểm dữ liệu."))
        }
        val ys = points.map { it.y }
        val n = ys.size
        val mean = ys.average()
        val sorted = ys.sorted()
        val median = percentile(sorted, 50.0)
        val q1 = percentile(sorted, 25.0)
        val q3 = percentile(sorted, 75.0)
        val iqr = q3 - q1
        val lowerFence = q1 - 1.5 * iqr
        val upperFence = q3 + 1.5 * iqr
        val outliers = points.filter { it.y < lowerFence || it.y > upperFence }

        val variance = ys.sumOf { (it - mean).pow(2) } / (n - 1)
        val stdDev = sqrt(variance)
        val stdUncertainty = stdDev / sqrt(n.toDouble())

        val regression = computeOls(points)
        val rmse = if (theoreticalY != null) {
            sqrt(points.sumOf { (it.y - theoreticalY(it.x)).pow(2) } / n)
        } else null

        return Result.success(
            StatsAnalysisResult(
                points = points,
                count = n,
                meanY = mean,
                medianY = median,
                varianceY = variance,
                stdDevY = stdDev,
                stdUncertaintyY = stdUncertainty,
                minY = sorted.first(),
                maxY = sorted.last(),
                q1Y = q1,
                q3Y = q3,
                iqrOutliers = outliers,
                regression = regression,
                rmseVsTheory = rmse
            )
        )
    }

    private fun computeOls(points: List<DataPoint>): LinearRegressionResult? {
        val n = points.size
        if (n < 2) return null
        val meanX = points.sumOf { it.x } / n
        val meanY = points.sumOf { it.y } / n
        val sxx = points.sumOf { (it.x - meanX).pow(2) }
        if (abs(sxx) < 1e-12) return null
        val sxy = points.sumOf { (it.x - meanX) * (it.y - meanY) }
        val syy = points.sumOf { (it.y - meanY).pow(2) }
        val slope = sxy / sxx
        val intercept = meanY - slope * meanX
        val sse = points.sumOf { (it.y - (slope * it.x + intercept)).pow(2) }
        val r2 = if (abs(syy) < 1e-12) 1.0 else (1.0 - sse / syy).coerceIn(0.0, 1.0)
        val sRes = if (n > 2) sqrt(sse / (n - 2)) else 0.0
        val seSlope = if (n > 2) sRes / sqrt(sxx) else 0.0
        val seIntercept = if (n > 2) sRes * sqrt((1.0 / n) + (meanX * meanX) / sxx) else 0.0
        return LinearRegressionResult(slope, intercept, r2, seSlope, seIntercept, sRes)
    }

    fun solveCalibrationX(measuredY: Double, reg: LinearRegressionResult): Result<Double> {
        if (abs(reg.slope) < 1e-12) {
            return Result.failure(IllegalArgumentException("Độ dốc bằng 0 — không thể suy ngược nồng độ."))
        }
        return Result.success((measuredY - reg.intercept) / reg.slope)
    }

    private fun percentile(sorted: List<Double>, p: Double): Double {
        if (sorted.isEmpty()) return 0.0
        if (sorted.size == 1) return sorted[0]
        val rank = (p / 100.0) * (sorted.size - 1)
        val low = rank.toInt()
        val high = minOf(low + 1, sorted.size - 1)
        val frac = rank - low
        return sorted[low] + frac * (sorted[high] - sorted[low])
    }

    fun exportCsv(result: StatsAnalysisResult): String = buildString {
        appendLine("x,y,outlier_iqr")
        val outlierSet = result.iqrOutliers.toSet()
        for (pt in result.points) {
            appendLine("${pt.x},${pt.y},${pt in outlierSet}")
        }
        appendLine()
        appendLine("# Mean(y),${result.meanY}")
        appendLine("# Median(y),${result.medianY}")
        appendLine("# StdDev(y),${result.stdDevY}")
        appendLine("# StdUncertainty(y),${result.stdUncertaintyY}")
        result.regression?.let { r ->
            appendLine("# Regression,y = ${r.slope}*x + ${r.intercept}")
            appendLine("# R^2,${r.rSquared}")
        }
    }
}
