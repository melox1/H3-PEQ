package com.h3peq.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.h3peq.app.model.AncMode
import com.h3peq.app.model.H3DeviceState

@Composable
fun ControlScreen(
    state: H3DeviceState,
    isBusy: Boolean,
    statusText: String,
    onRefresh: () -> Unit,
    onSelectAnc: (AncMode) -> Unit,
    onToggleGameMode: (Boolean) -> Unit,
    onToggleDisableTouch: (Boolean) -> Unit,
    onToggleLdac: (Boolean) -> Unit,
    onToggleMultipoint: (Boolean) -> Unit,
    onToggleLeAudio: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Заряд батареи L / R / Case
        Card(shape = RoundedCornerShape(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                BatteryItem("Левый", state.batteryLeft, Modifier.weight(1f))
                BatteryItem("Правый", state.batteryRight, Modifier.weight(1f))
                BatteryItem("Кейс", state.batteryCase, Modifier.weight(1f))
            }
        }

        // Шумоподавление
        Card(shape = RoundedCornerShape(16.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Шумоподавление",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AncMode.entries.forEach { mode ->
                        val selected = state.ancMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = !isBusy) { onSelectAnc(mode) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Режимы
        Card(shape = RoundedCornerShape(16.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Режимы",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                ToggleRow(
                    title = "Игровой режим",
                    checked = state.gameMode,
                    enabled = !isBusy,
                    onCheckedChange = onToggleGameMode
                )
                ToggleRow(
                    title = "Отключить сенсорное управление",
                    checked = state.disableTouch,
                    enabled = !isBusy,
                    onCheckedChange = onToggleDisableTouch
                )
            }
        }

        // Кодеки и подключение
        Card(shape = RoundedCornerShape(16.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Кодек и подключение",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "LDAC и Multipoint взаимоисключающие: при включении Multipoint прошивка автоматически отключает LDAC.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ToggleRow(
                    title = "LDAC",
                    checked = state.ldac,
                    enabled = !isBusy,
                    onCheckedChange = onToggleLdac
                )
                ToggleRow(
                    title = "Multipoint",
                    checked = state.multipoint,
                    enabled = !isBusy,
                    onCheckedChange = onToggleMultipoint
                )
                ToggleRow(
                    title = "LE Audio",
                    checked = state.leAudio,
                    enabled = !isBusy,
                    onCheckedChange = onToggleLeAudio
                )
            }
        }

        // Кнопка обновления и статус
        Button(
            onClick = onRefresh,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(if (isBusy) "Обмен с наушниками..." else "Обновить состояние")
        }

        if (statusText.isNotBlank() || state.firmware.isNotBlank()) {
            Text(
                text = buildString {
                    if (statusText.isNotBlank()) append(statusText)
                    if (state.firmware.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append("FW: ${state.firmware}")
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BatteryItem(label: String, percent: Int?, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = percent?.let { "$it%" } ?: "—",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        LinearProgressIndicator(
            progress = { ((percent ?: 0).coerceIn(0, 100)) / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}
