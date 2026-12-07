package com.shayor.cadence.data.oneplus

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

/**
 * [raw] is the mode's value in the current-mode getter/setter. [cycleBit] is its bit in the
 * noise-switch gesture's mode set, a different numbering (read off a Buds 4 while HeyMelody
 * changed the set one mode at a time).
 */
enum class NoiseMode(val raw: Int, val cycleBit: Int, val title: String, val caption: String) {
    // One set of names, used everywhere (app and notification), each clear on its own.
    Off(0x0008, 0x0001, "ANC off", "Natural sound, longest battery."),
    Transparency(0x0100, 0x0004, "Transparency", "Let the world in."),
    Adaptive(0x0800, 0x0800, "Adaptive", "Noise cancelling that tunes itself to your surroundings."),
    Cancelling(0x0010, 0x0002, "ANC on", "Full noise cancelling. The world, muted.");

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

        /**
         * What the buds report as the active EQ. Saved custom profiles each have their own id
         * (4, 5, …), so anything beyond the three built-in presets means a custom profile.
         */
        fun fromReported(id: Int): EqPreset? = fromId(id) ?: if (id >= 3) Custom else null
    }
}

/**
 * On/off settings stored in the buds' feature table (getter 0x0D, setter 0x03 `[id][0|1]`).
 * Ids follow HeyMelody's feature numbering; only ids the buds report back are shown.
 */
enum class Feature(val id: Int, val title: String, val caption: String) {
    InEarDetection(0x04, "In-ear detection", "Pause when you take an earbud out."),
    GameMode(0x06, "Game mode", "Lower latency for games and video."),
    DualConnection(0x11, "Dual connection", "Stay connected to two devices at once."),
    HighQuality(0x18, "High-quality audio", "LHDC for richer detail. Uses more battery."),
    BassWave(0x1D, "BassWave", "Deeper, fuller low end.");

    companion object {
        fun fromId(id: Int): Feature? = entries.firstOrNull { it.id == id }
    }
}

/**
 * One customisable control: a gesture in a context (0x01 = not on a call, 0x06 = on a call),
 * and the actions HeyMelody offers for it. Ids match the buds' touch table.
 */
enum class Gesture(
    val context: Int,
    val id: Int,
    val title: String,
    val hint: String,
    val actions: List<TouchAction>,
) {
    SingleTap(0x01, 0x01, "Tap", "One tap on the stem", TouchAction.TapActions),
    DoubleTap(0x01, 0x02, "Double-tap", "Two quick taps", TouchAction.TapActions),
    TripleTap(0x01, 0x03, "Triple-tap", "Three quick taps", TouchAction.TapActions),
    Slide(0x01, 0x05, "Slide", "Slide up or down the stem", listOf(TouchAction.Volume, TouchAction.SwitchTrack, TouchAction.None)),
    Hold(0x01, 0x04, "Touch and hold", "Hold for about a second", TouchAction.TapActions),
    CallDoubleTap(0x06, 0x02, "Double-tap", "During a call", listOf(TouchAction.AnswerEnd, TouchAction.None)),
    CallHold(0x06, 0x06, "Long touch and hold", "During a call", listOf(TouchAction.Decline, TouchAction.None));

    val onCall: Boolean get() = context == 0x06
}

/** Actions a gesture can trigger; only ids this hardware is known to store. */
enum class TouchAction(val id: Int, val title: String, val caption: String? = null) {
    PlayPause(0x01, "Play / pause"),
    Next(0x06, "Next track"),
    Previous(0x05, "Previous track"),
    Voice(0x03, "Voice assistant"),
    Noise(0x08, "Switch noise mode", "Cycles between your noise control modes."),
    Volume(0x07, "Volume control", "Slide up to turn it up, down to turn it down."),
    /** HeyMelody's "Switch track" for slides (its function command 10). */
    SwitchTrack(0x0A, "Switch track", "Slide up or down to skip between tracks."),
    AnswerEnd(0x1D, "Answer / end call"),
    Decline(0x1C, "Decline call"),
    None(0x00, "Nothing");

    companion object {
        val TapActions = listOf(PlayPause, Next, Previous, Voice, Noise, None)
        fun fromId(id: Int): TouchAction? = entries.firstOrNull { it.id == id }
    }
}

/** One row of the touch table: `[side][context][gesture][action]`. */
data class TouchBinding(val side: Int, val context: Int, val gesture: Int, val action: Int)

/**
 * A custom EQ profile stored on the buds (getter 0x22, setter 0x18). Gains are signed dB in
 * [min]..[max]; one gain per frequency in Hz.
 */
data class CustomEq(
    val id: Int,
    val name: String,
    val min: Int,
    val max: Int,
    val active: Boolean,
    val freqs: List<Int>,
    val gains: List<Int>,
) {
    companion object {
        val DEFAULT_FREQS = listOf(62, 250, 1000, 4000, 8000, 16000)
        const val DEFAULT_MIN = -6
        const val DEFAULT_MAX = 6
    }
}

data class Level(val percent: Int, val charging: Boolean)

data class BassWave(val min: Int, val max: Int, val level: Int)

enum class Pod(val id: Int) { Left(1), Right(2), Case(3) }

/** Wear flags, as the buds report them: 0x04 present, 0x01 out of the case, 0x02 in an ear. */
fun budInEar(flags: Int?): Boolean = flags != null && flags and 0x04 != 0 && flags and 0x02 != 0
/** In the case with the lid open (present, not out). */
fun budInCase(flags: Int?): Boolean = flags != null && flags and 0x04 != 0 && flags and 0x01 == 0
/** Out of the case and not being worn. */
fun budLoose(flags: Int?): Boolean = flags != null && flags and 0x04 != 0 && flags and 0x01 != 0 && flags and 0x02 == 0

/** How an earbud can be made to sound so it can be found, given where both buds are. */
enum class RingWay {
    /** Cadence's chime, played to that side as ordinary audio: it reaches a bud that's out of the case. */
    Chime,
    /** The earbuds' own find tone: only aimable while both are out; the fallback when audio isn't going to them. */
    Tone,
    /** In the open case: not lost, and nothing can be aimed at it (see [ringWay]). */
    InCase,
    /** This bud isn't reporting at all (lid shut on it, switched off, or gone). */
    Away,
}

/**
 * Checked on a Buds 4. Ordinary audio plays in a bud that's out of the case, on its own side, and
 * a bud in the case stays silent to it; so the chime is the one sound that can always be aimed,
 * and it's used wherever a bud can be rung.
 *
 * The earbuds' own find tone is less dependable: it lands on the bud asked for only while both
 * buds are out of the case and neither is worn. With one in an ear it plays there. With one in the
 * case, the buds choose which of the two sounds, whatever is asked for, and differently from one
 * time to the next (most likely whichever bud is leading the pair, which they don't report). So a
 * bud in the case isn't offered at all, and the tone is kept only as a fallback (see [toneAimable]).
 */
fun ringWay(wear: Map<Pod, Int>, pod: Pod): RingWay {
    val mine = wear[pod]
    return when {
        mine == null -> RingWay.Tone // nothing read yet
        budInCase(mine) -> RingWay.InCase
        mine and 0x04 == 0 -> RingWay.Away
        // Out of the case, worn or not: a worn bud can still be rung, the screen only warns (see [anyInEar]).
        else -> RingWay.Chime
    }
}

/** True while an earbud is being worn: ringing is still allowed, but it would sound in that ear. */
fun anyInEar(wear: Map<Pod, Int>): Boolean = budInEar(wear[Pod.Left]) || budInEar(wear[Pod.Right])

/** True while the buds' own tone would land on the bud asked for: both out, neither worn. */
fun toneAimable(wear: Map<Pod, Int>): Boolean = budLoose(wear[Pod.Left]) && budLoose(wear[Pod.Right])

/** What can be told of the case from the buds: "Open", "Closed", "Empty", or null when it can't be. */
fun caseState(wear: Map<Pod, Int>, shut: Set<Pod>): String? {
    val buds = listOf(Pod.Left, Pod.Right)
    return when {
        buds.any { budInCase(wear[it]) } -> "Open"
        shut.isNotEmpty() -> "Closed"
        buds.all { wear[it]?.let { f -> f and 0x04 != 0 && f and 0x01 != 0 } == true } -> "Empty"
        else -> null
    }
}

/**
 * One device the earbuds know (dual connection connects up to two; recently used ones stay listed
 * after they leave, with [connected] false). [here] is the link this app talks over, i.e. this
 * phone; [kind] is the earbuds' own device-type byte (Buds 4 report 0x09 for a phone, 0x18 for a Mac).
 */
data class BudsLink(val address: String, val name: String, val kind: Int, val here: Boolean, val connected: Boolean = true) {
    val computer: Boolean
        get() = kind == 0x18 || Regex("(?i)mac|book|laptop|\\bpc\\b|windows|desktop|surface|thinkpad|ideapad|zenbook").containsMatchIn(name)
}

internal class OpFrame(val cmd: Int, val type: Int, val seq: Int, val payload: ByteArray)

internal object OnePlusProtocol {
    val CONTROL_UUID: UUID = UUID.fromString("0000079a-d102-11e1-9b23-00025b00a5a5")

    // Message types.
    const val T_REQUEST = 0x01
    const val T_NOTIFY = 0x02
    const val T_SET = 0x04
    const val T_NOTIFY_ALT = 0x05
    const val T_REPLY = 0x81
    /** Acknowledgement of a set (type 0x04 → 0x84): `[status]…`. */
    const val T_SET_ACK = 0x84
    /** Reply to a notification-control request (type 0x02 → 0x82). */
    const val T_NOTIFY_REPLY = 0x82

    // Push subscription (type 0x02), as HeyMelody does on connect: ask which events the buds
    // can push, then register for all of them in one go.
    const val N_CAPABILITIES = 0x00
    const val N_REGISTER_MANY = 0x05

    // Getter command ids (type 0x01 → reply 0x81).
    const val C_FIRMWARE = 0x05
    const val C_BATTERY = 0x06
    const val C_TOUCH = 0x08
    const val C_WEAR = 0x09
    const val C_ANC = 0x0C
    const val C_MISC = 0x0D
    const val C_EQ = 0x0F
    const val C_CUSTOM_EQ = 0x22
    const val C_BASSWAVE = 0x24
    /** Devices the earbuds are connected to; also pushed as topic [TOPIC_DEVICES] when it changes. */
    const val C_DEVICES = 0x12

    // Setter command ids (type 0x04).
    const val S_FIND = 0x00
    const val S_TOUCH = 0x01
    const val S_SWITCH = 0x03
    const val S_CUSTOM_EQ = 0x18
    /**
     * Alert (prompt tone) volume: setter 0x0427 `[level]`, acked `[status][level]`. Buds 4 answer
     * no getter for it (HeyMelody remembers the last level too). Range is HeyMelody's 1..10.
     */
    const val S_PROMPT_VOLUME = 0x27
    const val PROMPT_MIN = 1
    const val PROMPT_MAX = 10

    // Custom EQ setter actions (HeyMelody: 1 add, 2 apply/update, 3 delete).
    const val EQ_ADD = 1
    const val EQ_APPLY = 2
    const val EQ_DELETE = 3
    const val S_ANC = 0x04
    /** Noise getter/setter actions: 1 = the current mode, 2 = the modes a gesture cycles through. */
    const val ANC_CURRENT = 0x01
    const val ANC_CYCLE = 0x02
    const val S_EQ = 0x06
    const val S_BASSWAVE = 0x1B

    // Push ids.
    const val P_TOPIC = 0x04 // type 0x02, payload[0] = topic
    const val TOPIC_BATTERY = 0x01
    const val TOPIC_WEAR = 0x02
    const val TOPIC_ANC = 0x03
    const val TOPIC_DEVICES = 0x06
    /** Game mode changed (seen on Buds 4 right after a 0x0403 write): `[0x05][0|1]`. */
    const val TOPIC_GAME = 0x05
    /** Push topic 15, "public events"; flag bit 0 carries the alert (prompt tone) volume. */
    const val EVENT_PUBLIC = 0x0F
    const val P_MISC = 0x03 // type 0x05
    const val P_EQ = 0x04 // type 0x05
    const val P_BASSWAVE = 0x08 // type 0x05

    const val TOUCH_CONTEXT_MUSIC = 0x01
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

    /** [action=1 current mode][type=1][lo][hi]. */
    fun parseAnc(body: ByteArray, from: Int): NoiseMode? {
        if (body.u(from) != ANC_CURRENT || body.u(from + 1) != 0x01) return null
        val lo = body.u(from + 2) ?: return null
        val hi = body.u(from + 3) ?: return null
        return NoiseMode.fromRaw(lo or (hi shl 8))
    }

    /**
     * The modes "Switch noise mode" cycles through: `[action=2][type=1][mask…]`, the mask little-endian
     * of each mode's [NoiseMode.cycleBit] (HeyMelody's NoiseReductionInfo, action 2). E.g. `05 00` =
     * Transparency + ANC off.
     */
    fun parseNoiseCycle(body: ByteArray, from: Int): Set<NoiseMode>? {
        if (body.u(from) != ANC_CYCLE || body.u(from + 1) != 0x01) return null
        var mask = 0
        for (k in 0 until minOf(4, body.size - from - 2)) mask = mask or ((body.u(from + 2 + k) ?: 0) shl (8 * k))
        return NoiseMode.entries.filter { mask and it.cycleBit != 0 }.toSet()
    }

    /** Setter body for the cycle: `[2][1]` then the mask in as few little-endian bytes as it needs. */
    fun noiseCyclePayload(modes: Set<NoiseMode>): ByteArray {
        val mask = modes.fold(0) { m, mode -> m or mode.cycleBit }
        var n = 4
        while (n > 1 && mask ushr ((n - 1) * 8) and 0xFF == 0) n--
        return ByteArray(2 + n) { i -> if (i == 0) ANC_CYCLE.toByte() else if (i == 1) 1 else (mask ushr ((i - 2) * 8)).toByte() }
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

    /**
     * `[count]` then per profile:
     * `[active][min][max][id][nameLen][name…][bandCount]` + bandCount × `[freqLo][freqHi][gain]`.
     */
    fun parseCustomEqs(body: ByteArray, from: Int): List<CustomEq> {
        val count = body.u(from) ?: return emptyList()
        val out = ArrayList<CustomEq>(count)
        var o = from + 1
        repeat(count) {
            val active = body.u(o) ?: return out
            if (o + 4 >= body.size) return out
            val min = body[o + 1].toInt()
            val max = body[o + 2].toInt()
            val id = body.u(o + 3) ?: return out
            val nameLen = body.u(o + 4) ?: return out
            val nameEnd = o + 5 + nameLen
            if (nameEnd >= body.size) return out
            val name = String(body, o + 5, nameLen, Charsets.UTF_8)
            val bands = body.u(nameEnd) ?: return out
            if (nameEnd + 1 + bands * 3 > body.size) return out
            val freqs = ArrayList<Int>(bands)
            val gains = ArrayList<Int>(bands)
            for (b in 0 until bands) {
                val p = nameEnd + 1 + b * 3
                freqs += (body[p].toInt() and 0xFF) or ((body[p + 1].toInt() and 0xFF) shl 8)
                gains += body[p + 2].toInt()
            }
            out += CustomEq(id, name, min, max, active != 0, freqs, gains)
            o = nameEnd + 1 + bands * 3
        }
        return out
    }

    /** Setter body: the profile record with the action in place of the active flag. */
    fun customEqPayload(action: Int, eq: CustomEq): ByteArray {
        val name = eq.name.toByteArray(Charsets.UTF_8).let { if (it.size > 32) it.copyOf(32) else it }
        val out = ArrayList<Byte>(8 + name.size + eq.freqs.size * 3)
        out += action.toByte(); out += eq.min.toByte(); out += eq.max.toByte(); out += eq.id.toByte()
        out += name.size.toByte(); name.forEach { out += it }
        out += eq.freqs.size.toByte()
        eq.freqs.forEachIndexed { i, f ->
            out += (f and 0xFF).toByte(); out += (f shr 8 and 0xFF).toByte()
            out += eq.gains.getOrElse(i) { 0 }.coerceIn(eq.min, eq.max).toByte()
        }
        return out.toByteArray()
    }

    /** Public event push `[0x0F][flagsLo][flagsHi][value…]`: the alert volume when flag bit 0 is set. */
    fun parseAlertVolume(body: ByteArray): Int? {
        if (body.size < 4 || body.u(0) != EVENT_PUBLIC) return null
        val flags = (body.u(1) ?: 0) or ((body.u(2) ?: 0) shl 8)
        return if (flags and 0x01 != 0) body.u(3) else null
    }

    /** Push capability reply: `[count]` then count event ids. */
    fun parseEventIds(body: ByteArray, from: Int): List<Int> {
        val count = body.u(from) ?: return emptyList()
        return (0 until count).mapNotNull { body.u(from + 1 + it) }
    }

    /**
     * Push registration reply: `[x][count]` then count × `[event][status]` (0 = registered).
     * Returns the events the buds accepted.
     */
    fun parseRegistered(body: ByteArray): List<Int> {
        val count = body.u(1) ?: return emptyList()
        return (0 until count).mapNotNull { k ->
            val event = body.u(2 + k * 2) ?: return@mapNotNull null
            if (body.u(3 + k * 2) == 0) event else null
        }
    }

    /** [count] then count × [side][context][gesture][action]. */
    fun parseTouch(body: ByteArray, from: Int): List<TouchBinding> {
        val count = body.u(from) ?: return emptyList()
        val out = ArrayList<TouchBinding>(count)
        for (k in 0 until count) {
            val o = from + 1 + k * 4
            val side = body.u(o) ?: break
            val ctx = body.u(o + 1) ?: break
            val gesture = body.u(o + 2) ?: break
            val action = body.u(o + 3) ?: break
            out += TouchBinding(side, ctx, gesture, action)
        }
        return out
    }

    /**
     * `[count]` then ASCII "c,f,v,c,f,v…" triples; field 2 is the build of component c
     * (1 = left, 2 = right, 3 = case). Returns e.g. "138" or "138 / 137" when the buds differ.
     */
    fun parseFirmware(body: ByteArray, from: Int): String? {
        if (body.size <= from + 1) return null
        val text = String(body, from + 1, body.size - from - 1, Charsets.US_ASCII).trim { it <= ' ' }
        val parts = text.split(',').map { it.trim() }
        if (parts.size < 3) return text.ifEmpty { null }
        val builds = LinkedHashMap<Int, String>()
        for (i in 0 until parts.size / 3) {
            val c = parts[i * 3].toIntOrNull() ?: continue
            if (parts[i * 3 + 1] == "2") builds[c] = parts[i * 3 + 2]
        }
        val buds = listOfNotNull(builds[1], builds[2]).distinct()
        return buds.joinToString(" / ").ifEmpty { text }
    }

    /**
     * `[count]` then count × `[address, 6 bytes little-endian][kind][state][here][nameLen][name UTF-8]`,
     * state 2 = connected, 0 = remembered but gone. E.g.
     * `02 | 07426c84589c 18 02 00 0b "MacBook Air" | 27884906839c 09 02 01 05 "Phone"`.
     */
    fun parseDevices(body: ByteArray, from: Int): List<BudsLink>? {
        val count = body.u(from) ?: return null
        val out = ArrayList<BudsLink>(count)
        var i = from + 1
        repeat(count) {
            if (i + 10 > body.size) return out
            val address = (5 downTo 0).joinToString(":") { "%02X".format(body[i + it]) }
            val kind = body.u(i + 6) ?: return out
            val connected = (body.u(i + 7) ?: 0) != 0
            val here = body.u(i + 8) == 1
            val len = body.u(i + 9) ?: return out
            if (i + 10 + len > body.size) return out
            val name = String(body, i + 10, len, Charsets.UTF_8).trim()
            out += BudsLink(address, name.ifEmpty { address }, kind, here, connected)
            i += 10 + len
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
