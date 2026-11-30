package com.h3peq.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.h3peq.app.dsp.BiquadMath
import com.h3peq.app.model.EqBand
import java.util.Locale
import kotlin.math.log10

@Composable
fun EqCurveCard(
    bands: List<EqBand>,
    masterGainDb: Double,
    modifier: Modifier = Modifier
) {
    val curve = remember(bands) { BiquadMath.computeCurve(bands, points = 160) }
    val maxPeak = remember(curve) { curve.maxOfOrNull { it.second } ?: 0.0 }
    val headroom = -(maxPeak + masterGainDb)

    val minLog = remember { log10(20.0) }
    val maxLog = remember { log10(20000.0) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF111827),
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "АЧХ фильтров (20 Гц – 20 кГц)",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF94A3B8)
                )
                val headroomColor = if (headroom >= -0.05) Color(0xFF34D399) else Color(0xFFF87171)
                Text(
                    text = String.format(
                        Locale.US,
                        "Пик: %+.1f дБ  |  Запас: %+.1f дБ",
                        maxPeak,
                        headroom
                    ),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = headroomColor
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
                    .background(Color(0xFF0B1120), RoundedCornerShape(10.dp))
            ) {
                val w = size.width
                val h = size.height
                val padX = 12f
                val padY = 12f
                val plotW = w - padX * 2f
                val plotH = h - padY * 2f

                fun xForFreq(f: Double): Float {
                    val t = ((log10(f.coerceIn(20.0, 20000.0)) - minLog) / (maxLog - minLog)).toFloat()
                    return padX + t * plotW
                }

                fun yForDb(db: Double): Float {
                    val clamped = db.coerceIn(-12.0, 12.0)
                    val t = ((12.0 - clamped) / 24.0).toFloat()
                    return padY + t * plotH
                }

                // Vertical log grid
                val gridFreqs = listOf(20.0, 50.0, 100.0, 200.0, 500.0, 1000.0, 2000.0, 5000.0, 10000.0, 20000.0)
                gridFreqs.forEach { f ->
                    val x = xForFreq(f)
                    drawLine(
                        color = Color(0xFF1E293B),
                        start = Offset(x, padY),
                        end = Offset(x, h - padY),
                        strokeWidth = 1f
                    )
                }

                // Horizontal dB grid
                val gridDbs = listOf(-12.0, -6.0, 0.0, 6.0, 12.0)
                gridDbs.forEach { db ->
                    val y = yForDb(db)
                    drawLine(
                        color = if (db == 0.0) Color(0xFF475569) else Color(0xFF1E293B),
                        start = Offset(padX, y),
                        end = Offset(w - padX, y),
                        strokeWidth = if (db == 0.0) 1.5f else 1f
                    )
                }

                // Dashed curve with Master Gain applied (shows clipping ceiling at 0 dB)
                val shiftedPath = Path()
                curve.forEachIndexed { idx, (f, db) ->
                    val x = xForFreq(f)
                    val y = yForDb(db + masterGainDb)
                    if (idx == 0) shiftedPath.moveTo(x, y) else shiftedPath.lineTo(x, y)
                }
                drawPath(
                    path = shiftedPath,
                    color = Color(0x88F59E0B),
                    style = Stroke(
                        width = 2.2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                )

                // Solid EQ curve (relative to 0 dB)
                val eqPath = Path()
                curve.forEachIndexed { idx, (f, db) ->
                    val x = xForFreq(f)
                    val y = yForDb(db)
                    if (idx == 0) eqPath.moveTo(x, y) else eqPath.lineTo(x, y)
                }
                drawPath(
                    path = eqPath,
                    color = Color(0xFF38BDF8),
                    style = Stroke(width = 3.2f)
                )

                // Band center markers
                bands.forEach { b ->
                    val cx = xForFreq(b.fcHz)
                    val cy = yForDb(b.gainDb)
                    drawCircle(
                        color = Color(0xFF0F172A),
                        radius = 5.5f,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = if (b.gainDb >= 0) Color(0xFF22D3EE) else Color(0xFFF472B6),
                        radius = 3.8f,
                        center = Offset(cx, cy)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("20", "100", "500", "1k", "4k", "10k", "20k").forEach { label ->
                    Text(
                        text = label,
                        fontSize = 10.sp,
                        color = Color(0xFF64748B)
                    )
                }
            }
        }
    }
}
