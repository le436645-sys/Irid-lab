package com.example.domain

import kotlin.math.abs

enum class SpectrumKind(val labelVi: String, val labelEn: String, val xUnit: String, val invertXDefault: Boolean) {
    FTIR("FTIR / IR", "FTIR / IR", "cm⁻¹", true),
    UV_VIS("UV-Vis", "UV-Vis", "nm", false),
    NMR_1H("¹H NMR", "¹H NMR", "ppm", true),
    NMR_13C("¹³C NMR", "¹³C NMR", "ppm", true),
    MS("Khối phổ (MS)", "Mass Spec (MS)", "m/z", false)
}

data class SpectrumPoint(val x: Double, val y: Double)

data class DetectedPeak(
    val x: Double,
    val y: Double,
    val suggestedAssignment: String,
    val confidenceNote: String
)

data class SpectrumAnalysisResult(
    val kind: SpectrumKind,
    val points: List<SpectrumPoint>,
    val baselineCorrected: Boolean,
    val peaks: List<DetectedPeak>,
    val disclaimer: String
)

object SpectraAnalyzer {
    /**
     * Parses CSV or TXT XY spectral data (comma, semicolon, or whitespace separated).
     * Never invents missing points.
     */
    fun parseXY(rawText: String): Result<List<SpectrumPoint>> {
        val points = mutableListOf<SpectrumPoint>()
        for (line in rawText.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val parts = trimmed.split(Regex("[,;\\s\\t]+")).filter { it.isNotEmpty() }
            if (parts.size < 2) continue
            val x = parts[0].toDoubleOrNull()
            val y = parts[1].toDoubleOrNull()
            if (x != null && y != null && x.isFinite() && y.isFinite()) {
                points += SpectrumPoint(x, y)
            }
        }
        if (points.size < 3) {
            return Result.failure(
                IllegalArgumentException("Cần ít nhất 3 cặp dữ liệu số (x, y) hợp lệ từ tệp CSV/TXT.")
            )
        }
        return Result.success(points.sortedBy { it.x })
    }

    fun correctLinearBaseline(points: List<SpectrumPoint>): List<SpectrumPoint> {
        if (points.size < 2) return points
        val first = points.first()
        val last = points.last()
        val dx = last.x - first.x
        if (abs(dx) < 1e-12) return points
        val slope = (last.y - first.y) / dx
        return points.map { p ->
            val base = first.y + slope * (p.x - first.x)
            SpectrumPoint(p.x, p.y - base)
        }
    }

    fun analyze(
        rawPoints: List<SpectrumPoint>,
        kind: SpectrumKind,
        applyBaseline: Boolean,
        minProminenceRatio: Double
    ): SpectrumAnalysisResult {
        val pts = if (applyBaseline) correctLinearBaseline(rawPoints) else rawPoints
        val minY = pts.minOf { it.y }
        val maxY = pts.maxOf { it.y }
        val range = (maxY - minY).takeIf { it > 1e-12 } ?: 1.0
        val threshold = minProminenceRatio.coerceIn(0.03, 0.8) * range

        val peaks = mutableListOf<DetectedPeak>()
        for (i in 1 until pts.size - 1) {
            val prev = pts[i - 1].y
            val curr = pts[i].y
            val next = pts[i + 1].y
            val isMax = curr >= prev && curr >= next && (curr > prev || curr > next)
            val prominence = curr - minOf(prev, next)
            val heightFromFloor = curr - minY
            if (isMax && heightFromFloor >= threshold && prominence >= threshold * 0.15) {
                val (assign, note) = matchReferenceRegion(kind, pts[i].x)
                peaks += DetectedPeak(pts[i].x, pts[i].y, assign, note)
            }
        }
        val topPeaks = peaks.sortedByDescending { it.y }.take(15).sortedBy { it.x }

        return SpectrumAnalysisResult(
            kind = kind,
            points = pts,
            baselineCorrected = applyBaseline,
            peaks = topPeaks,
            disclaimer = "Phát hiện đỉnh tự động từ dữ liệu đầu vào. KHÔNG xác định danh tính toàn bộ hợp chất chỉ dựa vào một đỉnh; cần đối chiếu phổ chuẩn và đánh giá độ không chắc chắn."
        )
    }

    private fun matchReferenceRegion(kind: SpectrumKind, x: Double): Pair<String, String> = when (kind) {
        SpectrumKind.FTIR -> when {
            x in 3200.0..3600.0 -> "O–H / N–H giãn" to "Vùng tham khảo IR (dải rộng thường gặp ở alcohol, phenol, axit hoặc amin)"
            x in 2850.0..3050.0 -> "C–H giãn (sp³ / sp²)" to "Vùng liên kết C–H no/không no"
            x in 2100.0..2260.0 -> "C≡C / C≡N giãn" to "Vùng liên kết ba tham khảo"
            x in 1650.0..1760.0 -> "C=O giãn (cacbonyl)" to "Có thể là este, xeton, anđehit, axit hoặc amit"
            x in 1580.0..1650.0 -> "C=C giãn" to "Anken hoặc vòng thơm"
            x in 1000.0..1300.0 -> "C–O giãn" to "Alcohol, ete, este hoặc axit cacboxylic"
            else -> "Vùng vân tay / ngoài dải nhanh" to "Cần đối chiếu thư viện phổ chuẩn"
        }
        SpectrumKind.UV_VIS -> when {
            x in 200.0..280.0 -> "π → π* / vòng thơm" to "Hấp thụ điển hình của liên hợp ngắn / nhân thơm"
            x in 280.0..400.0 -> "n → π* / liên hợp" to "Nhóm cacbonyl hoặc hệ π liên hợp"
            x > 400.0 -> "Vùng khả kiến (màu)" to "Hệ liên hợp dài hoặc phức chất kim loại chuyển tiếp"
            else -> "Vùng cực tím xa" to "Cần hiệu chỉnh dung môi"
        }
        SpectrumKind.NMR_1H -> when {
            x in 0.5..2.0 -> "–CH₃ / –CH₂– (no)" to "Độ dịch chuyển thấp"
            x in 2.0..3.2 -> "α với C=O / vòng thơm / N" to "Cần xem độ bội đỉnh (splitting)"
            x in 3.2..4.8 -> "Cạnh O / Halogen" to "Alcohol, ete hoặc este"
            x in 6.5..8.5 -> "Proton vòng thơm (Ar–H)" to "Kiểm tra đối xứng ortho/meta/para"
            x in 9.0..10.5 -> "Anđehit (–CHO)" to "Xác nhận kèm tín hiệu IR/¹³C"
            x in 10.5..13.0 -> "Axit cacboxylic (–COOH)" to "Thường là singlet rộng"
            else -> "Vùng khác" to "Cần xem tích phân & độ tách"
        }
        SpectrumKind.NMR_13C -> when {
            x in 10.0..50.0 -> "C aliphatic (sp³)" to "Ankan/alkyl"
            x in 50.0..90.0 -> "C–O / C–N (sp³)" to "Cạnh dị nguyên tử"
            x in 110.0..160.0 -> "C thơm / anken (sp²)" to "Vùng vòng thơm & nối đôi"
            x in 160.0..220.0 -> "C=O (cacbonyl)" to "Este/amit (~160-180), xeton/anđehit (~190-220)"
            else -> "Vùng khác" to "Kiểm tra chuẩn nội TMS"
        }
        SpectrumKind.MS -> "Peak ion m/z = %.1f".format(x) to "Kiểm tra ion phân tử [M]⁺ và quy luật phân mảnh"
    }
}
