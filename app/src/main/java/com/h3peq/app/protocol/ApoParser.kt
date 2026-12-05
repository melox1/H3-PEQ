package com.h3peq.app.protocol

import android.content.Context
import com.h3peq.app.R
import com.h3peq.app.model.EqBand
import com.h3peq.app.model.EqPreset
import java.util.Locale

object ApoParser {
    data class ParseResult(
        val masterGainDb: Double,
        val bands: List<EqBand>,
        val parsedCount: Int,
        val warnings: List<String>
    )

    private val preampRegex = Regex(
        """Preamp\s*:\s*([+-]?\d+(?:[.,]\d+)?)\s*dB""",
        RegexOption.IGNORE_CASE
    )

    private val filterRegex = Regex(
        """Filter\s+\d+\s*:\s*(ON|OFF)\s+([A-Z0-9]+)\s+Fc\s+(\d+(?:[.,]\d+)?)\s*Hz\s+Gain\s+([+-]?\d+(?:[.,]\d+)?)\s*dB(?:\s+Q\s+(\d+(?:[.,]\d+)?))?""",
        RegexOption.IGNORE_CASE
    )

    fun parse(text: String, context: Context? = null): ParseResult {
        val warnings = mutableListOf<String>()
        var preamp = 0.0
        preampRegex.find(text)?.let { m ->
            preamp = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: 0.0
        }

        val bands = mutableListOf<EqBand>()
        var skippedNonPk = 0

        for (line in text.lines()) {
            val m = filterRegex.find(line) ?: continue
            val state = m.groupValues[1].uppercase(Locale.US)
            if (state != "ON") continue

            val type = m.groupValues[2].uppercase(Locale.US)
            if (type != "PK" && type != "PEQ") {
                skippedNonPk++
                continue
            }

            val fc = m.groupValues[3].replace(',', '.').toDoubleOrNull() ?: continue
            val gain = m.groupValues[4].replace(',', '.').toDoubleOrNull() ?: continue
            val q = m.groupValues[5].replace(',', '.').toDoubleOrNull() ?: 1.0

            bands.add(EqBand(fc, gain, q).normalized())
        }

        val parsedCount = bands.size
        if (skippedNonPk > 0) {
            warnings.add(
                context?.getString(R.string.apo_warn_skipped_non_pk, skippedNonPk)
                    ?: "Skipped non-PK filters (LSC/HSC): $skippedNonPk — H3 only supports PK."
            )
        }
        if (bands.size > 10) {
            warnings.add(
                context?.getString(R.string.apo_warn_too_many_bands, bands.size)
                    ?: "Found ${bands.size} bands — using the first 10."
            )
        }
        if (bands.isEmpty()) {
            warnings.add(
                context?.getString(R.string.apo_warn_no_filters)
                    ?: "No active filters found matching 'Filter N: ON PK Fc ... Gain ... Q ...'."
            )
        }

        val finalBands = bands.take(10).toMutableList()
        while (finalBands.size < 10) {
            finalBands.add(EqBand(1000.0, 0.0, 1.0))
        }

        return ParseResult(
            masterGainDb = preamp.coerceIn(-12.0, 12.0),
            bands = finalBands,
            parsedCount = parsedCount,
            warnings = warnings
        )
    }

    fun export(preset: EqPreset): String {
        val sb = StringBuilder()
        sb.appendLine(String.format(Locale.US, "Preamp: %.1f dB", preset.masterGainDb))
        preset.bands.take(10).forEachIndexed { idx, b ->
            val fcStr = if (b.fcHz % 1.0 == 0.0) {
                b.fcHz.toInt().toString()
            } else {
                String.format(Locale.US, "%.1f", b.fcHz)
            }
            sb.appendLine(
                String.format(
                    Locale.US,
                    "Filter %d: ON PK Fc %s Hz Gain %.1f dB Q %.2f",
                    idx + 1,
                    fcStr,
                    b.gainDb,
                    b.q
                )
            )
        }
        return sb.toString().trimEnd()
    }
}
