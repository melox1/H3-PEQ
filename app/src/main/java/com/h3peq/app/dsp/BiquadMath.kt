package com.h3peq.app.dsp

import com.h3peq.app.model.EqBand
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object BiquadMath {
    private const val SAMPLE_RATE = 48000.0

    private data class Coeffs(
        val b0: Double,
        val b1: Double,
        val b2: Double,
        val a0: Double,
        val a1: Double,
        val a2: Double
    )

    private fun peakingCoeffs(band: EqBand): Coeffs {
        val fc = band.fcHz.coerceIn(10.0, SAMPLE_RATE * 0.49)
        val q = band.q.coerceAtLeast(0.05)
        val a = 10.0.pow(band.gainDb / 40.0)
        val w0 = 2.0 * PI * fc / SAMPLE_RATE
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)

        return Coeffs(
            b0 = 1.0 + alpha * a,
            b1 = -2.0 * cosW0,
            b2 = 1.0 - alpha * a,
            a0 = 1.0 + alpha / a,
            a1 = -2.0 * cosW0,
            a2 = 1.0 - alpha / a
        )
    }

    private fun magnitudeDb(c: Coeffs, freqHz: Double): Double {
        val w = 2.0 * PI * freqHz / SAMPLE_RATE
        val cos1 = cos(w)
        val sin1 = sin(w)
        val cos2 = cos(2.0 * w)
        val sin2 = sin(2.0 * w)

        val numRe = c.b0 + c.b1 * cos1 + c.b2 * cos2
        val numIm = -c.b1 * sin1 - c.b2 * sin2
        val denRe = c.a0 + c.a1 * cos1 + c.a2 * cos2
        val denIm = -c.a1 * sin1 - c.a2 * sin2

        val numMag = sqrt(numRe * numRe + numIm * numIm)
        val denMag = sqrt(denRe * denRe + denIm * denIm).coerceAtLeast(1e-12)
        return 20.0 * log10((numMag / denMag).coerceAtLeast(1e-12))
    }

    /**
     * Returns list of (freqHz, gainDb) pairs across 20 Hz .. 20000 Hz on a log grid.
     */
    fun computeCurve(bands: List<EqBand>, points: Int = 180): List<Pair<Double, Double>> {
        val activeCoeffs = bands
            .filter { abs(it.gainDb) > 1e-4 }
            .map { peakingCoeffs(it) }

        val minLog = log10(20.0)
        val maxLog = log10(20000.0)
        val result = ArrayList<Pair<Double, Double>>(points)

        for (i in 0 until points) {
            val t = i.toDouble() / (points - 1)
            val freq = 10.0.pow(minLog + t * (maxLog - minLog))
            var sumDb = 0.0
            for (c in activeCoeffs) {
                sumDb += magnitudeDb(c, freq)
            }
            result.add(freq to sumDb)
        }
        return result
    }

    /**
     * Maximum positive boost of the composite curve (dB).
     */
    fun maxBoostDb(bands: List<EqBand>): Double {
        val curve = computeCurve(bands, points = 240)
        return curve.maxOfOrNull { it.second }?.coerceAtLeast(0.0) ?: 0.0
    }

    /**
     * Recommended negative Master Gain (0.1 dB step) to avoid digital clipping.
     */
    fun recommendedMasterGainDb(bands: List<EqBand>): Double {
        val peak = maxBoostDb(bands)
        if (peak <= 0.05) return 0.0
        val rounded = ceil(peak * 10.0) / 10.0
        return (-rounded).coerceIn(-12.0, 0.0)
    }
}
