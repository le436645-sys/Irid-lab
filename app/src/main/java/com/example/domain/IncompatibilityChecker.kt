package com.example.domain

import com.example.data.ChemicalItem

enum class IncompatGroup(val labelVi: String, val labelEn: String) {
    NEUTRAL("Trung tính / Ít nguy hại", "Neutral / Low Hazard"),
    STRONG_ACID("Acid mạnh", "Strong Acid"),
    STRONG_BASE("Bazơ mạnh", "Strong Base"),
    OXIDIZER("Chất oxi hóa", "Oxidizer"),
    FLAMMABLE_ORGANIC("Dung môi dễ cháy / Hữu cơ", "Flammable / Organic"),
    REDUCING("Chất khử mạnh", "Reducing Agent"),
    CYANIDE_SULFIDE("Xianua / Sulfua", "Cyanide / Sulfide"),
    WATER_REACTIVE("Phản ứng mạnh với nước", "Water Reactive")
}

data class IncompatibilityWarning(
    val chemicalA: String,
    val chemicalB: String,
    val reasonVi: String,
    val reasonEn: String
)

/**
 * Deterministic read-only warning matrix for laboratory storage incompatibility.
 * Never suggests mixing or co-storing incompatible chemicals.
 */
object IncompatibilityChecker {
    private val incompatiblePairs: Map<Set<String>, Pair<String, String>> = mapOf(
        setOf("STRONG_ACID", "STRONG_BASE") to
            ("Phản ứng trung hòa tỏa nhiệt mạnh, nguy cơ bắn tóe ăn mòn." to "Exothermic neutralization hazard."),
        setOf("STRONG_ACID", "CYANIDE_SULFIDE") to
            ("Có thể sinh khí độc nguy hiểm nghiêm trọng." to "Risk of toxic gas evolution."),
        setOf("STRONG_ACID", "OXIDIZER") to
            ("Nguy cơ phản ứng mạnh/phân hủy gây cháy nổ." to "Vigorous reaction/decomposition risk."),
        setOf("OXIDIZER", "FLAMMABLE_ORGANIC") to
            ("Nguy cơ cháy/bốc cháy tự phát cao khi lưu trữ gần nhau." to "High fire/ignition hazard when stored together."),
        setOf("OXIDIZER", "REDUCING") to
            ("Phản ứng oxi hóa–khử tỏa nhiệt mạnh nguy hiểm." to "Violent exothermic redox hazard."),
        setOf("WATER_REACTIVE", "STRONG_ACID") to
            ("Phản ứng tỏa nhiệt và sinh khí dễ cháy." to "Exothermic reaction / flammable gas hazard."),
        setOf("WATER_REACTIVE", "STRONG_BASE") to
            ("Nguy cơ phản ứng nguy hiểm với dung dịch nước/kiềm." to "Hazardous reaction with aqueous/alkali media.")
    )

    fun scan(items: List<ChemicalItem>): List<IncompatibilityWarning> {
        val warnings = mutableListOf<IncompatibilityWarning>()
        for (i in items.indices) {
            for (j in i + 1 until items.size) {
                val a = items[i]
                val b = items[j]
                val ga = a.incompatibilityGroup
                val gb = b.incompatibilityGroup
                if (ga == "NEUTRAL" || gb == "NEUTRAL" || ga == gb) continue
                val pair = incompatiblePairs[setOf(ga, gb)] ?: continue
                warnings += IncompatibilityWarning(
                    chemicalA = "${a.name} (${a.formula})",
                    chemicalB = "${b.name} (${b.formula})",
                    reasonVi = pair.first,
                    reasonEn = pair.second
                )
            }
        }
        return warnings
    }
}
