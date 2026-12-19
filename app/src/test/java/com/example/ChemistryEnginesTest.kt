package com.example

import com.example.data.ChemicalItem
import com.example.domain.DataPoint
import com.example.domain.DataStatsEngine
import com.example.domain.EquationBalancer
import com.example.domain.FormulaParser
import com.example.domain.IncompatibilityChecker
import com.example.domain.ReactionCalculators
import com.example.domain.SpectraAnalyzer
import com.example.domain.SpectrumKind
import com.example.domain.TitrationSimulator
import com.example.domain.TitrationSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChemistryEnginesTest {

    @Test
    fun formulaParser_calculatesStandardAndHydrateMolecularWeights() {
        val h2o = FormulaParser.parse("H2O").getOrThrow()
        assertEquals(18.015, h2o.molecularWeight, 0.01)
        assertEquals(3, h2o.totalAtoms)

        val aspirin = FormulaParser.parse("C9H8O4").getOrThrow()
        assertEquals(180.159, aspirin.molecularWeight, 0.02)

        val caoh2 = FormulaParser.parse("Ca(OH)2").getOrThrow()
        assertEquals(74.092, caoh2.molecularWeight, 0.02)
        assertEquals(2, caoh2.atomCounts["O"])
        assertEquals(2, caoh2.atomCounts["H"])

        val cuso4Hydrate = FormulaParser.parse("CuSO4·5H2O").getOrThrow()
        assertEquals(249.677, cuso4Hydrate.molecularWeight, 0.05)

        val invalid = FormulaParser.parse("Zz2O3")
        assertTrue(invalid.isFailure)
    }

    @Test
    fun equationBalancer_balancesSimpleAndRedoxEquations() {
        val fe = EquationBalancer.balance("Fe + O2 -> Fe2O3").getOrThrow()
        assertEquals("4Fe + 3O2 → 2Fe2O3", fe.balancedEquation)

        val acidBase = EquationBalancer.balance("Ca(OH)2 + H3PO4 -> Ca3(PO4)2 + H2O").getOrThrow()
        assertEquals("3Ca(OH)2 + 2H3PO4 → Ca3(PO4)2 + 6H2O", acidBase.balancedEquation)

        val kmno4 = EquationBalancer.balance("KMnO4 + HCl -> KCl + MnCl2 + H2O + Cl2").getOrThrow()
        assertEquals("2KMnO4 + 16HCl → 2KCl + 2MnCl2 + 8H2O + 5Cl2", kmno4.balancedEquation)
        assertTrue(kmno4.atomVerification.values.all { it.first == it.second })

        val bad = EquationBalancer.balance("Fe + O2")
        assertTrue(bad.isFailure)
    }

    @Test
    fun reactionCalculators_stoichiometryPhBufferAndGibbs() {
        val stoich = ReactionCalculators.calculateStoichiometry(
            massA = 4.0, molarMassA = 2.016, coeffA = 2.0,
            massB = 32.0, molarMassB = 31.998, coeffB = 1.0,
            coeffProduct = 2.0, molarMassProduct = 18.015,
            actualYieldMass = 32.4
        ).getOrThrow()
        assertTrue(stoich.primaryResult.contains("A"))
        assertTrue(stoich.primaryResult.contains("90"))

        val strongAcid = ReactionCalculators.calculateAcidBasePh(0.01, isAcid = true, isStrong = true, pKaOrPKb = null).getOrThrow()
        assertTrue(strongAcid.primaryResult.contains("2.000"))

        val weakAcid = ReactionCalculators.calculateAcidBasePh(0.1, isAcid = true, isStrong = false, pKaOrPKb = 4.76).getOrThrow()
        assertTrue(weakAcid.primaryResult.contains("2.88"))

        val buffer = ReactionCalculators.calculateBufferPh(4.76, 0.1, 0.1).getOrThrow()
        assertTrue(buffer.primaryResult.contains("4.760"))

        val gibbs = ReactionCalculators.calculateGibbsThermo(-92.4, -198.7, 298.15).getOrThrow()
        assertTrue(gibbs.primaryResult.contains("-33.15"))
    }

    @Test
    fun titrationSimulator_matchesEquivalenceAndHalfEquivalencePhysics() {
        val strongCurve = TitrationSimulator.simulateCurve(
            system = TitrationSystem.STRONG_ACID_STRONG_BASE,
            analyteConcM = 0.1,
            analyteVolMl = 25.0,
            titrantConcM = 0.1,
            pKaOrPKb = 0.0
        )
        assertEquals(25.0, strongCurve.equivalenceVolumeMl, 0.001)
        assertEquals(7.0, strongCurve.equivalencePh, 0.02)

        val weakCurve = TitrationSimulator.simulateCurve(
            system = TitrationSystem.WEAK_ACID_STRONG_BASE,
            analyteConcM = 0.1,
            analyteVolMl = 25.0,
            titrantConcM = 0.1,
            pKaOrPKb = 4.76
        )
        assertEquals(25.0, weakCurve.equivalenceVolumeMl, 0.001)
        assertTrue(weakCurve.equivalencePh > 8.0)
        assertNotNull(weakCurve.halfEquivalencePh)
        assertEquals(4.76, weakCurve.halfEquivalencePh!!, 0.05)
    }

    @Test
    fun dataStatsEngine_computesExactOlsAndOutliers() {
        val pts = listOf(
            DataPoint(1.0, 2.0),
            DataPoint(2.0, 4.0),
            DataPoint(3.0, 6.0),
            DataPoint(4.0, 8.0)
        )
        val res = DataStatsEngine.analyze(pts).getOrThrow()
        assertEquals(5.0, res.meanY, 0.001)
        assertEquals(5.0, res.medianY, 0.001)
        val reg = res.regression!!
        assertEquals(2.0, reg.slope, 0.001)
        assertEquals(0.0, reg.intercept, 0.001)
        assertEquals(1.0, reg.rSquared, 0.0001)
        val solvedX = DataStatsEngine.solveCalibrationX(10.0, reg).getOrThrow()
        assertEquals(5.0, solvedX, 0.001)

        val withOutlier = pts + DataPoint(5.0, 100.0)
        val resOut = DataStatsEngine.analyze(withOutlier).getOrThrow()
        assertFalse(resOut.iqrOutliers.isEmpty())
    }

    @Test
    fun spectraAnalyzer_parsesAndDetectsPeaks() {
        val raw = """
            # Sample synthetic test points
            1000, 0.1
            1500, 0.15
            1710, 0.95
            1900, 0.12
            2500, 0.10
            3400, 0.85
            3800, 0.10
        """.trimIndent()
        val parsed = SpectraAnalyzer.parseXY(raw).getOrThrow()
        assertEquals(7, parsed.size)
        val analysis = SpectraAnalyzer.analyze(parsed, SpectrumKind.FTIR, applyBaseline = false, minProminenceRatio = 0.2)
        assertEquals(2, analysis.peaks.size)
        assertTrue(analysis.peaks.any { it.suggestedAssignment.contains("C=O") })
        assertTrue(analysis.peaks.any { it.suggestedAssignment.contains("O–H") })
    }

    @Test
    fun incompatibilityChecker_flagsIncompatiblePairs() {
        val list = listOf(
            ChemicalItem(name = "HCl", formula = "HCl", incompatibilityGroup = "STRONG_ACID"),
            ChemicalItem(name = "NaOH", formula = "NaOH", incompatibilityGroup = "STRONG_BASE"),
            ChemicalItem(name = "NaCl", formula = "NaCl", incompatibilityGroup = "NEUTRAL")
        )
        val warnings = IncompatibilityChecker.scan(list)
        assertEquals(1, warnings.size)
    }
}
