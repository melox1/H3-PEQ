@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.h3peq.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.h3peq.app.R
import com.h3peq.app.bluetooth.BondedBtDevice
import com.h3peq.app.bluetooth.BtActionResult
import com.h3peq.app.bluetooth.H3BluetoothClient
import com.h3peq.app.bt.H3ControlClient
import com.h3peq.app.data.AppSettings
import com.h3peq.app.data.PresetRepository
import com.h3peq.app.data.WorkingDraft
import com.h3peq.app.dsp.BiquadMath
import com.h3peq.app.model.BuiltInPresets
import com.h3peq.app.model.EqBand
import com.h3peq.app.model.EqPreset
import com.h3peq.app.model.H3DeviceState
import com.h3peq.app.protocol.ApoParser
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

private val AppDarkColors = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF082F49),
    secondary = Color(0xFFF59E0B),
    background = Color(0xFF0B1120),
    surface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFF1E293B),
    onBackground = Color(0xFFF1F5F9),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF94A3B8)
)

@Composable
fun H3PeqApp(
    hasBluetoothPermission: Boolean,
    onRequestPermissions: () -> Unit
) {
    val context = LocalContext.current
    val repo = remember { PresetRepository(context) }
    val btClient = remember { H3BluetoothClient(context) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var allPresets by remember { mutableStateOf(repo.loadAllPresets()) }
    var settings by remember { mutableStateOf(repo.loadSettings()) }
    val controlClient = remember { H3ControlClient(context) }
    var selectedTab by remember { mutableIntStateOf(1) } // 0 = Control, 1 = Equalizer, 2 = Settings
    var deviceState by remember { mutableStateOf(H3DeviceState()) }
    var controlBusy by remember { mutableStateOf(false) }
    var controlStatus by remember { mutableStateOf("") }

    LaunchedEffect(hasBluetoothPermission, settings.deviceMac) {
        if (hasBluetoothPermission && settings.deviceMac.isBlank()) {
            val h3 = btClient.listBondedDevices().firstOrNull {
                it.name.contains("H3", ignoreCase = true) ||
                    it.name.contains("SOUNDPEATS", ignoreCase = true)
            }
            if (h3 != null) {
                val updated = settings.copy(deviceMac = h3.address, deviceName = h3.name)
                settings = updated
                repo.saveSettings(updated)
            }
        }
    }

    val initialDraft = remember { repo.loadDraft() }
    val initialPreset = remember {
        val targetId = initialDraft?.selectedPresetId ?: BuiltInPresets.tiltedDfCustom.id
        allPresets.find { it.id == targetId } ?: BuiltInPresets.tiltedDfCustom
    }

    var selectedPresetId by remember {
        mutableStateOf(initialDraft?.selectedPresetId ?: initialPreset.id)
    }
    var masterGainDb by remember {
        mutableDoubleStateOf(initialDraft?.masterGainDb ?: initialPreset.masterGainDb)
    }
    var bands by remember {
        mutableStateOf(initialDraft?.bands ?: initialPreset.bands)
    }
    var lastSentToDsp by remember { mutableStateOf(repo.loadLastSentToDsp()) }

    val isMatchesLastSent = remember(lastSentToDsp, masterGainDb, bands) {
        val sent = lastSentToDsp ?: return@remember false
        abs(sent.masterGainDb - masterGainDb) <= 0.01 &&
            sent.bands.zip(bands).all { (a, b) ->
                abs(a.fcHz - b.fcHz) <= 0.05 &&
                    abs(a.gainDb - b.gainDb) <= 0.01 &&
                    abs(a.q - b.q) <= 0.005
            }
    }

    val isSortedByFreq = remember(bands) {
        bands.zipWithNext().all { (a, b) -> a.fcHz <= b.fcHz }
    }

    // Persist working draft automatically on every edit so nothing is ever lost
    LaunchedEffect(selectedPresetId, masterGainDb, bands) {
        repo.saveDraft(WorkingDraft(selectedPresetId, masterGainDb, bands))
    }

    val activePreset = allPresets.find { it.id == selectedPresetId }
    val selectedPreset = activePreset ?: BuiltInPresets.tiltedDfCustom
    val isModified = remember(activePreset, masterGainDb, bands) {
        if (activePreset == null) {
            true
        } else {
            abs(activePreset.masterGainDb - masterGainDb) > 0.01 ||
                activePreset.bands.zip(bands).any { (a, b) ->
                    abs(a.fcHz - b.fcHz) > 0.05 ||
                        abs(a.gainDb - b.gainDb) > 0.01 ||
                        abs(a.q - b.q) > 0.005
                }
        }
    }

    var isBusy by remember { mutableStateOf(false) }
    var progressSent by remember { mutableIntStateOf(0) }
    var statusText by remember {
        mutableStateOf(context.getString(R.string.ready_to_send, settings.deviceMac))
    }
    var statusIsError by remember { mutableStateOf(false) }
    var lastLogs by remember { mutableStateOf<List<String>>(emptyList()) }

    // Dialog states
    var editingBandIndex by remember { mutableStateOf<Int?>(null) }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showDeviceDialog by remember { mutableStateOf(false) }
    var showLogsDialog by remember { mutableStateOf(false) }

    MaterialTheme(colorScheme = AppDarkColors) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xFF0F172A),
                        titleContentColor = Color(0xFFF8FAFC)
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "H3 PEQ",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                maxLines = 1
                            )
                            Text(
                                text = settings.deviceName,
                                fontSize = 13.sp,
                                color = Color(0xFF94A3B8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            enabled = !isBusy,
                            onClick = {
                                if (!hasBluetoothPermission) {
                                    onRequestPermissions()
                                    return@IconButton
                                }
                                scope.launch {
                                    isBusy = true
                                    statusIsError = false
                                    statusText = context.getString(R.string.checking_connection)
                                    val res = btClient.probe(
                                        settings.deviceMac,
                                        settings.rfcommChannel,
                                        settings.preferDirectChannel
                                    )
                                    isBusy = false
                                    when (res) {
                                        is BtActionResult.Success -> {
                                            statusText = res.summary
                                            statusIsError = false
                                            lastLogs = res.details
                                        }
                                        is BtActionResult.Failure -> {
                                            statusText = res.error
                                            statusIsError = true
                                            lastLogs = res.details
                                        }
                                    }
                                }
                            }
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.cd_check_connection)
                            )
                        }
                        IconButton(
                            enabled = !isBusy,
                            onClick = {
                                if (!hasBluetoothPermission) {
                                    onRequestPermissions()
                                }
                                showDeviceDialog = true
                            }
                        ) {
                            Icon(
                                Icons.Default.Bluetooth,
                                contentDescription = stringResource(R.string.cd_bluetooth_device)
                            )
                        }
                    }
                )
            },
            bottomBar = {
                Column {
                    if (selectedTab == 1) {
                        Surface(
                            color = Color(0xFF0F172A),
                            tonalElevation = 8.dp,
                            border = BorderStroke(1.dp, Color(0xFF1E293B))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                if (isBusy) {
                                    LinearProgressIndicator(
                                        progress = { if (progressSent > 0) progressSent / 10f else 0.1f },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 8.dp)
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = lastLogs.isNotEmpty()) { showLogsDialog = true },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = statusText,
                                        fontSize = 12.sp,
                                        color = if (statusIsError) Color(0xFFF87171) else Color(0xFF94A3B8),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Button(
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    onClick = {
                                        if (!hasBluetoothPermission) {
                                            onRequestPermissions()
                                            return@Button
                                        }
                                        scope.launch {
                                            isBusy = true
                                            progressSent = 0
                                            statusIsError = false
                                            statusText = context.getString(R.string.sending_bands)
                                            val sentSnapshot = WorkingDraft(
                                                selectedPresetId = selectedPresetId,
                                                masterGainDb = masterGainDb,
                                                bands = bands
                                            )
                                            val res = btClient.applyEq(
                                                macAddress = settings.deviceMac,
                                                masterGainDb = sentSnapshot.masterGainDb,
                                                bands = sentSnapshot.bands,
                                                channel = settings.rfcommChannel,
                                                preferDirectChannel = settings.preferDirectChannel,
                                                onProgress = { sent, total ->
                                                    progressSent = sent
                                                    statusText = context.getString(
                                                        R.string.writing_dsp_progress,
                                                        sent,
                                                        total
                                                    )
                                                }
                                            )
                                            isBusy = false
                                            when (res) {
                                                is BtActionResult.Success -> {
                                                    statusText = res.summary
                                                    statusIsError = false
                                                    lastLogs = res.details
                                                    lastSentToDsp = sentSnapshot
                                                    repo.saveLastSentToDsp(sentSnapshot)
                                                }
                                                is BtActionResult.Failure -> {
                                                    statusText = res.error
                                                    statusIsError = true
                                                    lastLogs = res.details
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.GraphicEq,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isBusy) {
                                            stringResource(R.string.writing_dsp_button, progressSent)
                                        } else {
                                            stringResource(R.string.apply_to_h3)
                                        },
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp
                                    )
                                }
                            }
                        }
                    }

                    NavigationBar(containerColor = Color(0xFF0F172A)) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = { Icon(Icons.Default.Home, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_control)) }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Icon(Icons.Default.GraphicEq, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_equalizer)) }
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_settings)) }
                        )
                    }
                }
            }
        ) { paddingValues ->
            when (selectedTab) {
                0 -> Box(modifier = Modifier.padding(paddingValues)) {
                    ControlScreen(
                        state = deviceState,
                        isBusy = controlBusy,
                        statusText = controlStatus,
                        onRefresh = {
                            scope.launch {
                                controlBusy = true
                                val res = controlClient.readState(settings.deviceMac, deviceState)
                                deviceState = res.state
                                controlStatus = res.message
                                controlBusy = false
                            }
                        },
                        onSelectAnc = { mode ->
                            deviceState = deviceState.copy(ancMode = mode)
                            scope.launch {
                                controlBusy = true
                                val res = controlClient.setAncMode(settings.deviceMac, deviceState, mode)
                                deviceState = res.state
                                controlStatus = res.message
                                controlBusy = false
                            }
                        },
                        onToggleLdac = { on ->
                            deviceState = deviceState.copy(
                                ldac = on,
                                multipoint = if (on) false else deviceState.multipoint
                            )
                            scope.launch {
                                controlBusy = true
                                val res = controlClient.setLdac(settings.deviceMac, deviceState, on)
                                deviceState = res.state
                                controlStatus = res.message
                                controlBusy = false
                            }
                        },
                        onToggleMultipoint = { on ->
                            deviceState = deviceState.copy(
                                multipoint = on,
                                ldac = if (on) false else deviceState.ldac
                            )
                            scope.launch {
                                controlBusy = true
                                val res = controlClient.setMultipoint(settings.deviceMac, deviceState, on)
                                deviceState = res.state
                                controlStatus = res.message
                                controlBusy = false
                            }
                        },
                        onToggleLeAudio = { on ->
                            deviceState = deviceState.copy(leAudio = on)
                            scope.launch {
                                controlBusy = true
                                val res = controlClient.setLeAudio(settings.deviceMac, deviceState, on)
                                deviceState = res.state
                                controlStatus = res.message
                                controlBusy = false
                            }
                        }
                    )
                }
                1 -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!hasBluetoothPermission) {
                            item {
                                Surface(
                                    color = Color(0xFF451A03),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, Color(0xFFF59E0B))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = stringResource(R.string.bt_permission_needed),
                                            fontSize = 12.sp,
                                            color = Color(0xFFFEF3C7),
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = onRequestPermissions) {
                                            Text(stringResource(R.string.grant), color = Color(0xFFFBBF24))
                                        }
                                    }
                                }
                            }
                        }

                        // 1. Live frequency response curve
                        item {
                            EqCurveCard(bands = bands, masterGainDb = masterGainDb)
                        }

                        // 2. Preset chips & preset management
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF111827)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isModified) {
                                                stringResource(R.string.presets_modified, selectedPreset.name)
                                            } else {
                                                stringResource(R.string.presets)
                                            },
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isModified) Color(0xFFFBBF24) else Color(0xFF94A3B8),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )

                                        Spacer(modifier = Modifier.width(8.dp))

                                        val hasLastSent = lastSentToDsp != null
                                        val chipContainerColor = when {
                                            !hasLastSent -> Color.Transparent
                                            isMatchesLastSent -> Color(0xFF0C4A6E)
                                            else -> Color(0xFF1E293B)
                                        }
                                        val chipBorderColor = when {
                                            !hasLastSent -> Color(0xFF334155)
                                            isMatchesLastSent -> Color(0xFF38BDF8)
                                            else -> Color(0xFF38BDF8).copy(alpha = 0.5f)
                                        }
                                        val chipContentColor = when {
                                            !hasLastSent -> Color(0xFF475569)
                                            isMatchesLastSent -> Color(0xFFE0F2FE)
                                            else -> Color(0xFF38BDF8)
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = chipContainerColor,
                                            border = BorderStroke(1.dp, chipBorderColor),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable(enabled = hasLastSent) {
                                                    val sent = lastSentToDsp ?: return@clickable
                                                    selectedPresetId = if (allPresets.any { it.id == sent.selectedPresetId }) {
                                                        sent.selectedPresetId
                                                    } else {
                                                        ""
                                                    }
                                                    masterGainDb = sent.masterGainDb
                                                    bands = sent.bands
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(
                                                            context.getString(R.string.last_sent_loaded)
                                                        )
                                                    }
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.History,
                                                    contentDescription = null,
                                                    tint = chipContentColor,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = stringResource(R.string.last_sent_to_dsp),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = chipContentColor,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))

                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        allPresets.forEach { preset ->
                                            val selected = preset.id == selectedPresetId
                                            FilterChip(
                                                selected = selected,
                                                onClick = {
                                                    selectedPresetId = preset.id
                                                    masterGainDb = preset.masterGainDb
                                                    bands = preset.bands
                                                },
                                                label = {
                                                    Text(
                                                        text = preset.name,
                                                        fontSize = 12.sp
                                                    )
                                                },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = Color(0xFF0284C7),
                                                    selectedLabelColor = Color.White
                                                )
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Save (active blue when modified, gray disabled when not)
                                        OutlinedIconButton(
                                            modifier = Modifier.size(36.dp),
                                            enabled = isModified,
                                            colors = IconButtonDefaults.outlinedIconButtonColors(
                                                contentColor = Color(0xFF38BDF8),
                                                disabledContentColor = Color(0xFF475569)
                                            ),
                                            border = BorderStroke(
                                                1.dp,
                                                if (isModified) Color(0xFF38BDF8).copy(alpha = 0.6f) else Color(0xFF334155)
                                            ),
                                            onClick = { showSaveAsDialog = true }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Save,
                                                contentDescription = stringResource(R.string.cd_save),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }

                                        OutlinedButton(
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            onClick = { showImportDialog = true }
                                        ) {
                                            Icon(Icons.Default.ContentPaste, null, Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(stringResource(R.string.import_apo), fontSize = 12.sp, maxLines = 1)
                                        }

                                        OutlinedButton(
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            onClick = {
                                                val apoText = ApoParser.export(
                                                    selectedPreset.copy(masterGainDb = masterGainDb, bands = bands)
                                                )
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("H3 PEQ APO", apoText))
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(context.getString(R.string.apo_copied))
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.ContentCopy, null, Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(stringResource(R.string.export_apo), fontSize = 12.sp, maxLines = 1)
                                        }

                                        // Delete (always visible: red for user presets, gray disabled for built-in)
                                        val canDelete = activePreset != null && !activePreset.isBuiltIn
                                        OutlinedIconButton(
                                            modifier = Modifier.size(36.dp),
                                            enabled = canDelete,
                                            colors = IconButtonDefaults.outlinedIconButtonColors(
                                                contentColor = Color(0xFFF87171),
                                                disabledContentColor = Color(0xFF475569)
                                            ),
                                            border = BorderStroke(
                                                1.dp,
                                                if (canDelete) Color(0xFFF87171).copy(alpha = 0.5f) else Color(0xFF334155)
                                            ),
                                            onClick = { showDeleteDialog = true }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = stringResource(R.string.cd_delete),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Master Gain (Preamp) row
                        item {
                            val dbUnit = stringResource(R.string.db_unit)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF111827)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = stringResource(R.string.master_gain_title),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = stringResource(R.string.master_gain_subtitle),
                                            fontSize = 11.sp,
                                            color = Color(0xFF64748B)
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            modifier = Modifier.size(34.dp),
                                            onClick = {
                                                masterGainDb = ((masterGainDb - 0.5).coerceIn(-12.0, 12.0) * 10.0).roundToInt() / 10.0
                                            }
                                        ) {
                                            Icon(Icons.Default.Remove, contentDescription = "-0.5 dB")
                                        }
                                        Text(
                                            text = String.format(Locale.US, "%+.1f %s", masterGainDb, dbUnit),
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = Color(0xFFF59E0B),
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                        IconButton(
                                            modifier = Modifier.size(34.dp),
                                            onClick = {
                                                masterGainDb = ((masterGainDb + 0.5).coerceIn(-12.0, 12.0) * 10.0).roundToInt() / 10.0
                                            }
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "+0.5 dB")
                                        }
                                        IconButton(
                                            modifier = Modifier.size(34.dp),
                                            onClick = {
                                                masterGainDb = BiquadMath.recommendedMasterGainDb(bands)
                                            }
                                        ) {
                                            Icon(
                                                Icons.Default.AutoFixHigh,
                                                contentDescription = stringResource(R.string.cd_auto_preamp),
                                                tint = Color(0xFF38BDF8)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 4. Band list header
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.bands_header),
                                    fontSize = 12.sp,
                                    color = Color(0xFF94A3B8)
                                )

                                val sortEnabled = !isSortedByFreq
                                OutlinedIconButton(
                                    modifier = Modifier.size(32.dp),
                                    enabled = sortEnabled,
                                    colors = IconButtonDefaults.outlinedIconButtonColors(
                                        contentColor = Color(0xFF38BDF8),
                                        disabledContentColor = Color(0xFF475569)
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (sortEnabled) Color(0xFF38BDF8).copy(alpha = 0.6f) else Color(0xFF334155)
                                    ),
                                    onClick = {
                                        bands = bands.sortedBy { it.fcHz }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Sort,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        // 5. 10 parametric band rows
                        itemsIndexed(bands) { index, band ->
                            BandRow(
                                index = index,
                                band = band,
                                onEditClick = { editingBandIndex = index },
                                onGainStep = { delta ->
                                    bands = bands.mapIndexed { i, b ->
                                        if (i == index) b.copy(gainDb = b.gainDb + delta).normalized() else b
                                    }
                                }
                            )
                        }
                    }
                }
                2 -> Box(modifier = Modifier.padding(paddingValues)) {
                    SettingsScreen(
                        state = deviceState,
                        isBusy = controlBusy,
                        statusText = controlStatus,
                        logs = lastLogs,
                        onToggleGameMode = { on ->
                            deviceState = deviceState.copy(gameMode = on)
                            scope.launch {
                                controlBusy = true
                                val res = controlClient.setGameMode(settings.deviceMac, deviceState, on)
                                deviceState = res.state
                                controlStatus = res.message
                                controlBusy = false
                            }
                        },
                        onToggleDisableTouch = { on ->
                            deviceState = deviceState.copy(disableTouch = on)
                            scope.launch {
                                controlBusy = true
                                val res = controlClient.setDisableTouch(settings.deviceMac, deviceState, on)
                                deviceState = res.state
                                controlStatus = res.message
                                controlBusy = false
                            }
                        },
                        onClearLogs = { lastLogs = emptyList() }
                    )
                }
            }
        }

        // --- Dialogs ---
        editingBandIndex?.let { idx ->
            EditBandDialog(
                index = idx,
                band = bands[idx],
                onDismiss = { editingBandIndex = null },
                onSave = { updated ->
                    bands = bands.mapIndexed { i, b -> if (i == idx) updated.normalized() else b }
                    editingBandIndex = null
                }
            )
        }

        if (showSaveAsDialog) {
            SavePresetDialog(
                initialName = if (selectedPreset.isBuiltIn) {
                    "${selectedPreset.name} Mod"
                } else {
                    context.getString(R.string.copy_suffix, selectedPreset.name)
                },
                canOverwrite = !selectedPreset.isBuiltIn,
                currentPresetName = selectedPreset.name,
                onDismiss = { showSaveAsDialog = false },
                onOverwrite = {
                    val updated = repo.loadUserPresets().map { p ->
                        if (p.id == selectedPreset.id) {
                            p.copy(masterGainDb = masterGainDb, bands = bands).normalized()
                        } else p
                    }
                    repo.saveUserPresets(updated)
                    allPresets = repo.loadAllPresets()
                    showSaveAsDialog = false
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            context.getString(R.string.preset_updated, selectedPreset.name)
                        )
                    }
                },
                onSaveAsNew = { name ->
                    val newPreset = EqPreset(
                        id = "user_${UUID.randomUUID()}",
                        name = name.trim(),
                        masterGainDb = masterGainDb,
                        bands = bands,
                        isBuiltIn = false
                    ).normalized()
                    val existing = repo.loadUserPresets()
                    repo.saveUserPresets(existing + newPreset)
                    allPresets = repo.loadAllPresets()
                    selectedPresetId = newPreset.id
                    showSaveAsDialog = false
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            context.getString(R.string.preset_saved, newPreset.name)
                        )
                    }
                }
            )
        }

        if (showDeleteDialog && activePreset != null && !activePreset.isBuiltIn) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                containerColor = Color(0xFF111827),
                titleContentColor = Color(0xFFF8FAFC),
                textContentColor = Color(0xFF94A3B8),
                title = { Text(stringResource(R.string.delete_preset_title)) },
                text = {
                    Text(stringResource(R.string.delete_preset_message, activePreset.name))
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val remaining = repo.loadUserPresets().filterNot { it.id == activePreset.id }
                            repo.saveUserPresets(remaining)
                            allPresets = repo.loadAllPresets()
                            selectedPresetId = ""
                            showDeleteDialog = false
                            scope.launch {
                                snackbarHostState.showSnackbar(context.getString(R.string.preset_deleted))
                            }
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFF87171))
                    ) {
                        Text(stringResource(R.string.delete))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            )
        }

        if (showImportDialog) {
            ImportApoDialog(
                context = context,
                onDismiss = { showImportDialog = false },
                onImport = { parsed ->
                    masterGainDb = parsed.masterGainDb
                    bands = parsed.bands
                    showImportDialog = false
                    val msg = buildString {
                        append(
                            context.getString(
                                R.string.imported_bands,
                                parsed.parsedCount,
                                String.format(Locale.US, "%+.1f", parsed.masterGainDb)
                            )
                        )
                        if (parsed.warnings.isNotEmpty()) {
                            append(". ").append(parsed.warnings.first())
                        }
                    }
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            )
        }

        if (showDeviceDialog) {
            DevicePickerDialog(
                currentSettings = settings,
                bondedDevices = if (hasBluetoothPermission) btClient.listBondedDevices() else emptyList(),
                onDismiss = { showDeviceDialog = false },
                onSave = { newSettings ->
                    settings = newSettings
                    repo.saveSettings(newSettings)
                    statusText = context.getString(
                        R.string.selected_device,
                        newSettings.deviceName,
                        newSettings.deviceMac
                    )
                    statusIsError = false
                    showDeviceDialog = false
                }
            )
        }

        if (showLogsDialog) {
            AlertDialog(
                onDismissRequest = { showLogsDialog = false },
                title = { Text(stringResource(R.string.gaia_log_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        lastLogs.forEach { line ->
                            Text(
                                text = line,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showLogsDialog = false }) {
                        Text(stringResource(R.string.close))
                    }
                }
            )
        }
    }
}

@Composable
private fun BandRow(
    index: Int,
    band: EqBand,
    onEditClick: () -> Unit,
    onGainStep: (Double) -> Unit
) {
    val hzUnit = stringResource(R.string.hz_unit)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF111827),
        border = BorderStroke(1.dp, Color(0xFF1E293B)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEditClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Band number
            Text(
                text = String.format(Locale.US, "%02d", index + 1),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                color = Color(0xFF64748B),
                modifier = Modifier.width(22.dp)
            )

            // Interactive Fc | Q pill (fixed width for vertical alignment)
            val fcLabel = if (band.fcHz % 1.0 == 0.0) {
                "${band.fcHz.toInt()} $hzUnit"
            } else {
                String.format(Locale.US, "%.1f %s", band.fcHz, hzUnit)
            }
            val qLabel = String.format(Locale.US, "Q %.2f", band.q)

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF1E293B),
                border = BorderStroke(1.dp, Color(0xFF334155)),
                modifier = Modifier.width(150.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = fcLabel,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = Color(0xFFF8FAFC),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = Color(0xFF475569),
                        modifier = Modifier
                            .padding(horizontal = 6.dp)
                            .size(width = 1.dp, height = 14.dp)
                    ) {}
                    Text(
                        text = qLabel,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = Color(0xFFF8FAFC),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.width(52.dp)
                    )
                }
            }

            // Slot label
            Text(
                text = stringResource(R.string.band_info_slot, index + 1),
                fontSize = 11.sp,
                color = Color(0xFF64748B),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp)
            )

            // Quick Gain steppers
            IconButton(
                modifier = Modifier.size(32.dp),
                onClick = { onGainStep(-0.5) }
            ) {
                Icon(Icons.Default.Remove, contentDescription = "-0.5 dB", tint = Color(0xFF94A3B8))
            }

            val gainColor = when {
                band.gainDb > 0.05 -> Color(0xFF22D3EE)
                band.gainDb < -0.05 -> Color(0xFFF472B6)
                else -> Color(0xFF94A3B8)
            }
            Text(
                text = String.format(Locale.US, "%+.1f", band.gainDb),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = gainColor,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.width(48.dp)
            )

            IconButton(
                modifier = Modifier.size(32.dp),
                onClick = { onGainStep(0.5) }
            ) {
                Icon(Icons.Default.Add, contentDescription = "+0.5 dB", tint = Color(0xFF94A3B8))
            }
        }
    }
}

@Composable
private fun EditBandDialog(
    index: Int,
    band: EqBand,
    onDismiss: () -> Unit,
    onSave: (EqBand) -> Unit
) {
    var fcText by remember {
        mutableStateOf(
            if (band.fcHz % 1.0 == 0.0) band.fcHz.toInt().toString()
            else String.format(Locale.US, "%.1f", band.fcHz)
        )
    }
    var gainText by remember { mutableStateOf(String.format(Locale.US, "%.1f", band.gainDb)) }
    var qText by remember { mutableStateOf(String.format(Locale.US, "%.2f", band.q)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_band_title, index + 1, index + 1)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = fcText,
                    onValueChange = { fcText = it },
                    label = { Text(stringResource(R.string.label_freq)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gainText,
                    onValueChange = { gainText = it },
                    label = { Text(stringResource(R.string.label_gain)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(-1.0, -0.5, -0.1, 0.1, 0.5, 1.0).forEach { step ->
                        OutlinedButton(
                            onClick = {
                                val cur = gainText.replace(',', '.').toDoubleOrNull() ?: band.gainDb
                                val next = (cur + step).coerceIn(-12.0, 12.0)
                                gainText = String.format(Locale.US, "%.1f", next)
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (step > 0) "+$step" else "$step",
                                fontSize = 10.sp
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = qText,
                    onValueChange = { qText = it },
                    label = { Text(stringResource(R.string.label_q)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(-1.0, -0.5, -0.1, 0.1, 0.5, 1.0).forEach { step ->
                        OutlinedButton(
                            onClick = {
                                val cur = qText.replace(',', '.').toDoubleOrNull() ?: band.q
                                val next = (cur + step).coerceIn(0.1, 15.0)
                                qText = String.format(Locale.US, "%.2f", next)
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (step > 0) "+$step" else "$step",
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val fc = fcText.replace(',', '.').toDoubleOrNull() ?: band.fcHz
                    val g = gainText.replace(',', '.').toDoubleOrNull() ?: band.gainDb
                    val q = qText.replace(',', '.').toDoubleOrNull() ?: band.q
                    onSave(EqBand(fc, g, q))
                }
            ) { Text(stringResource(R.string.done)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun SavePresetDialog(
    initialName: String,
    canOverwrite: Boolean,
    currentPresetName: String,
    onDismiss: () -> Unit,
    onOverwrite: () -> Unit,
    onSaveAsNew: (String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.save_preset_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (canOverwrite) {
                    FilledTonalButton(
                        onClick = onOverwrite,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.update_preset_btn, currentPresetName),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    HorizontalDivider(color = Color(0xFF334155))
                    Text(
                        text = stringResource(R.string.or_save_as_new),
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.profile_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.trim().isNotEmpty(),
                onClick = { onSaveAsNew(name) }
            ) {
                Text(
                    if (canOverwrite) stringResource(R.string.save_as_new)
                    else stringResource(R.string.save)
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun ImportApoDialog(
    context: Context,
    onDismiss: () -> Unit,
    onImport: (ApoParser.ParseResult) -> Unit
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_apo_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.import_apo_desc),
                    fontSize = 12.sp,
                    color = Color(0xFF94A3B8)
                )
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                        if (!clip.isNullOrBlank()) text = clip
                    }
                ) {
                    Icon(Icons.Default.ContentPaste, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.paste_clipboard), fontSize = 12.sp)
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = {
                        Text(
                            "Preamp: -2.5 dB\nFilter 1: ON PK Fc 50 Hz Gain 3.0 dB Q 1.0",
                            fontSize = 11.sp
                        )
                    },
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = text.isNotBlank(),
                onClick = {
                    val res = ApoParser.parse(text, context)
                    onImport(res)
                }
            ) { Text(stringResource(R.string.import_btn)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun DevicePickerDialog(
    currentSettings: AppSettings,
    bondedDevices: List<BondedBtDevice>,
    onDismiss: () -> Unit,
    onSave: (AppSettings) -> Unit
) {
    var mac by remember { mutableStateOf(currentSettings.deviceMac) }
    var name by remember { mutableStateOf(currentSettings.deviceName) }
    var channelText by remember { mutableStateOf(currentSettings.rfcommChannel.toString()) }
    var preferDirect by remember { mutableStateOf(currentSettings.preferDirectChannel) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.device_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (bondedDevices.isNotEmpty()) {
                    Text(stringResource(R.string.bonded_devices), fontSize = 12.sp, color = Color(0xFF94A3B8))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        bondedDevices.take(6).forEach { dev ->
                            val isSelected = dev.address.equals(mac, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) Color(0xFF0C4A6E) else Color(0xFF1E293B),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        mac = dev.address
                                        name = dev.name
                                    }
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(dev.name, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text(dev.address, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Color(0xFF94A3B8))
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = Color(0xFF334155))
                }

                OutlinedTextField(
                    value = mac,
                    onValueChange = { mac = it },
                    label = { Text(stringResource(R.string.label_mac)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = channelText,
                    onValueChange = { channelText = it },
                    label = { Text(stringResource(R.string.label_rfcomm_channel)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { preferDirect = !preferDirect }
                ) {
                    Checkbox(checked = preferDirect, onCheckedChange = { preferDirect = it })
                    Text(stringResource(R.string.prefer_direct_rfcomm), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ch = channelText.toIntOrNull()?.coerceIn(1, 30) ?: 11
                    onSave(
                        AppSettings(
                            deviceMac = mac.trim().uppercase(),
                            deviceName = name.ifBlank { "SOUNDPEATS H3" },
                            rfcommChannel = ch,
                            preferDirectChannel = preferDirect
                        )
                    )
                }
            ) { Text(stringResource(R.string.apply)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
