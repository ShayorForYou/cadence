package com.shayor.buddy.data.oneplus

import com.shayor.buddy.data.oneplus.OnePlusProtocol.bytes
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Byte sequences are the documented captures from the Buds 4 protocol notes. */
class OnePlusProtocolTest {

    private fun decodeAll(vararg chunks: ByteArray): List<OpFrame> {
        val out = mutableListOf<OpFrame>()
        val decoder = OnePlusProtocol.Decoder()
        chunks.forEach { decoder.feed(it, it.size) { f -> out += f } }
        return out
    }

    @Test fun encodesAncSet() {
        val frame = OnePlusProtocol.encode(0x04, 0x04, 0x33, bytes(0x01, 0x01, 0x10, 0x00))
        assertArrayEquals(bytes(0xAA, 0x0B, 0x00, 0x00, 0x04, 0x04, 0x33, 0x04, 0x00, 0x01, 0x01, 0x10, 0x00), frame)
    }

    @Test fun encodesEqFindAndBassWave() {
        assertArrayEquals(
            bytes(0xAA, 0x08, 0x00, 0x00, 0x06, 0x04, 0x40, 0x01, 0x00, 0x02),
            OnePlusProtocol.encode(0x06, 0x04, 0x40, bytes(0x02)),
        )
        assertArrayEquals(
            bytes(0xAA, 0x09, 0x00, 0x00, 0x00, 0x04, 0x41, 0x02, 0x00, 0x01, 0x01),
            OnePlusProtocol.encode(0x00, 0x04, 0x41, bytes(0x01, 0x01)),
        )
        assertArrayEquals(
            bytes(0xAA, 0x0A, 0x00, 0x00, 0x1B, 0x04, 0x42, 0x03, 0x00, 0xFB, 0x05, 0x04),
            OnePlusProtocol.encode(0x1B, 0x04, 0x42, bytes(-5, 5, 4)),
        )
    }

    @Test fun decodesBatteryReply() {
        val frames = decodeAll(bytes(0xAA, 0x0D, 0x00, 0x00, 0x06, 0x81, 0x30, 0x06, 0x00, 0x00, 0x02, 0x01, 0x5A, 0x02, 0x5A))
        assertEquals(1, frames.size)
        val levels = OnePlusProtocol.parseLevels(frames[0].payload, 1)
        assertEquals(Level(90, false), levels[Pod.Left])
        assertEquals(Level(90, false), levels[Pod.Right])
        assertNull(levels[Pod.Case])
    }

    @Test fun chargingBitIsSeparatedFromPercent() {
        val levels = OnePlusProtocol.parseLevels(bytes(0x01, 0x03, 0x80 or 55), 0)
        assertEquals(Level(55, true), levels[Pod.Case])
    }

    @Test fun decodesAncReadbackAndModes() {
        assertEquals(NoiseMode.Transparency, OnePlusProtocol.parseAnc(bytes(0x00, 0x01, 0x01, 0x00, 0x01), 1))
        assertEquals(NoiseMode.Adaptive, NoiseMode.fromRaw(0x0800))
        assertEquals(NoiseMode.Cancelling, NoiseMode.fromRaw(0x0040))
        assertEquals(NoiseMode.Off, NoiseMode.fromRaw(0x0008))
    }

    @Test fun decodesSignedBassWave() {
        assertEquals(BassWave(-5, 5, 5), OnePlusProtocol.parseBass(bytes(0x00, 0xFB, 0x05, 0x05), 1))
    }

    @Test fun handlesVarintLengthAndSplitReads() {
        // 0x011F-style reply: 299-byte payload → len 306 → varint b2 02.
        val payload = ByteArray(299) { 0x11 }
        val big = OnePlusProtocol.encode(0x1F, 0x81, 0x05, payload)
        assertEquals(0xB2.toByte(), big[1]); assertEquals(0x02.toByte(), big[2])
        val push = bytes(0xAA, 0x0D, 0x00, 0x00, 0x04, 0x02, 0xFF, 0x06, 0x00, 0x01, 0x02, 0x01, 0x5A, 0x02, 0x5A)
        val joined = big + push
        // Deliver in awkward chunks, including one that splits the varint.
        val frames = decodeAll(joined.copyOfRange(0, 2), joined.copyOfRange(2, 200), joined.copyOfRange(200, joined.size))
        assertEquals(2, frames.size)
        assertEquals(299, frames[0].payload.size)
        assertEquals(0x02, frames[1].type)
        assertEquals(0x04, frames[1].cmd)
    }

    @Test fun resyncsAfterGarbage() {
        val reply = bytes(0xAA, 0x08, 0x00, 0x00, 0x0F, 0x81, 0x31, 0x01, 0x00, 0x00)
        val frames = decodeAll(bytes(0x12, 0x00, 0xAA, 0x01) + reply)
        assertEquals(1, frames.size)
        assertEquals(0x0F, frames[0].cmd)
    }
}
