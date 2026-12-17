package com.example.data

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow

data class CantorInterval(
    val index: Int,
    val start: Double,
    val end: Double
) {
    val length: Double get() = end - start
}

object CantorMath {
    const val DEFAULT_H: Double = 0.9998
    const val DEFAULT_EPSILON: Double = 0.9940
    const val MAX_SAFE_CANTOR_N: Int = 14

    fun hammingDistance(a: List<Int>, b: List<Int>): Int {
        require(a.size == b.size && a.isNotEmpty()) { "Los vectores deben tener igual longitud positiva." }
        var diff = 0
        for (i in a.indices) {
            val xa = a[i]
            val xb = b[i]
            require((xa == 0 || xa == 1) && (xb == 0 || xb == 1)) { "Componentes deben pertenecer a {0, 1}." }
            if (xa != xb) diff++
        }
        return diff
    }

    fun normalizedSimilarity(a: List<Int>, b: List<Int>): Double {
        val d = hammingDistance(a, b)
        return 1.0 - (d.toDouble() / a.size.toDouble())
    }

    fun maxDiscrepancies(m: Int, threshold: Double): Int {
        require(m >= 1) { "m debe ser un entero positivo." }
        require(threshold in 0.0..1.0) { "El umbral debe estar en [0, 1]." }
        return floor(m.toDouble() * (1.0 - threshold) + 1e-12).toInt()
    }

    fun exactCoreLimitH(m: Int): Int {
        require(m >= 1) { "m debe ser un entero positivo." }
        return m / 5000
    }

    fun exactContourLimitEpsilon(m: Int): Int {
        require(m >= 1) { "m debe ser un entero positivo." }
        return (3 * m) / 500
    }

    fun areParametersOrdered(h: Double, epsilon: Double): Boolean =
        epsilon >= 0.0 && h <= 1.0 && epsilon <= h

    fun alphaBand(h: Double = DEFAULT_H, epsilon: Double = DEFAULT_EPSILON): Double =
        abs(h - epsilon)

    fun cantorSegmentCount(n: Int): Int {
        require(n in 0..MAX_SAFE_CANTOR_N) { "n debe estar entre 0 y $MAX_SAFE_CANTOR_N." }
        return 1 shl n
    }

    fun cantorSegmentLength(n: Int): Double {
        require(n in 0..MAX_SAFE_CANTOR_N) { "n debe estar entre 0 y $MAX_SAFE_CANTOR_N." }
        return 3.0.pow(-n.toDouble())
    }

    fun buildCantorSet(n: Int): List<CantorInterval> {
        require(n in 0..MAX_SAFE_CANTOR_N) { "n debe estar entre 0 y $MAX_SAFE_CANTOR_N." }
        var current = listOf(CantorInterval(index = 0, start = 0.0, end = 1.0))
        repeat(n) {
            val next = ArrayList<CantorInterval>(current.size * 2)
            for (interval in current) {
                val third = (interval.end - interval.start) / 3.0
                next += CantorInterval(next.size, interval.start, interval.start + third)
                next += CantorInterval(next.size, interval.end - third, interval.end)
            }
            current = next
        }
        return current
    }

    fun collatzStepValue(x: Long): Long = 3L * x + 1L
}
