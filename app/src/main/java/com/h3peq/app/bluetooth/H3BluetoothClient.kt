package com.h3peq.app.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import com.h3peq.app.model.EqBand
import com.h3peq.app.protocol.GaiaV4Protocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

data class BondedBtDevice(
    val name: String,
    val address: String
)

sealed class BtActionResult {
    data class Success(val summary: String, val transportUsed: String, val details: List<String> = emptyList()) : BtActionResult()
    data class Failure(val error: String, val details: List<String> = emptyList()) : BtActionResult()
}

class H3BluetoothClient(private val context: Context) {

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        private val GAIA_UUID: UUID = UUID.fromString("00001107-D102-11E1-9B23-00025B00A5A5")
    }

    private fun getAdapter(): BluetoothAdapter? {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter
    }

    @SuppressLint("MissingPermission")
    fun listBondedDevices(): List<BondedBtDevice> {
        val adapter = getAdapter() ?: return emptyList()
        return try {
            adapter.bondedDevices.orEmpty()
                .map { BondedBtDevice(name = it.name ?: "Без имени", address = it.address) }
                .sortedWith(
                    compareByDescending<BondedBtDevice> {
                        it.name.contains("H3", ignoreCase = true) ||
                            it.name.contains("SOUNDPEATS", ignoreCase = true)
                    }.thenBy { it.name }
                )
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun probe(
        macAddress: String,
        channel: Int = 11,
        preferDirectChannel: Boolean = false
    ): BtActionResult = withContext(Dispatchers.IO) {
        val adapter = getAdapter()
            ?: return@withContext BtActionResult.Failure("Bluetooth-адаптер недоступен.")
        if (!adapter.isEnabled) {
            return@withContext BtActionResult.Failure("Включите Bluetooth на смартфоне.")
        }

        val device = try {
            adapter.getRemoteDevice(macAddress.trim().uppercase())
        } catch (e: IllegalArgumentException) {
            return@withContext BtActionResult.Failure("Некорректный MAC-адрес: $macAddress")
        }

        val conn = openSocket(adapter, device, channel, preferDirectChannel)
            ?: return@withContext BtActionResult.Failure(
                "Не удалось открыть RFCOMM-канал к $macAddress. Убедитесь, что H3 подключены, а PeatsAudio/OpenPeats закрыты."
            )

        val (socket, transportName) = conn
        try {
            val pkt = GaiaV4Protocol.buildAncProbePacket()
            val out = socket.outputStream
            val input = socket.inputStream
            drainInput(input)
            out.write(pkt)
            out.flush()

            val resp = readAvailableWithTimeout(input, timeoutMs = 1200)
            if (resp.isEmpty()) {
                BtActionResult.Failure("Подключено ($transportName), но наушники не ответили на 0310 (timeout).")
            } else {
                val frame = GaiaV4Protocol.parseFrame(resp)
                val hex = GaiaV4Protocol.toHex(resp)
                if (frame != null && frame.isSuccessAck) {
                    val ancState = frame.payload.getOrNull(1)?.let { it.toInt() and 0xFF }
                    BtActionResult.Success(
                        summary = "Связь OK ($transportName), ANC=0x%02X".format(ancState ?: 0),
                        transportUsed = transportName,
                        details = listOf("RX: $hex")
                    )
                } else {
                    BtActionResult.Success(
                        summary = "Ответ получен ($transportName): $hex",
                        transportUsed = transportName,
                        details = listOf("RX: $hex")
                    )
                }
            }
        } catch (e: IOException) {
            BtActionResult.Failure("Ошибка обмена: ${e.message}")
        } finally {
            try {
                socket.close()
            } catch (_: IOException) {
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun applyEq(
        macAddress: String,
        masterGainDb: Double,
        bands: List<EqBand>,
        channel: Int = 11,
        preferDirectChannel: Boolean = false,
        onProgress: (sent: Int, total: Int) -> Unit = { _, _ -> }
    ): BtActionResult = withContext(Dispatchers.IO) {
        if (bands.size != 10) {
            return@withContext BtActionResult.Failure("Требуется ровно 10 полос (получено ${bands.size}).")
        }
        val adapter = getAdapter()
            ?: return@withContext BtActionResult.Failure("Bluetooth-адаптер недоступен.")
        if (!adapter.isEnabled) {
            return@withContext BtActionResult.Failure("Включите Bluetooth на смартфоне.")
        }

        val device = try {
            adapter.getRemoteDevice(macAddress.trim().uppercase())
        } catch (_: IllegalArgumentException) {
            return@withContext BtActionResult.Failure("Некорректный MAC-адрес: $macAddress")
        }

        val conn = openSocket(adapter, device, channel, preferDirectChannel)
            ?: return@withContext BtActionResult.Failure(
                "Нет RFCOMM-подключения к $macAddress. Проверьте, что H3 подключены и не заняты другим приложением."
            )

        val (socket, transportName) = conn
        val logs = mutableListOf<String>()
        var okCount = 0

        try {
            val out = socket.outputStream
            val input = socket.inputStream
            drainInput(input)

            bands.forEachIndexed { idx, band ->
                val pkt = GaiaV4Protocol.buildEqBandPacket(idx, masterGainDb, band)
                out.write(pkt)
                out.flush()

                val resp = readAvailableWithTimeout(input, timeoutMs = 900)
                val frame = GaiaV4Protocol.parseFrame(resp)
                val isAckOk = frame != null &&
                 frame.vendorId == GaiaV4Protocol.VENDOR_EQ &&
                 (
                     (frame.cmdId == 0x0F81 && (frame.statusByte == 0x01 || frame.statusByte == 0x00)) ||
                         (frame.cmdId == (GaiaV4Protocol.CMD_APPLY_EQ_V1 or 0x8000) && frame.statusByte == 0x00)
                     )

             if (isAckOk) {
                 okCount++
                 logs.add("#${idx + 1} ${band.fcHz.toInt()} Гц -> OK (%04X:%02X)".format(frame.cmdId, frame.statusByte ?: 0))
             } else {
                    val hex = if (resp.isEmpty()) "timeout" else GaiaV4Protocol.toHex(resp)
                    logs.add("#${idx + 1} ${band.fcHz.toInt()} Гц -> RX: $hex")
                }

                onProgress(idx + 1, 10)
                delay(45)
            }

            if (okCount == 10) {
                BtActionResult.Success(
                    summary = "Записано в DSP: 10/10 полос OK ($transportName)",
                    transportUsed = transportName,
                    details = logs
                )
            } else if (okCount > 0) {
                BtActionResult.Failure(
                    error = "Подтверждено только $okCount/10 полос ($transportName). Повторите отправку.",
                    details = logs
                )
            } else {
                BtActionResult.Failure(
                    error = "Пакеты отправлены ($transportName), но DSP не вернул 8E01:00. Попробуйте переключить режим подключения (SPP / прямой канал $channel).",
                    details = logs
                )
            }
        } catch (e: IOException) {
            BtActionResult.Failure("Разрыв соединения на полосе ${okCount + 1}/10: ${e.message}", logs)
        } finally {
            try {
                socket.close()
            } catch (_: IOException) {
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun openSocket(
        adapter: BluetoothAdapter,
        device: BluetoothDevice,
        channel: Int,
        preferDirectChannel: Boolean
    ): Pair<BluetoothSocket, String>? {
        try {
            if (adapter.isDiscovering) adapter.cancelDiscovery()
        } catch (_: SecurityException) {
        }

        val attempts: List<Pair<String, () -> BluetoothSocket?>> = if (preferDirectChannel) {
            listOf(
                "RFCOMM ch.$channel" to { createReflectionSocket(device, channel, secure = true) },
                "RFCOMM insecure ch.$channel" to { createReflectionSocket(device, channel, secure = false) },
                "SPP UUID" to { device.createRfcommSocketToServiceRecord(SPP_UUID) },
                "SPP Insecure" to { device.createInsecureRfcommSocketToServiceRecord(SPP_UUID) },
                "GAIA UUID" to { device.createRfcommSocketToServiceRecord(GAIA_UUID) }
            )
        } else {
            listOf(
                "SPP UUID" to { device.createRfcommSocketToServiceRecord(SPP_UUID) },
                "SPP Insecure" to { device.createInsecureRfcommSocketToServiceRecord(SPP_UUID) },
                "RFCOMM ch.$channel" to { createReflectionSocket(device, channel, secure = true) },
                "RFCOMM insecure ch.$channel" to { createReflectionSocket(device, channel, secure = false) },
                "GAIA UUID" to { device.createRfcommSocketToServiceRecord(GAIA_UUID) }
            )
        }

        for ((label, factory) in attempts) {
            val sock = try {
                factory()
            } catch (_: Exception) {
                null
            } ?: continue

            try {
                sock.connect()
                return sock to label
            } catch (_: Exception) {
                try {
                    sock.close()
                } catch (_: IOException) {
                }
            }
        }
        return null
    }

    private fun createReflectionSocket(
        device: BluetoothDevice,
        channel: Int,
        secure: Boolean
    ): BluetoothSocket? {
        return try {
            val methodName = if (secure) "createRfcommSocket" else "createInsecureRfcommSocket"
            val m = device.javaClass.getMethod(methodName, Int::class.javaPrimitiveType)
            m.invoke(device, channel) as? BluetoothSocket
        } catch (_: Exception) {
            null
        }
    }

    private fun drainInput(input: java.io.InputStream) {
        try {
            val avail = input.available()
            if (avail > 0) {
                val junk = ByteArray(avail)
                input.read(junk)
            }
        } catch (_: IOException) {
        }
    }

    private suspend fun readAvailableWithTimeout(
        input: java.io.InputStream,
        timeoutMs: Long
    ): ByteArray {
        val start = System.currentTimeMillis()
        val buf = ArrayList<Byte>(32)
        val tmp = ByteArray(128)
        var gotFirstByteAt = -1L

        while (System.currentTimeMillis() - start < timeoutMs) {
            val avail = try {
                input.available()
            } catch (_: IOException) {
                0
            }
            if (avail > 0) {
                val n = input.read(tmp, 0, minOf(avail, tmp.size))
                if (n > 0) {
                    if (gotFirstByteAt < 0) gotFirstByteAt = System.currentTimeMillis()
                    for (i in 0 until n) buf.add(tmp[i])
                    val arr = buf.toByteArray()
                    if (GaiaV4Protocol.parseFrame(arr) != null) {
                        return arr
                    }
                }
            } else {
                if (gotFirstByteAt > 0 && System.currentTimeMillis() - gotFirstByteAt > 80) {
                    break
                }
                delay(15)
            }
        }
        return buf.toByteArray()
    }
}
