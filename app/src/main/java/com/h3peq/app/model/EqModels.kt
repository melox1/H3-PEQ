package com.h3peq.app.model

import kotlin.math.roundToInt

data class EqBand(
    val fcHz: Double,
    val gainDb: Double,
    val q: Double
) {
    fun normalized(): EqBand = EqBand(
        fcHz = fcHz.coerceIn(20.0, 20000.0),
        gainDb = (gainDb.coerceIn(-12.0, 12.0) * 100.0).roundToInt() / 100.0,
        q = (q.coerceIn(0.1, 15.0) * 100.0).roundToInt() / 100.0
    )
}

data class EqPreset(
    val id: String,
    val name: String,
    val masterGainDb: Double,
    val bands: List<EqBand>,
    val isBuiltIn: Boolean = false
) {
    fun normalized(): EqPreset {
        val fixedBands = bands.take(10).map { it.normalized() }.toMutableList()
        while (fixedBands.size < 10) {
            fixedBands.add(EqBand(1000.0, 0.0, 1.0))
        }
        return copy(
            masterGainDb = (masterGainDb.coerceIn(-12.0, 12.0) * 100.0).roundToInt() / 100.0,
            bands = fixedBands
        )
    }
}

object BuiltInPresets {
    const val DEFAULT_MAC = "98:80:BB:41:07:13"
    const val DEFAULT_CHANNEL = 11

    val tiltedDfCustom = EqPreset(
        id = "builtin_df_custom",
        name = "Tilted DF (Custom)",
        masterGainDb = -2.5,
        bands = listOf(
            EqBand(50.0, 3.0, 1.0),
            EqBand(110.0, -6.5, 0.5),
            EqBand(310.0, -4.5, 0.8),
            EqBand(763.0, 3.0, 1.2),
            EqBand(1900.0, -1.5, 2.0),
            EqBand(2900.0, 3.0, 2.5),
            EqBand(4000.0, -1.0, 3.0),
            EqBand(7200.0, -4.0, 3.0),
            EqBand(10000.0, 4.0, 1.0),
            EqBand(14100.0, -8.0, 1.0)
        ),
        isBuiltIn = true
    )

    val tiltedDfOctave = EqPreset(
        id = "builtin_df_octave",
        name = "Tilted DF (Octave)",
        masterGainDb = -1.6,
        bands = listOf(
            EqBand(31.0, -2.0, 0.5),
            EqBand(62.0, -5.0, 1.0),
            EqBand(125.0, -3.0, 1.0),
            EqBand(250.0, -6.5, 0.5),
            EqBand(500.0, 1.0, 1.5),
            EqBand(1000.0, 3.0, 1.5),
            EqBand(2000.0, -0.5, 2.0),
            EqBand(4000.0, -1.0, 6.0),
            EqBand(8000.0, -3.0, 6.0),
            EqBand(16000.0, -8.0, 1.0)
        ),
        isBuiltIn = true
    )

    val classic = EqPreset(
        id = "builtin_classic",
        name = "SOUNDPEATS Classic",
        masterGainDb = -2.0,
        bands = listOf(
            EqBand(50.0, 5.0, 0.5),
            EqBand(160.0, -5.0, 1.6),
            EqBand(350.0, -0.5, 0.7),
            EqBand(800.0, 0.5, 1.0),
            EqBand(1600.0, 4.0, 1.0),
            EqBand(2800.0, -3.0, 2.8),
            EqBand(5000.0, 4.0, 2.0),
            EqBand(8000.0, -5.0, 6.0),
            EqBand(12000.0, 2.5, 1.0),
            EqBand(17000.0, -1.0, 1.0)
        ),
        isBuiltIn = true
    )

    val hifi = EqPreset(
        id = "builtin_hifi",
        name = "SOUNDPEATS HIFI",
        masterGainDb = -2.0,
        bands = listOf(
            EqBand(20.0, 4.0, 1.0),
            EqBand(160.0, -0.5, 1.2),
            EqBand(350.0, -2.5, 0.7),
            EqBand(800.0, 1.0, 1.0),
            EqBand(1600.0, 2.5, 1.0),
            EqBand(2800.0, 4.0, 1.0),
            EqBand(5000.0, 1.0, 1.1),
            EqBand(6800.0, 1.0, 1.7),
            EqBand(9800.0, 1.0, 2.0),
            EqBand(14500.0, 2.0, 2.0)
        ),
        isBuiltIn = true
    )

    val flat = EqPreset(
        id = "builtin_flat",
        name = "Flat (Raw DSP)",
        masterGainDb = 0.0,
        bands = listOf(
            EqBand(31.0, 0.0, 1.0),
            EqBand(62.0, 0.0, 1.0),
            EqBand(125.0, 0.0, 1.0),
            EqBand(250.0, 0.0, 1.0),
            EqBand(500.0, 0.0, 1.0),
            EqBand(1000.0, 0.0, 1.0),
            EqBand(2000.0, 0.0, 1.0),
            EqBand(4000.0, 0.0, 1.0),
            EqBand(8000.0, 0.0, 1.0),
            EqBand(16000.0, 0.0, 1.0)
        ),
        isBuiltIn = true
    )

    val all: List<EqPreset> = listOf(
        tiltedDfCustom,
        tiltedDfOctave,
        classic,
        hifi,
        flat
    )
}
