package com.example.domain

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

data class CalculationOutput(
    val title: String,
    val primaryResult: String,
    val formulaUsed: String,
    val assumptions: String,
    val steps: List<String>
)

object ReactionCalculators {
    private const val R_GAS_KJ = 0.008314462618 // kJ/(mol·K)

    fun calculateStoichiometry(
        massA: Double,
        molarMassA: Double,
        coeffA: Double,
        massB: Double,
        molarMassB: Double,
        coeffB: Double,
        coeffProduct: Double,
        molarMassProduct: Double,
        actualYieldMass: Double?
    ): Result<CalculationOutput> {
        if (molarMassA <= 0 || molarMassB <= 0 || coeffA <= 0 || coeffB <= 0 || coeffProduct <= 0 || molarMassProduct <= 0) {
            return Result.failure(IllegalArgumentException("Khối lượng mol và hệ số phản ứng phải > 0."))
        }
        if (massA < 0 || massB < 0) {
            return Result.failure(IllegalArgumentException("Khối lượng chất phải ≥ 0."))
        }
        val nA = massA / molarMassA
        val nB = massB / molarMassB
        val ratioA = nA / coeffA
        val ratioB = nB / coeffB
        val limiting = if (ratioA <= ratioB) "A" else "B"
        val limitRatio = minOf(ratioA, ratioB)
        val nProdTheo = limitRatio * coeffProduct
        val mProdTheo = nProdTheo * molarMassProduct
        val yieldPct = if (actualYieldMass != null && actualYieldMass >= 0 && mProdTheo > 0) {
            (actualYieldMass / mProdTheo) * 100.0
        } else null

        val steps = mutableListOf(
            "n(A) = %.4f / %.3f = %.5f mol  |  n(A)/ν(A) = %.5f".format(massA, molarMassA, nA, ratioA),
            "n(B) = %.4f / %.3f = %.5f mol  |  n(B)/ν(B) = %.5f".format(massB, molarMassB, nB, ratioB),
            "Chất giới hạn (Limiting reagent): chất $limiting (tỷ số nhỏ nhất = %.5f)".format(limitRatio),
            "n(sản phẩm lý thuyết) = %.5f × %.2f = %.5f mol".format(limitRatio, coeffProduct, nProdTheo),
            "m(lý thuyết) = %.5f × %.3f = %.4f g".format(nProdTheo, molarMassProduct, mProdTheo)
        )
        if (yieldPct != null) {
            steps += "Hiệu suất = (%.4f / %.4f) × 100%% = %.2f%%".format(actualYieldMass, mProdTheo, yieldPct)
        }
        val primary = buildString {
            append("Chất giới hạn: $limiting • m(LT) = %.4f g".format(mProdTheo))
            if (yieldPct != null) append(" • H = %.2f%%".format(yieldPct))
        }
        return Result.success(
            CalculationOutput(
                title = "Stoichiometry & Chất giới hạn",
                primaryResult = primary,
                formulaUsed = "n = m/M ; ξ_max = min(n_A/ν_A, n_B/ν_B) ; m_LT = ξ_max·ν_P·M_P ; H = (m_TT/m_LT)·100%",
                assumptions = "Phản ứng hoàn toàn theo tỷ lượng, bỏ qua phản ứng phụ và thất thoát cơ học.",
                steps = steps
            )
        )
    }

    fun calculateAcidBasePh(
        concM: Double,
        isAcid: Boolean,
        isStrong: Boolean,
        pKaOrPKb: Double?
    ): Result<CalculationOutput> {
        if (concM <= 0.0 || concM > 50.0) {
            return Result.failure(IllegalArgumentException("Nồng độ C phải trong khoảng (0, 50] M."))
        }
        val kw = 1e-14
        val (pH, formula, steps) = if (isStrong) {
            // Exact charge balance for strong monoprotic acid/base including water autoionization
            val h = if (isAcid) {
                (concM + sqrt(concM * concM + 4.0 * kw)) / 2.0
            } else {
                val oh = (concM + sqrt(concM * concM + 4.0 * kw)) / 2.0
                kw / oh
            }
            val ph = -log10(h)
            Triple(
                ph,
                if (isAcid) "[H⁺] = (C + √(C² + 4Kw)) / 2 ; pH = -log₁₀[H⁺]" else "[OH⁻] = (C + √(C² + 4Kw)) / 2 ; pH = 14 + log₁₀[OH⁻]",
                listOf(
                    "C = %.5f M, Kw = 1.0×10⁻¹⁴ (25°C)".format(concM),
                    if (isAcid) "[H⁺] = %.4e mol/L".format(h) else "[OH⁻] = %.4e mol/L".format(kw / h),
                    "pH = %.3f | pOH = %.3f".format(ph, 14.0 - ph)
                )
            )
        } else {
            val pk = pKaOrPKb ?: return Result.failure(IllegalArgumentException("Vui lòng nhập pKa hoặc pKb cho chất điện ly yếu."))
            val k = 10.0.pow(-pk)
            // Exact quadratic: x^2 + K*x - K*C = 0
            val x = (-k + sqrt(k * k + 4.0 * k * concM)) / 2.0
            val ph = if (isAcid) -log10(max(x, 1e-14)) else 14.0 + log10(max(x, 1e-14))
            Triple(
                ph,
                "x² + K·x - K·C = 0 ⇒ x = (-K + √(K² + 4KC)) / 2",
                listOf(
                    "K = 10^(-%.2f) = %.4e".format(pk, k),
                    "Giải phương trình bậc 2 chính xác (không xấp xỉ bỏ x): x = %.4e M".format(x),
                    "Độ điện ly α = %.2f%%".format((x / concM) * 100.0),
                    "pH = %.3f | pOH = %.3f".format(ph, 14.0 - ph)
                )
            )
        }
        return Result.success(
            CalculationOutput(
                title = if (isAcid) "pH dung dịch Acid" else "pH dung dịch Bazơ",
                primaryResult = "pH = %.3f (pOH = %.3f)".format(pH, 14.0 - pH),
                formulaUsed = formula,
                assumptions = "Dung dịch nước loãng lý tưởng ở 25°C (Kw = 10⁻¹⁴), hệ số hoạt độ γ ≈ 1, đơn nấc.",
                steps = steps
            )
        )
    }

    fun calculateBufferPh(
        pKa: Double,
        acidConcM: Double,
        conjBaseConcM: Double
    ): Result<CalculationOutput> {
        if (acidConcM <= 0 || conjBaseConcM <= 0) {
            return Result.failure(IllegalArgumentException("Nồng độ acid [HA] và bazơ liên hợp [A⁻] phải > 0."))
        }
        val ratio = conjBaseConcM / acidConcM
        val pH = pKa + log10(ratio)
        val inBufferZone = abs(pH - pKa) <= 1.0
        return Result.success(
            CalculationOutput(
                title = "Hệ đệm Henderson–Hasselbalch",
                primaryResult = "pH = %.3f (%s)".format(pH, if (inBufferZone) "Trong vùng đệm tốt" else "Ngoài vùng đệm tối ưu pKa±1"),
                formulaUsed = "pH = pKa + log₁₀([A⁻] / [HA])",
                assumptions = "Giả định cân bằng không làm thay đổi đáng kể [HA] và [A⁻] ban đầu (25°C, γ ≈ 1).",
                steps = listOf(
                    "Tỷ lệ [A⁻]/[HA] = %.4f / %.4f = %.4f".format(conjBaseConcM, acidConcM, ratio),
                    "log₁₀([A⁻]/[HA]) = %.4f".format(log10(ratio)),
                    "pH = %.2f + (%.4f) = %.3f".format(pKa, log10(ratio), pH)
                )
            )
        )
    }

    fun calculateGibbsThermo(
        deltaHKj: Double,
        deltaSJk: Double,
        tempKelvin: Double
    ): Result<CalculationOutput> {
        if (tempKelvin <= 0.0) {
            return Result.failure(IllegalArgumentException("Nhiệt độ tuyệt đối T phải > 0 K."))
        }
        val tDeltaSKj = tempKelvin * (deltaSJk / 1000.0)
        val deltaGKj = deltaHKj - tDeltaSKj
        val status = when {
            deltaGKj < -1.0 -> "Tự diễn biến (thuận lợi nhiệt động)"
            deltaGKj > 1.0 -> "Không tự diễn biến theo chiều thuận"
            else -> "Gần trạng thái cân bằng (ΔG ≈ 0)"
        }
        val lnK = -deltaGKj / (R_GAS_KJ * tempKelvin)
        val kStr = when {
            lnK > 230.0 -> "> 10¹⁰⁰"
            lnK < -230.0 -> "< 10⁻¹⁰⁰"
            else -> "%.3e".format(exp(lnK))
        }
        return Result.success(
            CalculationOutput(
                title = "Nhiệt động học Gibbs",
                primaryResult = "ΔG = %.3f kJ/mol • $status".format(deltaGKj),
                formulaUsed = "ΔG = ΔH - T·ΔS ; K = exp(-ΔG / (R·T))",
                assumptions = "Dùng ΔH° và ΔS° do người dùng cung cấp; giả định ít phụ thuộc nhiệt độ.",
                steps = listOf(
                    "Đổi đơn vị: ΔS = %.3f J/(mol·K) = %.5f kJ/(mol·K)".format(deltaSJk, deltaSJk / 1000.0),
                    "T·ΔS = %.2f × %.5f = %.3f kJ/mol".format(tempKelvin, deltaSJk / 1000.0, tDeltaSKj),
                    "ΔG = %.3f - (%.3f) = %.3f kJ/mol".format(deltaHKj, tDeltaSKj, deltaGKj),
                    "Hằng số cân bằng ước tính: K ≈ $kStr"
                )
            )
        )
    }

    fun calculateConcentration(
        moles: Double,
        volumeLiters: Double
    ): Result<CalculationOutput> {
        if (moles < 0 || volumeLiters <= 0) {
            return Result.failure(IllegalArgumentException("Số mol ≥ 0 và thể tích V > 0 L."))
        }
        val cm = moles / volumeLiters
        return Result.success(
            CalculationOutput(
                title = "Nồng độ mol (Molarity)",
                primaryResult = "C_M = %.5f mol/L (M)".format(cm),
                formulaUsed = "C_M = n / V",
                assumptions = "Thể tích dung dịch cuối sau pha loãng/hòa tan ở nhiệt độ chuẩn.",
                steps = listOf("C_M = %.5f mol / %.5f L = %.5f mol/L".format(moles, volumeLiters, cm))
            )
        )
    }
}
