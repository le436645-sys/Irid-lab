package com.example.domain

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow

enum class TitrationSystem(val labelVi: String, val labelEn: String) {
    STRONG_ACID_STRONG_BASE("Acid mạnh + Bazơ mạnh (vd: HCl / NaOH)", "Strong Acid + Strong Base"),
    WEAK_ACID_STRONG_BASE("Acid yếu + Bazơ mạnh (vd: CH₃COOH / NaOH)", "Weak Acid + Strong Base"),
    WEAK_BASE_STRONG_ACID("Bazơ yếu + Acid mạnh (vd: NH₃ / HCl)", "Weak Base + Strong Acid")
}

enum class IndicatorType(val labelVi: String, val rangeText: String) {
    PHENOLPHTHALEIN("Phenolphthalein", "8.2 – 10.0 (Không màu → Hồng)"),
    METHYL_ORANGE("Methyl da cam", "3.1 – 4.4 (Đỏ → Vàng)"),
    BROMOTHYMOL_BLUE("Bromothymol xanh", "6.0 – 7.6 (Vàng → Xanh lam)")
}

data class TitrationPoint(val volumeMl: Double, val pH: Double)

data class TitrationCurveResult(
    val points: List<TitrationPoint>,
    val equivalenceVolumeMl: Double,
    val equivalencePh: Double,
    val halfEquivalencePh: Double?,
    val assumptions: String
)

/**
 * Deterministic acid-base titration solver via exact charge-balance bisection at 25°C.
 */
object TitrationSimulator {
    private const val KW = 1.0e-14

    fun computePhAtVolume(
        system: TitrationSystem,
        analyteConcM: Double,
        analyteVolMl: Double,
        titrantConcM: Double,
        addedVolMl: Double,
        pKaOrPKb: Double
    ): Double {
        val ca = analyteConcM
        val va = analyteVolMl
        val cb = titrantConcM
        val vb = addedVolMl.coerceAtLeast(0.0)
        val vt = (va + vb).coerceAtLeast(1e-9)

        val fAnalyte = (ca * va) / vt
        val fTitrant = (cb * vb) / vt

        return when (system) {
            TitrationSystem.STRONG_ACID_STRONG_BASE -> {
                // Charge balance: [H+] - [OH-] = fAnalyte - fTitrant
                val diff = fAnalyte - fTitrant
                val h = (diff + kotlin.math.sqrt(diff * diff + 4.0 * KW)) / 2.0
                (-log10(h.coerceIn(1e-14, 10.0))).coerceIn(0.0, 14.0)
            }
            TitrationSystem.WEAK_ACID_STRONG_BASE -> {
                val ka = 10.0.pow(-pKaOrPKb)
                // Charge balance: [H+] + fTitrant - [OH-] - fAnalyte * (Ka / ([H+] + Ka)) = 0
                solveMonotonicPh { pH ->
                    val h = 10.0.pow(-pH)
                    val oh = KW / h
                    val alphaA = ka / (h + ka)
                    h + fTitrant - oh - fAnalyte * alphaA
                }
            }
            TitrationSystem.WEAK_BASE_STRONG_ACID -> {
                val kb = 10.0.pow(-pKaOrPKb)
                // Charge balance: [H+] + fAnalyte * (Kb / ([OH-] + Kb)) - [OH-] - fTitrant = 0
                solveMonotonicPh { pH ->
                    val h = 10.0.pow(-pH)
                    val oh = KW / h
                    val alphaBh = kb / (oh + kb)
                    h + fAnalyte * alphaBh - oh - fTitrant
                }
            }
        }
    }

    private fun solveMonotonicPh(chargeResidual: (Double) -> Double): Double {
        var lo = 0.0
        var hi = 14.0
        // At pH=0 residual is positive (excess H+), at pH=14 negative (excess OH-)
        repeat(60) {
            val mid = (lo + hi) * 0.5
            val res = chargeResidual(mid)
            if (res > 0.0) lo = mid else hi = mid
            if (abs(hi - lo) < 1e-6) return@repeat
        }
        return ((lo + hi) * 0.5).coerceIn(0.0, 14.0)
    }

    fun simulateCurve(
        system: TitrationSystem,
        analyteConcM: Double,
        analyteVolMl: Double,
        titrantConcM: Double,
        pKaOrPKb: Double,
        maxVolMl: Double? = null
    ): TitrationCurveResult {
        val veq = (analyteConcM * analyteVolMl) / titrantConcM.coerceAtLeast(1e-6)
        val endVol = maxVolMl ?: (veq * 2.0).coerceAtLeast(5.0)
        val steps = 100
        val pts = (0..steps).map { i ->
            val v = endVol * i / steps
            val ph = computePhAtVolume(system, analyteConcM, analyteVolMl, titrantConcM, v, pKaOrPKb)
            TitrationPoint(v, ph)
        }
        val phEq = computePhAtVolume(system, analyteConcM, analyteVolMl, titrantConcM, veq, pKaOrPKb)
        val halfEq = if (system != TitrationSystem.STRONG_ACID_STRONG_BASE) {
            computePhAtVolume(system, analyteConcM, analyteVolMl, titrantConcM, veq / 2.0, pKaOrPKb)
        } else null

        return TitrationCurveResult(
            points = pts,
            equivalenceVolumeMl = veq,
            equivalencePh = phEq,
            halfEquivalencePh = halfEq,
            assumptions = "MÔ PHỎNG LÝ THUYẾT: Dung dịch nước lý tưởng ở 25°C (Kw = 10⁻¹⁴), bỏ qua lực ion & hệ số hoạt độ. Không thay thế phép đo thực nghiệm."
        )
    }

    fun indicatorColorHex(indicator: IndicatorType, pH: Double): Long = when (indicator) {
        IndicatorType.PHENOLPHTHALEIN -> when {
            pH < 8.2 -> 0x40CBE5F8 // nearly colorless
            pH < 9.2 -> 0xAAF9A8D4 // pale pink
            else -> 0xFFEC4899 // magenta pink
        }
        IndicatorType.METHYL_ORANGE -> when {
            pH < 3.1 -> 0xFFEF4444 // red
            pH < 4.4 -> 0xFFF59E0B // orange
            else -> 0xFFFDE047 // yellow
        }
        IndicatorType.BROMOTHYMOL_BLUE -> when {
            pH < 6.0 -> 0xFFFACC15 // yellow
            pH < 7.6 -> 0xFF34D399 // green transition
            else -> 0xFF2563EB // blue
        }
    }
}
