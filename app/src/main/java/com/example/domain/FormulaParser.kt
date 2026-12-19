package com.example.domain

import kotlin.math.roundToInt

/**
 * Standard IUPAC atomic weights (g/mol) for deterministic molecular weight calculations.
 */
object PeriodicTable {
    val atomicWeights: Map<String, Double> = mapOf(
        "H" to 1.008, "He" to 4.0026, "Li" to 6.94, "Be" to 9.0122,
        "B" to 10.81, "C" to 12.011, "N" to 14.007, "O" to 15.999,
        "F" to 18.998, "Ne" to 20.180, "Na" to 22.990, "Mg" to 24.305,
        "Al" to 26.982, "Si" to 28.085, "P" to 30.974, "S" to 32.06,
        "Cl" to 35.45, "Ar" to 39.948, "K" to 39.098, "Ca" to 40.078,
        "Sc" to 44.956, "Ti" to 47.867, "V" to 50.942, "Cr" to 51.996,
        "Mn" to 54.938, "Fe" to 55.845, "Co" to 58.933, "Ni" to 58.693,
        "Cu" to 63.546, "Zn" to 65.38, "Ga" to 69.723, "Ge" to 72.630,
        "As" to 74.922, "Se" to 78.971, "Br" to 79.904, "Kr" to 83.798,
        "Rb" to 85.468, "Sr" to 87.62, "Y" to 88.906, "Zr" to 91.224,
        "Nb" to 92.906, "Mo" to 95.95, "Ag" to 107.868, "Cd" to 112.414,
        "In" to 114.818, "Sn" to 118.710, "Sb" to 121.760, "Te" to 127.60,
        "I" to 126.904, "Xe" to 131.293, "Cs" to 132.905, "Ba" to 137.327,
        "La" to 138.905, "Ce" to 140.116, "W" to 183.84, "Pt" to 195.084,
        "Au" to 196.967, "Hg" to 200.592, "Pb" to 207.2, "Bi" to 208.980,
        "U" to 238.029
    )
}

data class ElementComposition(
    val symbol: String,
    val count: Int,
    val atomicWeight: Double,
    val massContribution: Double,
    val massPercent: Double
)

data class FormulaAnalysis(
    val formula: String,
    val atomCounts: Map<String, Int>,
    val totalAtoms: Int,
    val molecularWeight: Double,
    val compositions: List<ElementComposition>,
    val formulaUsed: String = "M = Σ (n_i × A_i)"
)

data class FunctionalGroupMatch(
    val groupNameVi: String,
    val groupNameEn: String,
    val patternHint: String,
    val note: String
)

object FormulaParser {
    fun parse(rawFormula: String): Result<FormulaAnalysis> {
        val cleaned = rawFormula.trim().replace(" ", "")
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Công thức hóa học đang trống."))
        }
        return try {
            val totalCounts = linkedMapOf<String, Int>()
            // Support hydrates separated by '·' or '.' (e.g., CuSO4·5H2O)
            val segments = cleaned.split('·', '.')
            for (seg in segments) {
                if (seg.isEmpty()) continue
                var idx = 0
                var mult = 0
                while (idx < seg.length && seg[idx].isDigit()) {
                    mult = mult * 10 + (seg[idx] - '0')
                    idx++
                }
                val factor = if (mult == 0) 1 else mult
                val body = seg.substring(idx)
                val segCounts = parseSegment(body)
                for ((el, cnt) in segCounts) {
                    totalCounts[el] = (totalCounts[el] ?: 0) + cnt * factor
                }
            }
            if (totalCounts.isEmpty()) {
                return Result.failure(IllegalArgumentException("Không nhận diện được nguyên tố trong '$rawFormula'."))
            }
            var mw = 0.0
            for ((el, cnt) in totalCounts) {
                val aw = PeriodicTable.atomicWeights[el]
                    ?: return Result.failure(IllegalArgumentException("Chưa hỗ trợ hoặc sai ký hiệu nguyên tố: '$el'."))
                mw += aw * cnt
            }
            val compositions = totalCounts.entries.map { (el, cnt) ->
                val aw = PeriodicTable.atomicWeights.getValue(el)
                val mass = aw * cnt
                ElementComposition(
                    symbol = el,
                    count = cnt,
                    atomicWeight = aw,
                    massContribution = mass,
                    massPercent = if (mw > 0.0) (mass / mw) * 100.0 else 0.0
                )
            }
            Result.success(
                FormulaAnalysis(
                    formula = cleaned,
                    atomCounts = totalCounts,
                    totalAtoms = totalCounts.values.sum(),
                    molecularWeight = (mw * 1000.0).roundToInt() / 1000.0,
                    compositions = compositions
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseSegment(s: String): Map<String, Int> {
        val stack = ArrayDeque<MutableMap<String, Int>>()
        stack.addLast(linkedMapOf())
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            when {
                ch == '(' || ch == '[' -> {
                    stack.addLast(linkedMapOf())
                    i++
                }
                ch == ')' || ch == ']' -> {
                    if (stack.size < 2) throw IllegalArgumentException("Dấu ngoặc không khớp trong '$s'.")
                    val group = stack.removeLast()
                    i++
                    val (mult, nextI) = readNumber(s, i)
                    i = nextI
                    val top = stack.last()
                    for ((el, cnt) in group) {
                        top[el] = (top[el] ?: 0) + cnt * mult
                    }
                }
                ch.isUpperCase() -> {
                    val start = i
                    i++
                    while (i < s.length && s[i].isLowerCase()) i++
                    val symbol = s.substring(start, i)
                    val (count, nextI) = readNumber(s, i)
                    i = nextI
                    val top = stack.last()
                    top[symbol] = (top[symbol] ?: 0) + count
                }
                ch == '+' || ch == '-' || ch == '^' -> {
                    // Stop reading ionic charge suffix if encountered at end
                    while (i < s.length && (s[i] == '+' || s[i] == '-' || s[i] == '^' || s[i].isDigit())) i++
                }
                else -> throw IllegalArgumentException("Ký tự không hợp lệ '$ch' trong công thức '$s'.")
            }
        }
        if (stack.size != 1) throw IllegalArgumentException("Thiếu dấu đóng ngoặc trong '$s'.")
        return stack.removeLast()
    }

    private fun readNumber(s: String, start: Int): Pair<Int, Int> {
        var i = start
        var num = 0
        while (i < s.length && s[i].isDigit()) {
            num = num * 10 + (s[i] - '0')
            i++
        }
        return (if (num == 0) 1 else num) to i
    }

    /**
     * Heuristic basic functional group detection on SMILES string.
     * Transparently labeled as pattern-based (NOT full RDKit perception).
     */
    fun detectBasicSmilesGroups(smiles: String): List<FunctionalGroupMatch> {
        val s = smiles.trim()
        if (s.isEmpty()) return emptyList()
        val found = mutableListOf<FunctionalGroupMatch>()
        if (s.contains("C(=O)O") && !s.contains("C(=O)OC") || s.contains("OC=O") && s.endsWith("O")) {
            found += FunctionalGroupMatch("Axit cacboxylic", "Carboxylic acid", "C(=O)O / -COOH", "Khớp mẫu chuỗi SMILES cơ bản (cần RDKit xác nhận liên kết đầy đủ).")
        }
        if (s.contains("C(=O)OC") || s.contains("COC(=O)")) {
            found += FunctionalGroupMatch("Este", "Ester", "C(=O)OC", "Khớp mẫu chuỗi SMILES cơ bản.")
        }
        if (s.contains("C(=O)N") || s.contains("NC(=O)")) {
            found += FunctionalGroupMatch("Amit", "Amide", "C(=O)N", "Khớp mẫu chuỗi SMILES cơ bản.")
        }
        if (s.contains("C=O") && found.none { it.patternHint.contains("C(=O)") }) {
            found += FunctionalGroupMatch("Cacbonyl (Anđehit / Xeton)", "Carbonyl (Aldehyde/Ketone)", "C=O", "Khớp liên kết đôi C=O trong SMILES.")
        }
        if (s.contains("O") && (s.contains("CO") || s.endsWith("O")) && !s.contains("=O")) {
            found += FunctionalGroupMatch("Hiđroxyl / Ete", "Hydroxyl / Ether", "-OH / -O-", "Cần phân tích cấu trúc 2D/3D để phân biệt chính xác alcohol/phenol/ete.")
        }
        if (s.contains("c1ccccc1") || s.contains("c1ccc")) {
            found += FunctionalGroupMatch("Vòng thơm (Aromatic)", "Aromatic ring", "c1ccc...", "Ký tự chữ thường 'c' biểu thị cacbon thơm trong SMILES.")
        }
        if (s.contains("C#N") || s.contains("N#C")) {
            found += FunctionalGroupMatch("Nitrile", "Nitrile", "C#N", "Liên kết ba C≡N.")
        }
        if (s.contains("[N+](=O)[O-]") || s.contains("N(=O)=O")) {
            found += FunctionalGroupMatch("Nitro", "Nitro", "-NO₂", "Nhóm nitro nhận diện trực tiếp từ SMILES.")
        }
        if (s.contains("N") && !s.contains("N#") && !s.contains("N(") && !s.contains("C(=O)N")) {
            found += FunctionalGroupMatch("Amin / Chứa Nitơ", "Amine / N-containing", "N", "Có nguyên tử nitơ; cần RDKit xác định bậc amin/vòng dị tố.")
        }
        if (Regex("F|Cl|Br|I").containsMatchIn(s)) {
            found += FunctionalGroupMatch("Halogenua hữu cơ", "Organohalide", "F / Cl / Br / I", "Có mặt nguyên tử halogen.")
        }
        if (s.contains("S(=O)(=O)")) {
            found += FunctionalGroupMatch("Sulfonyl / Sulfonat", "Sulfonyl / Sulfonate", "S(=O)(=O)", "Nhóm SO₂ đặc trưng.")
        }
        return found
    }
}
