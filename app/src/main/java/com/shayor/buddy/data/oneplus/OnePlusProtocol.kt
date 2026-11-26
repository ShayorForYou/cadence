package com.shayor.buddy.data.oneplus

import java.util.UUID

/*
 * OnePlus Buds 4 control protocol (HeyMelody family), over Bluetooth Classic RFCOMM.
 * Byte layout per the MIT-licensed reverse-engineering notes in
 * github.com/Megalodon-sharky/OP-Buds-4-PC-Controls (docs/protocol.md); this is an independent
 * Kotlin implementation.
 *
 * Frame: AA | len (LEB128 varint) | 00 00 | cmd | type | seq | payloadLen (u16 LE) | payload
 * where len = 7 + payloadLen. No checksum.
 */

enum class NoiseMode(val raw: Int, val title: String, val caption: String) {
    Off(0x0008, "Off", "Natural sound, longest battery."),
    Transparency(0x0100, "Transparency", "Let the world in."),
    Adaptive(0x0800, "Adaptive", "Tunes itself to your surroundings."),
    Cancelling(0x0010, "Noise cancellation", "The world, muted.");

    companion object {
        fun fromRaw(raw: Int): NoiseMode? = when {
            raw and 0x0800 != 0 -> Adaptive
            raw and 0x0100 != 0 -> Transparency
            raw and 0x00F0 != 0 -> Cancelling // 0x10 / 0x20 / 0x40 / 0x80 are cancellation strengths
            raw and 0x0008 != 0 -> Off
            else -> null
        }
    }
}

enum class EqPreset(val id: Int, val title: String) {
    Balanced(0x00, "Balanced"),
    Serenade(0x01, "Serenade"),
    Bass(0x02, "Bass"),
    Custom(0x04, "Custom");

    companion object {
        fun fromId(id: Int): EqPreset? = entries.firstOrNull { it.id == id }
    }
}

data class Level(val percent: Int, val charging: Boolean)

data class BassWave(val min: Int, val max: Int, val level: Int)

enum class Pod(val id: Int) { Left(1), Right(2), Case(3) }

internal class OpFrame(val cmd: Int, val type: Int, val seq: Int, val payload: ByteArray)

internal object OnePlusProtocol {
    val CONTROL_UUID: UUID = UUID.fromString("0000079a-d102-11e1-9b23-00025b00a5a5")

    // Message types.
    const val T_REQUEST = 0x01
    const val T_NOTIFY = 0x02
    const val T_SET = 0x04
    const val T_NOTIFY_ALT = 0x05
    const val T_REPLY = 0x81

    // Getter command ids (type 0x01 → reply 0x81).
    const val C_BATTERY = 0x06
    const val C_WEAR = 0x09
    const val C_ANC = 0x0C
    const val C_MISC = 0x0D
    const val C_EQ = 0x0F
    const val C_BASSWAVE = 0x24

    // Setter command ids (type 0x04).
    const val S_FIND = 0x00
    const val S_ANC = 0x04
    const val S_EQ = 0x06
    const val S_BASSWAVE = 0x1B

    // Push ids.
    const val P_TOPIC = 0x04 // type 0x02, payload[0] = topic
    const val TOPIC_BATTERY = 0x01
    const val TOPIC_WEAR = 0x02
    const val TOPIC_ANC = 0x03
    const val P_EQ = 0x04 // type 0x05
    const val P_BASSWAVE = 0x08 // type 0x05

    const val MISC_BASSWAVE_ON = 0x1D
    private const val MAX_PAYLOAD = 4096

    /** Captured bytes, sent verbatim (including HELLO's trailing 0x12, as the reference does). */
    val HELLO = bytes(0xAA, 0x07, 0x00, 0x00, 0x00, 0x01, 0x23, 0x00, 0x00, 0x12)
    val REGISTER = bytes(0xAA, 0x0C, 0x00, 0x00, 0x00, 0x85, 0x41, 0x05, 0x00, 0x00, 0xB5, 0x50, 0xA0, 0x69)

    fun encode(cmd: Int, type: Int, seq: Int, payload: ByteArray = EMPTY): ByteArray {
        val len = 7 + payload.size
        val varint = varint(len)
        val out = ByteArray(1 + varint.size + len)
        var i = 0
        out[i++] = 0xAA.toByte()
        varint.copyInto(out, i); i += varint.size
        out[i++] = 0; out[i++] = 0
        out[i++] = cmd.toByte()
        out[i++] = type.toByte()
        out[i++] = seq.toByte()
        out[i++] = (payload.size and 0xFF).toByte()
        out[i++] = (payload.size shr 8 and 0xFF).toByte()
        payload.copyInto(out, i)
        return out
    }

    private fun varint(value: Int): ByteArray {
        val out = ArrayList<Byte>(2)
        var v = value
        do {
            var b = v and 0x7F
            v = v ushr 7
            if (v != 0) b = b or 0x80
            out.add(b.toByte())
        } while (v != 0)
        return out.toByteArray()
    }

    fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }
    val EMPTY = ByteArray(0)

    // --- Payload parsers ---

    /** [count] then count × [id][raw]; percent = raw & 0x7F, charging = raw & 0x80. */
    fun parseLevels(body: ByteArray, from: Int): Map<Pod, Level> {
        val count = body.u(from) ?: return emptyMap()
        val out = HashMap<Pod, Level>(3)
        for (k in 0 until count) {
            val id = body.u(from + 1 + k * 2) ?: break
            val raw = body.u(from + 2 + k * 2) ?: break
            val pod = Pod.entries.firstOrNull { it.id == id } ?: continue
            out[pod] = Level((raw and 0x7F).coerceIn(0, 100), raw and 0x80 != 0)
        }
        return out
    }

    /** [count] then count × [id][flags]. */
    fun parseWear(body: ByteArray, from: Int): Map<Pod, Int> {
        val count = body.u(from) ?: return emptyMap()
        val out = HashMap<Pod, Int>(3)
        for (k in 0 until count) {
            val id = body.u(from + 1 + k * 2) ?: break
            val flags = body.u(from + 2 + k * 2) ?: break
            val pod = Pod.entries.firstOrNull { it.id == id } ?: continue
            out[pod] = flags
        }
        return out
    }

    /** [count=1][id=1][lo][hi]. */
    fun parseAnc(body: ByteArray, from: Int): NoiseMode? {
        if ((body.u(from) ?: 0) < 1 || body.u(from + 1) != 0x01) return null
        val lo = body.u(from + 2) ?: return null
        val hi = body.u(from + 3) ?: return null
        return NoiseMode.fromRaw(lo or (hi shl 8))
    }

    /** [min][max][level], signed bytes. */
    fun parseBass(body: ByteArray, from: Int): BassWave? {
        if (body.size < from + 3) return null
        val min = body[from].toInt()
        val max = body[from + 1].toInt()
        if (min >= max) return null
        return BassWave(min, max, body[from + 2].toInt().coerceIn(min, max))
    }

    /** [count] then count × [id][value]. */
    fun parseMisc(body: ByteArray, from: Int): Map<Int, Int> {
        val count = body.u(from) ?: return emptyMap()
        val out = HashMap<Int, Int>(count)
        for (k in 0 until count) {
            val id = body.u(from + 1 + k * 2) ?: break
            val value = body.u(from + 2 + k * 2) ?: break
            out[id] = value
        }
        return out
    }

    private fun ByteArray.u(i: Int): Int? = if (i in indices) this[i].toInt() and 0xFF else null

    /**
     * Incremental frame decoder. Feed raw socket bytes; complete frames are emitted, garbage is
     * skipped by resyncing on the next 0xAA.
     */
    class Decoder {
        private var buf = ByteArray(2048)
        private var size = 0

        fun feed(data: ByteArray, count: Int, onFrame: (OpFrame) -> Unit) {
            if (size + count > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, size + count))
            data.copyInto(buf, size, 0, count)
            size += count

            var start = 0
            while (true) {
                while (start < size && buf[start] != 0xAA.toByte()) start++
                if (start >= size) break

                // Varint length (max 4 bytes).
                var len = 0
                var shift = 0
                var idx = start + 1
                var complete = false
                var malformed = false
                while (idx < size) {
                    val b = buf[idx].toInt() and 0xFF
                    len = len or ((b and 0x7F) shl shift)
                    idx++
                    if (b and 0x80 == 0) { complete = true; break }
                    shift += 7
                    if (shift >= 28) { malformed = true; break }
                }
                if (malformed || (complete && len < 7)) { start++; continue }
                if (!complete) break // need more bytes

                val total = (idx - start) + len
                if (len - 7 > MAX_PAYLOAD) { start++; continue }
                if (start + total > size) break // wait for the rest

                val h = idx // first header byte after the varint
                val plen = (buf[h + 5].toInt() and 0xFF) or ((buf[h + 6].toInt() and 0xFF) shl 8)
                if (plen != len - 7) { start++; continue }

                onFrame(
                    OpFrame(
                        cmd = buf[h + 2].toInt() and 0xFF,
                        type = buf[h + 3].toInt() and 0xFF,
                        seq = buf[h + 4].toInt() and 0xFF,
                        payload = buf.copyOfRange(h + 7, h + 7 + plen),
                    ),
                )
                start += total
            }
            if (start > 0) {
                buf.copyInto(buf, 0, start, size)
                size -= start
            }
        }
    }
}
