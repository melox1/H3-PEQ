package com.h3peq.app.protocol

import com.h3peq.app.model.EqBand
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Verified SoundPEATS H3 (QCC3091) GAIA v4 protocol over RFCOMM.
 *
 * Host -> Device header: FF 04 00 <len> <vid_hi> <vid_lo> <cmd_hi> <cmd_lo> <payload>
 * Device -> Host header: FF 03 <flags> <len> <vid_hi> <vid_lo> <cmd_hi> <cmd_lo> <payload>
 */
object GaiaV4Protocol {
    const val SOF: Byte = 0xFF.toByte()
    const val VERSION_TX: Byte = 0x04
    const val VERSION_RX: Byte = 0x03

    const val VENDOR_SYS: Int = 0x000A
    const val VENDOR_EQ: Int = 0x001D

    const val CMD_ANC_GET: Int = 0x0310
    const val CMD_APPLY_EQ_V1: Int = 0x0E01

    const val FIRST_BAND_SLOT: Int = 0xA1

    fun buildPacket(vendorId: Int, cmdId: Int, payload: ByteArray = ByteArray(0)): ByteArray {
        val buf = ByteBuffer.allocate(8 + payload.size).order(ByteOrder.BIG_ENDIAN)
        buf.put(SOF)
        buf.put(VERSION_TX)
        buf.put(0x00)
        buf.put((payload.size and 0xFF).toByte())
        buf.putShort(vendorId.toShort())
        buf.putShort(cmdId.toShort())
        buf.put(payload)
        return buf.array()
    }

    fun encodeBandPayload(bandIndex: Int, masterGainDb: Double, band: EqBand): ByteArray {
        require(bandIndex in 0..9) { "Band index must be 0..9" }
        val slot = (FIRST_BAND_SLOT + bandIndex).toByte()
        val mg = (masterGainDb.coerceIn(-12.0, 12.0) * 60.0).roundToInt().toShort()
        val fc = (band.fcHz.coerceIn(20.0, 20000.0) * 3.0).roundToInt().coerceIn(0, 65535)
        val g = (band.gainDb.coerceIn(-12.0, 12.0) * 60.0).roundToInt().toShort()
        val q = (band.q.coerceIn(0.1, 15.9) * 4096.0).toInt().coerceIn(1, 65535)

        val buf = ByteBuffer.allocate(9).order(ByteOrder.BIG_ENDIAN)
        buf.put(slot)
        buf.putShort(mg)
        buf.putShort(fc.toShort())
        buf.putShort(g)
        buf.putShort(q.toShort())
        return buf.array()
    }

    fun buildEqBandPacket(bandIndex: Int, masterGainDb: Double, band: EqBand): ByteArray {
        val payload = encodeBandPayload(bandIndex, masterGainDb, band)
        return buildPacket(VENDOR_EQ, CMD_APPLY_EQ_V1, payload)
    }

    fun buildAncProbePacket(): ByteArray = buildPacket(VENDOR_SYS, CMD_ANC_GET)

    data class GaiaFrame(
        val version: Int,
        val flags: Int,
        val vendorId: Int,
        val cmdId: Int,
        val payload: ByteArray
    ) {
        val statusByte: Int? get() = payload.firstOrNull()?.let { it.toInt() and 0xFF }
        val isSuccessAck: Boolean get() = (cmdId and 0x8000) != 0 && statusByte == 0x00
    }

    fun parseFrame(raw: ByteArray): GaiaFrame? {
        if (raw.size < 8) return null
        // Find SOF 0xFF followed by 0x03 or 0x04
        var offset = -1
        for (i in 0..(raw.size - 8)) {
            if (raw[i] == SOF && (raw[i + 1] == VERSION_RX || raw[i + 1] == VERSION_TX)) {
                offset = i
                break
            }
        }
        if (offset < 0) return null
        val version = raw[offset + 1].toInt() and 0xFF
        val flags = raw[offset + 2].toInt() and 0xFF
        val len = raw[offset + 3].toInt() and 0xFF
        if (offset + 8 + len > raw.size) return null

        val vid = ((raw[offset + 4].toInt() and 0xFF) shl 8) or (raw[offset + 5].toInt() and 0xFF)
        val cmd = ((raw[offset + 6].toInt() and 0xFF) shl 8) or (raw[offset + 7].toInt() and 0xFF)
        val payload = raw.copyOfRange(offset + 8, offset + 8 + len)
        return GaiaFrame(version, flags, vid, cmd, payload)
    }

    fun toHex(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02x".format(it.toInt() and 0xFF) }
}
