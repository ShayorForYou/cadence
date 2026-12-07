package com.shayor.cadence.data.oneplus

import com.shayor.cadence.data.oneplus.OnePlusProtocol.bytes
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

    // Replies captured from a Buds 4 while HeyMelody changed the hold gesture's mode set.
    @Test fun decodesNoiseCycleFromRealReplies() {
        assertEquals(setOf(NoiseMode.Transparency, NoiseMode.Off), OnePlusProtocol.parseNoiseCycle(bytes(0x00, 0x02, 0x01, 0x05, 0x00), 1))
        assertEquals(setOf(NoiseMode.Cancelling, NoiseMode.Transparency, NoiseMode.Off), OnePlusProtocol.parseNoiseCycle(bytes(0x00, 0x02, 0x01, 0x07, 0x00), 1))
        assertEquals(NoiseMode.entries.toSet(), OnePlusProtocol.parseNoiseCycle(bytes(0x00, 0x02, 0x01, 0x07, 0x08), 1))
        assertEquals(setOf(NoiseMode.Cancelling, NoiseMode.Transparency, NoiseMode.Adaptive), OnePlusProtocol.parseNoiseCycle(bytes(0x00, 0x02, 0x01, 0x06, 0x08), 1))
    }

    @Test fun currentModeAndCycleRepliesDontMix() {
        assertNull(OnePlusProtocol.parseAnc(bytes(0x00, 0x02, 0x01, 0x05, 0x00), 1))
        assertNull(OnePlusProtocol.parseNoiseCycle(bytes(0x00, 0x01, 0x01, 0x08, 0x00), 1))
        assertEquals(NoiseMode.Off, OnePlusProtocol.parseAnc(bytes(0x00, 0x01, 0x01, 0x08, 0x00), 1))
    }

    @Test fun encodesNoiseCycleMinimally() {
        assertArrayEquals(bytes(0x02, 0x01, 0x05), OnePlusProtocol.noiseCyclePayload(setOf(NoiseMode.Transparency, NoiseMode.Off)))
        assertArrayEquals(bytes(0x02, 0x01, 0x07, 0x08), OnePlusProtocol.noiseCyclePayload(NoiseMode.entries.toSet()))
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

    @Test fun decodesTouchTable() {
        // [status][count] then [side][context][gesture][action] records.
        val reply = bytes(0x00, 0x03, 0x01, 0x01, 0x02, 0x05, 0x02, 0x01, 0x02, 0x06, 0x02, 0x06, 0x02, 0x1D)
        val table = OnePlusProtocol.parseTouch(reply, 1)
        assertEquals(3, table.size)
        val state = OnePlusState(touch = table)
        assertEquals(TouchAction.Previous, state.action(Pod.Left, Gesture.DoubleTap))
        assertEquals(TouchAction.Next, state.action(Pod.Right, Gesture.DoubleTap))
        // Context 0x06 (on a call) maps to the call gestures, never to the music ones.
        assertEquals(listOf(Gesture.DoubleTap), state.gestures(Pod.Left))
        assertEquals(listOf(Gesture.DoubleTap, Gesture.CallDoubleTap), state.gestures(Pod.Right))
        assertEquals(TouchAction.AnswerEnd, state.action(Pod.Right, Gesture.CallDoubleTap))
    }

    @Test fun encodesGestureAndSwitchWrites() {
        // Touch set 0x0401: [count][side][context][gesture][action].
        val touch = OnePlusProtocol.encode(OnePlusProtocol.S_TOUCH, OnePlusProtocol.T_SET, 0x31, bytes(0x01, 0x02, 0x01, 0x02, 0x05))
        assertArrayEquals(bytes(0xAA, 0x0C, 0x00, 0x00, 0x01, 0x04, 0x31, 0x05, 0x00, 0x01, 0x02, 0x01, 0x02, 0x05), touch)
        // Feature switch 0x0403: [featureId][0|1].
        val sw = OnePlusProtocol.encode(OnePlusProtocol.S_SWITCH, OnePlusProtocol.T_SET, 0x32, bytes(Feature.GameMode.id, 1))
        assertArrayEquals(bytes(0xAA, 0x09, 0x00, 0x00, 0x03, 0x04, 0x32, 0x02, 0x00, 0x06, 0x01), sw)
    }

    @Test fun decodesFirmwareString() {
        val reply = bytes(0x00, 0x04) + "1,2,138,2,2,138,3,1,01,3,2,105".toByteArray()
        assertEquals("138", OnePlusProtocol.parseFirmware(reply, 1))
        val mixed = bytes(0x00, 0x04) + "1,2,138,2,2,137".toByteArray()
        assertEquals("138 / 137", OnePlusProtocol.parseFirmware(mixed, 1))
    }

    @Test fun decodesRealCustomEqReply() {
        // Captured from a real OnePlus Buds 4: two HeyMelody profiles, ids 4 and 5.
        val hex = "000200fa060407437573746f6d31063e0002fa00fae80301a00ffe401f06803e0600fa060507437573746f6d31063e0000fa0000e80300a00f00401f00803e00"
        val body = ByteArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
        val list = OnePlusProtocol.parseCustomEqs(body, 1)
        assertEquals(2, list.size)
        assertEquals(CustomEq(4, "Custom1", -6, 6, false, CustomEq.DEFAULT_FREQS, listOf(2, -6, 1, -2, 6, 6)), list[0])
        assertEquals(5, list[1].id)
        // The setter carries the same record with the action in place of the active flag.
        val payload = OnePlusProtocol.customEqPayload(OnePlusProtocol.EQ_APPLY, list[0])
        val expected = body.copyOfRange(2, 2 + payload.size).also { it[0] = OnePlusProtocol.EQ_APPLY.toByte() }
        assertArrayEquals(expected, payload)
        // Delete is the same record with action 3.
        assertEquals(3, OnePlusProtocol.customEqPayload(OnePlusProtocol.EQ_DELETE, list[1])[0].toInt())
    }

    @Test fun mapsReportedEqIds() {
        assertEquals(EqPreset.Balanced, EqPreset.fromReported(0))
        assertEquals(EqPreset.Bass, EqPreset.fromReported(2))
        // Saved custom profiles report their own ids; a real pair reported 5 for its second one.
        assertEquals(EqPreset.Custom, EqPreset.fromReported(4))
        assertEquals(EqPreset.Custom, EqPreset.fromReported(5))
    }

    @Test fun readsPushSubscriptionReplies() {
        // Captured from a real OnePlus Buds 4.
        fun hex(h: String) = ByteArray(h.length / 2) { h.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
        assertEquals(listOf(1, 2, 3, 4, 8, 11, 241, 242, 243), OnePlusProtocol.parseEventIds(hex("000901020304080bf1f2f3"), 1))
        assertEquals(listOf(1, 2, 3, 4, 8, 11, 241, 242), OnePlusProtocol.parseRegistered(hex("0109010002000300040008000b00f100f200f302")))
    }

    @Test fun resyncsAfterGarbage() {
        val reply = bytes(0xAA, 0x08, 0x00, 0x00, 0x0F, 0x81, 0x31, 0x01, 0x00, 0x00)
        val frames = decodeAll(bytes(0x12, 0x00, 0xAA, 0x01) + reply)
        assertEquals(1, frames.size)
        assertEquals(0x0F, frames[0].cmd)
    }

    @Test fun parsesConnectedDevices() {
        // Layout of a Buds 4 reply to 0x12 (status stripped): a Mac, then the phone this link runs over.
        val mac = "MacBook Air".toByteArray()
        val phone = "Phone".toByteArray()
        val body = bytes(0x00, 0x02, 0x07, 0x42, 0x6c, 0x84, 0x58, 0x9c, 0x18, 0x02, 0x00, mac.size) + mac +
            bytes(0x27, 0x88, 0x49, 0x06, 0x83, 0x9c, 0x09, 0x02, 0x01, phone.size) + phone
        val list = OnePlusProtocol.parseDevices(body, 1)!!
        assertEquals(2, list.size)
        assertEquals(BudsLink("9C:58:84:6C:42:07", "MacBook Air", 0x18, here = false), list[0])
        assertEquals(BudsLink("9C:83:06:49:88:27", "Phone", 0x09, here = true), list[1])
        assertEquals(true, list[0].computer)
        assertEquals(true, list[0].connected)
        assertEquals(false, list[1].computer)
    }

    @Test fun rememberedDeviceIsNotConnected() {
        // The same Mac after it disconnected: state byte 00, still listed.
        val mac = "MacBook Air".toByteArray()
        val body = bytes(0x01, 0x07, 0x42, 0x6c, 0x84, 0x58, 0x9c, 0x18, 0x00, 0x00, mac.size) + mac
        assertEquals(listOf(BudsLink("9C:58:84:6C:42:07", "MacBook Air", 0x18, here = false, connected = false)), OnePlusProtocol.parseDevices(body, 0))
    }

    @Test fun truncatedDeviceListKeepsWholeEntries() {
        val body = bytes(0x02, 0x27, 0x88, 0x49, 0x06, 0x83, 0x9c, 0x09, 0x02, 0x01, 0x02, 0x41, 0x42, 0x01, 0x02)
        assertEquals(listOf(BudsLink("9C:83:06:49:88:27", "AB", 0x09, here = true)), OnePlusProtocol.parseDevices(body, 0))
    }

    // Wear flags as seen on a Buds 4: 04 in the open case, 05 out, 07 in an ear, 00 lid shut on it.

    @Test fun bothOutChimeAndCanFallBackOnTheTone() {
        val wear = mapOf(Pod.Left to 0x05, Pod.Right to 0x05)
        assertEquals(RingWay.Chime, ringWay(wear, Pod.Left))
        assertEquals(RingWay.Chime, ringWay(wear, Pod.Right))
        assertEquals(true, toneAimable(wear))
        assertEquals(false, toneAimable(mapOf(Pod.Left to 0x04, Pod.Right to 0x05)))
        assertEquals(false, toneAimable(mapOf(Pod.Left to 0x00, Pod.Right to 0x05)))
    }

    @Test fun aWornBudCanStillBeRung() {
        val wear = mapOf(Pod.Left to 0x04, Pod.Right to 0x07)
        assertEquals(RingWay.InCase, ringWay(wear, Pod.Left))
        assertEquals(RingWay.Chime, ringWay(wear, Pod.Right))
        assertEquals(true, anyInEar(wear))
        assertEquals(false, anyInEar(mapOf(Pod.Left to 0x05, Pod.Right to 0x05)))
    }

    @Test fun oneInTheOpenCaseChimesTheOtherAndWaitsItself() {
        val wear = mapOf(Pod.Left to 0x04, Pod.Right to 0x05)
        assertEquals(RingWay.InCase, ringWay(wear, Pod.Left))
        assertEquals(RingWay.Chime, ringWay(wear, Pod.Right))
    }

    @Test fun lidShutChimesTheOneOutside() {
        val wear = mapOf(Pod.Left to 0x00, Pod.Right to 0x05)
        assertEquals(RingWay.Away, ringWay(wear, Pod.Left))
        assertEquals(RingWay.Chime, ringWay(wear, Pod.Right))
    }

    @Test fun bothInTheOpenCaseWait() {
        val wear = mapOf(Pod.Left to 0x04, Pod.Right to 0x04)
        assertEquals(RingWay.InCase, ringWay(wear, Pod.Left))
        assertEquals(RingWay.InCase, ringWay(wear, Pod.Right))
    }

    @Test fun nothingReadYetStillOffersTheTone() {
        assertEquals(RingWay.Tone, ringWay(emptyMap(), Pod.Left))
    }

    @Test fun caseStateFollowsTheBuds() {
        assertEquals("Open", caseState(mapOf(Pod.Left to 0x04, Pod.Right to 0x05), emptySet()))
        assertEquals("Open", caseState(mapOf(Pod.Left to 0x04, Pod.Right to 0x07), emptySet()))
        assertEquals("Closed", caseState(mapOf(Pod.Left to 0x00, Pod.Right to 0x05), setOf(Pod.Left)))
        assertEquals("Empty", caseState(mapOf(Pod.Left to 0x05, Pod.Right to 0x07), emptySet()))
        // A bud that isn't reporting, with no sign it was just in the case: can't tell.
        assertNull(caseState(mapOf(Pod.Left to 0x00, Pod.Right to 0x05), emptySet()))
        assertNull(caseState(emptyMap(), emptySet()))
    }
}
