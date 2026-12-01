package com.h3peq.app

import com.h3peq.app.dsp.BiquadMath
import com.h3peq.app.model.BuiltInPresets
import com.h3peq.app.model.EqBand
import com.h3peq.app.protocol.ApoParser
import com.h3peq.app.protocol.GaiaV4Protocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class H3ProtocolTest {

    @Test
    fun matchesVerifiedBtsnoopPacketBitForBit() {
        // Exact packet captured from btsnoop_hci:
        // ff 04 00 09 00 1d 0e 01 a1 ff 88 00 96 00 00 08 00
        val pkt = GaiaV4Protocol.buildEqBandPacket(
            bandIndex = 0,
            masterGainDb = -2.0,
            band = EqBand(fcHz = 50.0, gainDb = 0.0, q = 0.5)
        )
        assertEquals(
            "ff 04 00 09 00 1d 0e 01 a1 ff 88 00 96 00 00 08 00",
            GaiaV4Protocol.toHex(pkt)
        )
    }

    @Test
    fun encodesCustomDfBandsAccurately() {
        // Фиксированные эталонные значения: 14100 Hz (-8.0 dB, Q 1.0, MG -2.5 dB -> ff6a)
        val band10 = GaiaV4Protocol.encodeBandPayload(
            bandIndex = 9,
            masterGainDb = -2.5,
            band = EqBand(fcHz = 14100.0, gainDb = -8.0, q = 1.0)
        )
        assertEquals("aa ff 6a a5 3c fe 20 10 00", GaiaV4Protocol.toHex(band10))
    }

    @Test
    fun parsesDeviceAckFrame() {
        val rx = byteArrayOf(
            0xFF.toByte(), 0x03, 0x00, 0x02, 0x00, 0x0A,
            0x83.toByte(), 0x10, 0x00, 0x00
        )
        val frame = GaiaV4Protocol.parseFrame(rx)
        assertNotNull(frame)
        assertTrue(frame!!.isSuccessAck)
        assertEquals(0x000A, frame.vendorId)
        assertEquals(0x8310, frame.cmdId)
    }

    @Test
    fun parsesAndExportsEqualizerApoRoundTrip() {
        val preset = BuiltInPresets.tiltedDfCustom
        val exported = ApoParser.export(preset)
        val parsed = ApoParser.parse(exported)
        assertEquals(preset.masterGainDb, parsed.masterGainDb, 0.01)
        assertEquals(preset.bands.size, parsed.parsedCount)
        assertEquals(preset.bands[9].fcHz, parsed.bands[9].fcHz, 0.1)
        assertEquals(preset.bands[9].gainDb, parsed.bands[9].gainDb, 0.01)
    }

    @Test
    fun biquadMathCalculatesPeakBoost() {
        val boost = BiquadMath.maxBoostDb(BuiltInPresets.tiltedDfCustom.bands)
        assertTrue("Expected positive boost > 2 dB, got $boost", boost > 2.0)
        val recMg = BiquadMath.recommendedMasterGainDb(BuiltInPresets.tiltedDfCustom.bands)
        assertTrue("Expected negative recommended preamp, got $recMg", recMg < -2.0)
    }
}
