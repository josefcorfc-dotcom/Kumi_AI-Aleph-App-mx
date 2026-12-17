package com.example

import com.example.data.CantorMath
import com.example.data.NeuroBinRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CantorMathTest {
    @Test fun hammingDistance_identicalVectors_isZero() {
        assertEquals(0, CantorMath.hammingDistance(listOf(1, 0, 1, 1), listOf(1, 0, 1, 1)))
    }

    @Test fun hammingDistance_singleBitDifference_isOne() {
        assertEquals(1, CantorMath.hammingDistance(listOf(1, 0, 1, 1), listOf(1, 1, 1, 1)))
    }

    @Test fun hammingDistance_allBitsDifferent_equalsLength() {
        assertEquals(4, CantorMath.hammingDistance(listOf(0, 0, 0, 0), listOf(1, 1, 1, 1)))
    }

    @Test fun hammingDistance_isSymmetric() {
        val a = listOf(1, 0, 1, 0, 1)
        val b = listOf(0, 0, 1, 1, 1)
        assertEquals(CantorMath.hammingDistance(a, b), CantorMath.hammingDistance(b, a))
    }

    @Test(expected = IllegalArgumentException::class)
    fun hammingDistance_mismatchedLengths_throws() {
        CantorMath.hammingDistance(listOf(1, 0), listOf(1))
    }

    @Test(expected = IllegalArgumentException::class)
    fun hammingDistance_nonBinaryValue_throws() {
        CantorMath.hammingDistance(listOf(2, 0), listOf(1, 0))
    }

    @Test fun similarity_isReflexive() {
        val v = listOf(1, 0, 1, 0, 0, 1)
        assertEquals(1.0, CantorMath.normalizedSimilarity(v, v), 1e-12)
    }

    @Test fun similarity_m167_singleDiff_exceedsEpsilonButNotH() {
        val a = List(167) { 1 }
        val b = List(167) { if (it == 0) 0 else 1 }
        val beta = CantorMath.normalizedSimilarity(a, b)
        assertTrue(beta >= CantorMath.DEFAULT_EPSILON)
        assertTrue(beta < CantorMath.DEFAULT_H)
    }

    @Test fun exactLimits_m1_bothZero() {
        assertEquals(0, CantorMath.exactCoreLimitH(1))
        assertEquals(0, CantorMath.exactContourLimitEpsilon(1))
    }

    @Test fun exactLimits_m166_bothZero() {
        assertEquals(0, CantorMath.exactCoreLimitH(166))
        assertEquals(0, CantorMath.exactContourLimitEpsilon(166))
    }

    @Test fun exactLimits_m167_firstDifferentiatingLength() {
        assertEquals(0, CantorMath.exactCoreLimitH(167))
        assertEquals(1, CantorMath.exactContourLimitEpsilon(167))
    }

    @Test fun exactLimits_m1000_zeroAndSix() {
        assertEquals(0, CantorMath.exactCoreLimitH(1000))
        assertEquals(6, CantorMath.exactContourLimitEpsilon(1000))
    }

    @Test fun exactLimits_m4999_coreStillZero() {
        assertEquals(0, CantorMath.exactCoreLimitH(4999))
        assertEquals(29, CantorMath.exactContourLimitEpsilon(4999))
    }

    @Test fun exactLimits_m5000_coreOneAndContourThirty() {
        assertEquals(1, CantorMath.exactCoreLimitH(5000))
        assertEquals(30, CantorMath.exactContourLimitEpsilon(5000))
    }

    @Test fun exactLimits_m10000_coreTwoAndContourSixty() {
        assertEquals(2, CantorMath.exactCoreLimitH(10000))
        assertEquals(60, CantorMath.exactContourLimitEpsilon(10000))
    }

    @Test fun maxDiscrepancies_matchesExactIntegerDivisionForDefaultThresholds() {
        for (m in listOf(1, 166, 167, 500, 1000, 4999, 5000, 10000)) {
            assertEquals(CantorMath.exactCoreLimitH(m), CantorMath.maxDiscrepancies(m, CantorMath.DEFAULT_H))
            assertEquals(CantorMath.exactContourLimitEpsilon(m), CantorMath.maxDiscrepancies(m, CantorMath.DEFAULT_EPSILON))
        }
    }

    @Test fun parameterOrdering_validatesEpsilonLeH() {
        assertTrue(CantorMath.areParametersOrdered(0.9998, 0.9940))
        assertFalse(CantorMath.areParametersOrdered(0.9900, 0.9940))
        assertFalse(CantorMath.areParametersOrdered(1.1, 0.5))
    }

    @Test fun alphaBand_defaultIs00058() {
        assertEquals(0.0058, CantorMath.alphaBand(), 1e-12)
    }

    @Test fun cantorSegmentCount_n0_is1() {
        assertEquals(1, CantorMath.cantorSegmentCount(0))
    }

    @Test fun cantorSegmentCount_n4_is16() {
        assertEquals(16, CantorMath.cantorSegmentCount(4))
    }

    @Test fun cantorSegmentLength_n4_isOneOver81() {
        assertEquals(1.0 / 81.0, CantorMath.cantorSegmentLength(4), 1e-12)
    }

    @Test fun buildCantorSet_n4_produces16DisjointIntervalsInUnitInterval() {
        val intervals = CantorMath.buildCantorSet(4)
        assertEquals(16, intervals.size)
        assertEquals(0.0, intervals.first().start, 1e-12)
        assertEquals(1.0, intervals.last().end, 1e-12)
        for (i in 0 until intervals.size - 1) {
            assertTrue(intervals[i].end < intervals[i + 1].start)
        }
    }

    @Test fun collatzStepValue_computes3xPlus1() {
        assertEquals(4012L, CantorMath.collatzStepValue(1337L))
    }

    @Test fun taxonomyRepository_containsFourDisambiguatedDomains() {
        assertEquals(4, NeuroBinRepository.domains.size)
        assertEquals(listOf("pharma", "molecular", "vision", "computation"), NeuroBinRepository.domains.map { it.id })
    }
}
