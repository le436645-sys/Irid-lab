package com.example.domain

import java.math.BigInteger

data class BalancedEquationResult(
    val balancedEquation: String,
    val reactants: List<Pair<Int, String>>,
    val products: List<Pair<Int, String>>,
    val atomVerification: Map<String, Pair<Int, Int>>,
    val steps: List<String>
)

private class Frac(num: BigInteger, den: BigInteger = BigInteger.ONE) {
    val n: BigInteger
    val d: BigInteger

    init {
        require(den != BigInteger.ZERO) { "Mẫu số bằng 0" }
        val sign = if (den.signum() < 0) BigInteger.valueOf(-1) else BigInteger.ONE
        val g = num.gcd(den).takeIf { it != BigInteger.ZERO } ?: BigInteger.ONE
        n = num.multiply(sign).divide(g)
        d = den.multiply(sign).divide(g)
    }

    operator fun plus(o: Frac) = Frac(n * o.d + o.n * d, d * o.d)
    operator fun minus(o: Frac) = Frac(n * o.d - o.n * d, d * o.d)
    operator fun times(o: Frac) = Frac(n * o.n, d * o.d)
    operator fun div(o: Frac) = Frac(n * o.d, d * o.n)
    fun isZero() = n == BigInteger.ZERO
    fun negate() = Frac(n.negate(), d)

    companion object {
        val ZERO = Frac(BigInteger.ZERO)
        val ONE = Frac(BigInteger.ONE)
        fun of(v: Int) = Frac(BigInteger.valueOf(v.toLong()))
    }
}

/**
 * Deterministic chemical equation balancer using exact rational Gaussian elimination.
 */
object EquationBalancer {
    fun balance(rawEquation: String): Result<BalancedEquationResult> {
        val normalized = rawEquation
            .replace("→", "->")
            .replace("⟶", "->")
            .replace("=", "->")
            .replace("⇌", "->")
            .trim()
        val sides = normalized.split("->")
        if (sides.size != 2) {
            return Result.failure(
                IllegalArgumentException("Hãy nhập phương trình theo dạng 'A + B -> C + D' (ví dụ: Fe + O2 -> Fe2O3).")
            )
        }
        val leftFormulas = sides[0].split("+").map { stripLeadingCoeff(it.trim()) }.filter { it.isNotEmpty() }
        val rightFormulas = sides[1].split("+").map { stripLeadingCoeff(it.trim()) }.filter { it.isNotEmpty() }
        if (leftFormulas.isEmpty() || rightFormulas.isEmpty()) {
            return Result.failure(IllegalArgumentException("Cả vế chất phản ứng và sản phẩm đều phải có ít nhất 1 chất."))
        }

        val species = leftFormulas + rightFormulas
        val parsedList = mutableListOf<Map<String, Int>>()
        val elements = linkedSetOf<String>()

        for (sp in species) {
            val parsed = FormulaParser.parse(sp).getOrElse {
                return Result.failure(IllegalArgumentException("Lỗi công thức '$sp': ${it.message}"))
            }
            parsedList += parsed.atomCounts
            elements.addAll(parsed.atomCounts.keys)
        }

        val numRows = elements.size
        val numCols = species.size
        val elementList = elements.toList()

        // Build exact rational stoichiometry matrix: reactants positive, products negative
        val matrix = Array(numRows) { r ->
            val el = elementList[r]
            Array(numCols) { c ->
                val cnt = parsedList[c][el] ?: 0
                Frac.of(if (c < leftFormulas.size) cnt else -cnt)
            }
        }

        // Convert to RREF
        var pivotRow = 0
        val pivotCols = mutableListOf<Int>()
        for (col in 0 until numCols) {
            if (pivotRow >= numRows) break
            var found = -1
            for (r in pivotRow until numRows) {
                if (!matrix[r][col].isZero()) {
                    found = r
                    break
                }
            }
            if (found == -1) continue
            val tmp = matrix[pivotRow]
            matrix[pivotRow] = matrix[found]
            matrix[found] = tmp

            val pivotVal = matrix[pivotRow][col]
            for (c in col until numCols) {
                matrix[pivotRow][c] = matrix[pivotRow][c] / pivotVal
            }
            for (r in 0 until numRows) {
                if (r == pivotRow) continue
                val factor = matrix[r][col]
                if (!factor.isZero()) {
                    for (c in col until numCols) {
                        matrix[r][c] = matrix[r][c] - factor * matrix[pivotRow][c]
                    }
                }
            }
            pivotCols += col
            pivotRow++
        }

        val freeCols = (0 until numCols).filter { it !in pivotCols }
        if (freeCols.isEmpty()) {
            return Result.failure(IllegalArgumentException("Không tìm được nghiệm cân bằng hợp lệ cho phương trình này."))
        }

        // Set free variable(s) to 1 (works cleanly for standard single-degree-of-freedom reactions)
        val solution = Array(numCols) { Frac.ZERO }
        for (fc in freeCols) solution[fc] = Frac.ONE
        for (i in pivotCols.indices.reversed()) {
            val pc = pivotCols[i]
            var sum = Frac.ZERO
            for (c in pc + 1 until numCols) {
                if (!matrix[i][c].isZero()) {
                    sum = sum + matrix[i][c] * solution[c]
                }
            }
            solution[pc] = sum.negate()
        }

        // Multiply by LCM of denominators
        var lcm = BigInteger.ONE
        for (f in solution) {
            val g = lcm.gcd(f.d)
            lcm = lcm.divide(g).multiply(f.d)
        }
        var intCoeffs = solution.map { it.n.multiply(lcm.divide(it.d)) }

        if (intCoeffs.all { it <= BigInteger.ZERO }) {
            intCoeffs = intCoeffs.map { it.negate() }
        }
        if (intCoeffs.any { it <= BigInteger.ZERO }) {
            return Result.failure(IllegalArgumentException("Phương trình có hệ số bằng 0 hoặc âm — kiểm tra lại công thức chất tham gia/sản phẩm."))
        }

        // Divide by GCD of all coefficients
        var overallGcd = intCoeffs.first().abs()
        for (v in intCoeffs) overallGcd = overallGcd.gcd(v.abs())
        val finalCoeffs = intCoeffs.map { it.divide(overallGcd).toInt() }

        val reactants = leftFormulas.mapIndexed { idx, f -> finalCoeffs[idx] to f }
        val products = rightFormulas.mapIndexed { idx, f -> finalCoeffs[leftFormulas.size + idx] to f }

        // Atom verification check
        val verification = linkedMapOf<String, Pair<Int, Int>>()
        for (el in elementList) {
            val lhs = reactants.sumOf { (c, f) -> c * (FormulaParser.parse(f).getOrThrow().atomCounts[el] ?: 0) }
            val rhs = products.sumOf { (c, f) -> c * (FormulaParser.parse(f).getOrThrow().atomCounts[el] ?: 0) }
            if (lhs != rhs) {
                return Result.failure(IllegalArgumentException("Kiểm chứng bảo toàn nguyên tố thất bại tại '$el' ($lhs ≠ $rhs)."))
            }
            verification[el] = lhs to rhs
        }

        fun formatSide(list: List<Pair<Int, String>>) =
            list.joinToString(" + ") { (c, f) -> if (c == 1) f else "$c$f" }

        val steps = listOf(
            "1. Lập ma trận bảo toàn cho ${elementList.size} nguyên tố: ${elementList.joinToString(", ")}.",
            "2. Giải hệ phương trình tuyến tính thuần nhất bằng khử Gauss-Jordan trên phân số chính xác.",
            "3. Quy đồng mẫu số bằng BCNN ($lcm) và tối giản hệ số nguyên dương nhỏ nhất.",
            "4. Kiểm chứng: " + verification.entries.joinToString("; ") { "${it.key}: ${it.value.first}=${it.value.second}" }
        )

        return Result.success(
            BalancedEquationResult(
                balancedEquation = "${formatSide(reactants)} → ${formatSide(products)}",
                reactants = reactants,
                products = products,
                atomVerification = verification,
                steps = steps
            )
        )
    }

    private fun stripLeadingCoeff(token: String): String {
        var i = 0
        while (i < token.length && token[i].isDigit()) i++
        return token.substring(i).trim()
    }
}
