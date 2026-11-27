package com.example.airmouse.filter

import kotlin.math.PI
import kotlin.math.abs

/**
 *
 * Adaptivny low-pass filter navrhnuty priamo pre kurzorove/pointerove data.
 * Pri malej rychlosti (ruka v pokoji) silno filtruje sum snimaca a prirodzeny
 * tras ruky -> ziadny drift. Pri velkej rychlosti (rychly pohyb) automaticky
 * znizi cutoff frekvenciu, cim klesne latencia a kurzor "nezaostava".
 *
 * Preco nie obycajny EMA / dead-zone:
 *  - EMA s pevnym alpha je kompromis - bud je pomaly pri rychlom pohybe,
 *    alebo pusti sum pri pomalom.
 *  - Cista dead-zone (ignorovanie hodnot pod prahom) sposobuje "lepkavy"
 *    pocit pri jemnom mierení a stale neodstranuje sum nad prahom.
 *
 * @param minCutoff zakladna hranica filtra v Hz. Nizsie = menej jitteru v pokoji,
 *                  ale vyssie oneskorenie pri pomalom pohybe. Typicky 0.8 - 1.5.
 * @param beta      koeficient adaptacie na rychlost zmeny. Vyssie = filter rychlejsie
 *                  "pusti" signal pri rychlom pohybe. Typicky 0.01 - 0.05.
 * @param dCutoff   cutoff pre filtrovanie derivacie signalu, zvycajne staci 1.0.
 */
class OneEuroFilter(
    private var minCutoff: Double = 1.0,
    private var beta: Double = 0.02,
    private val dCutoff: Double = 1.0
) {
    private var xFilter: LowPassFilter? = null
    private var dxFilter: LowPassFilter? = null
    private var lastTimestampNs: Long = -1L

    /**
     * @param value nova surova hodnota (napr. uhlova rychlost v rad/s)
     * @param timestampNs cas merania v nanosekundach (napr. SensorEvent.timestamp)
     */
    fun filter(value: Double, timestampNs: Long): Double {
        if (lastTimestampNs < 0) {
            lastTimestampNs = timestampNs
            xFilter = LowPassFilter(value)
            dxFilter = LowPassFilter(0.0)
            return value
        }

        val dt = (timestampNs - lastTimestampNs) / 1_000_000_000.0
        lastTimestampNs = timestampNs
        if (dt <= 0.0) return xFilter?.lastValue() ?: value

        val prevX = xFilter?.lastValue() ?: value
        val derivative = (value - prevX) / dt
        val smoothedDerivative = dxFilter!!.filter(derivative, alpha(dCutoff, dt))

        val cutoff = minCutoff + beta * abs(smoothedDerivative)
        return xFilter!!.filter(value, alpha(cutoff, dt))
    }

    /** Vynuluje vnutorny stav - volat pri kazdom (re)starte snimania. */
    fun reset() {
        lastTimestampNs = -1L
        xFilter = null
        dxFilter = null
    }

    private fun alpha(cutoff: Double, dt: Double): Double {
        val tau = 1.0 / (2 * PI * cutoff)
        return 1.0 / (1.0 + tau / dt)
    }

    private class LowPassFilter(initial: Double) {
        private var y = initial

        fun filter(value: Double, alpha: Double): Double {
            y = alpha * value + (1 - alpha) * y
            return y
        }

        fun lastValue() = y
    }
}