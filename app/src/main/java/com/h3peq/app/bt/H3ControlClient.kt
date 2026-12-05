package com.h3peq.app.bt

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import android.content.Context
import com.h3peq.app.R
import com.h3peq.app.model.AncMode
import com.h3peq.app.model.ControlOpResult
import com.h3peq.app.model.H3DeviceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

class H3ControlClient(private val context: Context) {

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        private const val VENDOR_HI: Byte = 0x00
        private const val VENDOR_LO: Byte = 0x0A

        // GET / SET command second bytes (first byte is always 0x03, reply is 0x83)
        private const val CMD_BAT_LEFT: Byte = 0x06
        private const val CMD_BAT_RIGHT: Byte = 0x07
        private const val CMD_BAT_CASE: Byte = 0x23
        private const val CMD_VERSION: Byte = 0x09

        private const val CMD_ANC_GET: Byte = 0x10
        private const val CMD_ANC_SET: Byte = 0x11

        private const val CMD_GAME_GET: Byte = 0x0E
        private const val CMD_GAME_SET: Byte = 0x0F

        private const val CMD_TOUCH_LOCK_GET: Byte = 0x12
        private const val CMD_TOUCH_LOCK_SET: Byte = 0x13

        private const val CMD_LDAC_GET: Byte = 0x38
        private const val CMD_LDAC_SET: Byte = 0x39

        private const val CMD_MULTIPOINT_GET: Byte = 0x14
        private const val CMD_MULTIPOINT_SET: Byte = 0x15

        // Exception in H3 protocol: GET = 0x35, SET = 0x34
        private const val CMD_LE_AUDIO_GET: Byte = 0x35
        private const val CMD_LE_AUDIO_SET: Byte = 0x34
    }

    @SuppressLint("MissingPermission")
    private fun <T> withSocket(mac: String, block: (InputStream, OutputStream) -> T): T {
        val adapter = BluetoothAdapter.getDefaultAdapter()
            ?: error(context.getString(R.string.err_bt_unavailable))
        val device = adapter.getRemoteDevice(mac)
        val socket: BluetoothSocket = device.createRfcommSocketToServiceRecord(SPP_UUID)
        try {
            adapter.cancelDiscovery()
            socket.connect()
            // Обязательная пауза 600 мс после подключения RFCOMM (раздел 7 PROTOCOL.md)
            Thread.sleep(600)
            return block(socket.inputStream, socket.outputStream)
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun buildFrame(cmdLo: Byte, payload: ByteArray = byteArrayOf()): ByteArray {
        val frame = ByteArray(8 + payload.size)
        frame[0] = 0xFF.toByte()
        frame[1] = 0x04
        frame[2] = 0x00
        frame[3] = payload.size.toByte()
        frame[4] = VENDOR_HI
        frame[5] = VENDOR_LO
        frame[6] = 0x03
        frame[7] = cmdLo
        payload.copyInto(frame, destinationOffset = 8)
        return frame
    }

    private fun readReply(
        input: InputStream,
        expectedCmdLo: Byte,
        timeoutMs: Long = 700
    ): ByteArray? {
        val deadline = System.currentTimeMillis() + timeoutMs
        val buf = ByteArray(256)
        val acc = ArrayList<Byte>()

        while (System.currentTimeMillis() < deadline) {
            val avail = input.available()
            if (avail > 0) {
                val n = input.read(buf, 0, minOf(avail, buf.size))
                if (n > 0) {
                    for (i in 0 until n) acc.add(buf[i])
                    val parsed = extractPayload(acc, expectedCmdLo)
                    if (parsed != null) return parsed
                }
            } else {
                Thread.sleep(25)
            }
        }
        return null
    }

    private fun extractPayload(acc: MutableList<Byte>, expectedCmdLo: Byte): ByteArray? {
        var i = 0
        while (i <= acc.size - 8) {
            val sof = acc[i] == 0xFF.toByte()
            val ver = acc[i + 1] == 0x03.toByte() || acc[i + 1] == 0x04.toByte()
            val vHi = acc[i + 4] == VENDOR_HI
            val vLo = acc[i + 5] == VENDOR_LO
            if (sof && ver && vHi && vLo) {
                val len = acc[i + 3].toInt() and 0xFF
                if (i + 8 + len <= acc.size) {
                    val cmdHi = acc[i + 6]
                    val cmdLo = acc[i + 7]
                    val payload = ByteArray(len) { k -> acc[i + 8 + k] }
                    repeat(i + 8 + len) { acc.removeAt(0) }
                    if (cmdHi == 0x83.toByte() && cmdLo == expectedCmdLo) {
                        return payload
                    }
                    i = 0
                    continue
                } else {
                    return null
                }
            }
            i++
        }
        return null
    }

    private fun getScalar(
        input: InputStream,
        output: OutputStream,
        cmdLo: Byte,
        retries: Int = 2
    ): Int? {
        repeat(retries) {
            output.write(buildFrame(cmdLo))
            output.flush()
            val payload = readReply(input, cmdLo)
            if (payload != null && payload.isNotEmpty()) {
                // Скалярные ответы H3: 2 байта big-endian, полезное значение в последнем байте
                return payload.last().toInt() and 0xFF
            }
            Thread.sleep(80)
        }
        return null
    }

    private fun getString(
        input: InputStream,
        output: OutputStream,
        cmdLo: Byte
    ): String {
        output.write(buildFrame(cmdLo))
        output.flush()
        val payload = readReply(input, cmdLo) ?: return ""
        if (payload.size <= 1) return ""
        return payload.copyOfRange(1, payload.size)
            .toString(Charsets.UTF_8)
            .trim('\u0000', ' ')
    }

    // ВАЖНО: SET-команды никогда не повторяем (retry запрещён)
    private fun sendSetOnce(
        output: OutputStream,
        setCmdLo: Byte,
        value: Byte
    ) {
        output.write(buildFrame(setCmdLo, byteArrayOf(value)))
        output.flush()
    }

    suspend fun readState(mac: String, current: H3DeviceState): ControlOpResult =
        withContext(Dispatchers.IO) {
            if (mac.isBlank()) {
                return@withContext ControlOpResult(
                    false,
                    current,
                    context.getString(R.string.err_select_h3_first)
                )
            }
            runCatching {
                withSocket(mac) { input, output ->
                    val batL = getScalar(input, output, CMD_BAT_LEFT)
                    val batR = getScalar(input, output, CMD_BAT_RIGHT)
                    val batC = getScalar(input, output, CMD_BAT_CASE)
                    val anc = getScalar(input, output, CMD_ANC_GET)
                    val game = getScalar(input, output, CMD_GAME_GET)
                    val touch = getScalar(input, output, CMD_TOUCH_LOCK_GET)
                    val ldac = getScalar(input, output, CMD_LDAC_GET)
                    val mp = getScalar(input, output, CMD_MULTIPOINT_GET)
                    val le = getScalar(input, output, CMD_LE_AUDIO_GET)
                    val fw = getString(input, output, CMD_VERSION)

                    val updated = current.copy(
                        batteryLeft = batL ?: current.batteryLeft,
                        batteryRight = batR ?: current.batteryRight,
                        batteryCase = batC ?: current.batteryCase,
                        ancMode = anc?.let { AncMode.fromByte(it) } ?: current.ancMode,
                        gameMode = game?.let { it == 1 } ?: current.gameMode,
                        disableTouch = touch?.let { it == 1 } ?: current.disableTouch,
                        ldac = ldac?.let { it == 1 } ?: current.ldac,
                        multipoint = mp?.let { it == 1 } ?: current.multipoint,
                        leAudio = le?.let { it == 1 } ?: current.leAudio,
                        firmware = fw.ifBlank { current.firmware }
                    )
                    ControlOpResult(true, updated, context.getString(R.string.status_state_updated))
                }
            }.getOrElse { e ->
                ControlOpResult(
                    false,
                    current,
                    context.getString(R.string.err_spp_format, e.message ?: "")
                )
            }
        }

    suspend fun setAncMode(mac: String, current: H3DeviceState, mode: AncMode): ControlOpResult =
        applySingle(mac, current, CMD_ANC_SET, CMD_ANC_GET, mode.code) { st, v ->
            st.copy(ancMode = AncMode.fromByte(v))
        }

    suspend fun setGameMode(mac: String, current: H3DeviceState, enabled: Boolean): ControlOpResult =
        applySingle(mac, current, CMD_GAME_SET, CMD_GAME_GET, if (enabled) 1 else 0) { st, v ->
            st.copy(gameMode = v == 1)
        }

    suspend fun setDisableTouch(mac: String, current: H3DeviceState, enabled: Boolean): ControlOpResult =
        applySingle(mac, current, CMD_TOUCH_LOCK_SET, CMD_TOUCH_LOCK_GET, if (enabled) 1 else 0) { st, v ->
            st.copy(disableTouch = v == 1)
        }

    suspend fun setLeAudio(mac: String, current: H3DeviceState, enabled: Boolean): ControlOpResult =
        applySingle(mac, current, CMD_LE_AUDIO_SET, CMD_LE_AUDIO_GET, if (enabled) 1 else 0) { st, v ->
            st.copy(leAudio = v == 1)
        }

    // LDAC и Multipoint взаимоисключающие — перечитываем оба после записи
    suspend fun setLdac(mac: String, current: H3DeviceState, enabled: Boolean): ControlOpResult =
        applyCodecPair(mac, current, CMD_LDAC_SET, if (enabled) 1 else 0)

    suspend fun setMultipoint(mac: String, current: H3DeviceState, enabled: Boolean): ControlOpResult =
        applyCodecPair(mac, current, CMD_MULTIPOINT_SET, if (enabled) 1 else 0)

    private fun drainInput(input: InputStream) {
        val buf = ByteArray(256)
        while (input.available() > 0) {
            input.read(buf, 0, minOf(input.available(), buf.size))
        }
    }

    private suspend fun applySingle(
        mac: String,
        current: H3DeviceState,
        setCmd: Byte,
        getCmd: Byte,
        value: Byte,
        updater: (H3DeviceState, Int) -> H3DeviceState
    ): ControlOpResult = withContext(Dispatchers.IO) {
        if (mac.isBlank()) {
            return@withContext ControlOpResult(
                false,
                current,
                context.getString(R.string.err_select_h3_first)
            )
        }
        runCatching {
            withSocket(mac) { input, output ->
                sendSetOnce(output, setCmd, value)
                Thread.sleep(700)
                drainInput(input)
                val readBack = getScalar(input, output, getCmd, retries = 1)
                val nextState = if (readBack != null) {
                    val candidate = updater(current, readBack)
                    if (candidate != current) current else candidate
                } else {
                    current
                }
                ControlOpResult(
                    true,
                    nextState,
                    context.getString(R.string.status_applied_readback, readBack.toString())
                )
            }
        }.getOrElse { e ->
            ControlOpResult(
                false,
                current,
                context.getString(R.string.err_spp_format, e.message ?: "")
            )
        }
    }

    private suspend fun applyCodecPair(
        mac: String,
        current: H3DeviceState,
        setCmd: Byte,
        value: Byte
    ): ControlOpResult = withContext(Dispatchers.IO) {
        if (mac.isBlank()) {
            return@withContext ControlOpResult(
                false,
                current,
                context.getString(R.string.err_select_h3_first)
            )
        }
        runCatching {
            withSocket(mac) { input, output ->
                sendSetOnce(output, setCmd, value)
                Thread.sleep(800)
                drainInput(input)
                val ldac = getScalar(input, output, CMD_LDAC_GET)
                val mp = getScalar(input, output, CMD_MULTIPOINT_GET)
                val updated = current.copy(
                    ldac = ldac?.let { it == 1 } ?: current.ldac,
                    multipoint = mp?.let { it == 1 } ?: current.multipoint
                )
                ControlOpResult(true, updated, context.getString(R.string.status_applied))
            }
        }.getOrElse { e ->
            ControlOpResult(
                false,
                current,
                context.getString(R.string.err_spp_format, e.message ?: "")
            )
        }
    }
}
