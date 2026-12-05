package com.h3peq.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.h3peq.app.R
import com.h3peq.app.dsp.BiquadMath
import com.h3peq.app.model.EqBand
import kotlin.math.log10
import kotlin.math.roundToInt

@Composable
fun EqCurveCard(
    bands: List<EqBand>,
    masterGainDb: Double,
    modifier: Modifier = Modifier
) {
    var showDspInfo by remember { mutableStateOf(false) }

    val curve = remember(bands) { BiquadMath.computeCurve(bands, points = 160) }
    val maxPeak = remember(curve) { curve.maxOfOrNull { it.second } ?: 0.0 }
    val headroom = -(maxPeak + masterGainDb)

    val minLog = remember { log10(20.0) }
    val maxLog = remember { log10(20000.0) }
    val padX = 12f
    val gridTicks = remember {
        listOf(
            20.0 to "20",
            50.0 to "50",
            100.0 to "100",
            200.0 to "200",
            500.0 to "500",
            1000.0 to "1k",
            2000.0 to "2k",
            5000.0 to "5k",
            10000.0 to "10k",
            20000.0 to "20k"
        )
    }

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = stringResource(R.string.eq_curve_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = stringResource(R.string.eq_dsp_flat_info_desc),
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .clip(CircleShape)
                            .clickable { showDspInfo = true }
                            .padding(2.dp)
                            .size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                val headroomColor = if (headroom >= -0.05) Color(0xFF34D399) else Color(0xFFF87171)
                Text(
                    text = stringResource(R.string.eq_curve_stats, maxPeak, headroom),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = headroomColor,
                    maxLines = 1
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
                gridTicks.forEach { (f, _) ->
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

            LogFrequencyAxisLabels(
                ticks = gridTicks,
                minLog = minLog,
                maxLog = maxLog,
                padX = padX
            )
        }
    }

    if (showDspInfo) {
        AlertDialog(
            onDismissRequest = { showDspInfo = false },
            title = { Text(stringResource(R.string.eq_dsp_flat_info_title)) },
            text = { Text(stringResource(R.string.eq_dsp_flat_info_body)) },
            confirmButton = {
                TextButton(onClick = { showDspInfo = false }) {
                    Text(stringResource(R.string.ok))
                }
            }
        )
    }
}

@Composable
private fun LogFrequencyAxisLabels(
    ticks: List<Pair<Double, String>>,
    minLog: Double,
    maxLog: Double,
    padX: Float,
    modifier: Modifier = Modifier
) {
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            ticks.forEach { (_, label) ->
                Text(
                    text = label,
                    fontSize = 10.sp,
                    color = Color(0xFF64748B),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0)) }
        val height = placeables.maxOfOrNull { it.height } ?: 0
        val width = constraints.maxWidth
        val plotW = (width - padX * 2f).coerceAtLeast(0f)

        layout(width, height) {
            placeables.forEachIndexed { index, placeable ->
                val f = ticks[index].first
                val t = ((log10(f) - minLog) / (maxLog - minLog)).toFloat()
                val centerX = (padX + t * plotW).roundToInt()
                val maxX = (width - placeable.width).coerceAtLeast(0)
                val x = (centerX - placeable.width / 2).coerceIn(0, maxX)
                placeable.placeRelative(x, 0)
            }
        }
    }
}
