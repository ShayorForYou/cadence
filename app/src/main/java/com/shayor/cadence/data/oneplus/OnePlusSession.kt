package com.shayor.cadence.data.oneplus

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.util.Log
import com.shayor.cadence.data.oneplus.OnePlusProtocol.C_ANC
import com.shayor.cadence.data.oneplus.OnePlusProtocol.C_BASSWAVE
import com.shayor.cadence.data.oneplus.OnePlusProtocol.C_BATTERY
import com.shayor.cadence.data.oneplus.OnePlusProtocol.C_CUSTOM_EQ
import com.shayor.cadence.data.oneplus.OnePlusProtocol.C_EQ
import com.shayor.cadence.data.oneplus.OnePlusProtocol.C_FIRMWARE
import com.shayor.cadence.data.oneplus.OnePlusProtocol.C_MISC
import com.shayor.cadence.data.oneplus.OnePlusProtocol.C_TOUCH
import com.shayor.cadence.data.oneplus.OnePlusProtocol.C_WEAR
import com.shayor.cadence.data.oneplus.OnePlusProtocol.T_NOTIFY
import com.shayor.cadence.data.oneplus.OnePlusProtocol.T_NOTIFY_ALT
import com.shayor.cadence.data.oneplus.OnePlusProtocol.T_REPLY
import com.shayor.cadence.data.oneplus.OnePlusProtocol.T_REQUEST
import com.shayor.cadence.data.oneplus.OnePlusProtocol.T_SET
import com.shayor.cadence.data.oneplus.OnePlusProtocol.bytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

enum class ControlLink { Idle, Connecting, Ready, Unavailable }

data class OnePlusState(
    val link: ControlLink = ControlLink.Idle,
    val battery: Map<Pod, Level> = emptyMap(),
    val wear: Map<Pod, Int> = emptyMap(),
    /** Buds that were in the case and then stopped reporting: the lid was shut on them. */
    val shut: Set<Pod> = emptySet(),
    val noise: NoiseMode? = null,
    /** Modes "Switch noise mode" cycles through (shared by every gesture); null until read. */
    val noiseCycle: Set<NoiseMode>? = null,
    val eq: EqPreset? = null,
    /** The raw id the buds report as active: 0..2 built-in, or a custom profile's own id. */
    val eqId: Int? = null,
    /** Custom EQ profiles stored on the buds; Cadence edits the first one (or creates it). */
    val customEqs: List<CustomEq> = emptyList(),
    /** Custom picked with no profile on the buds yet: a flat draft, written on the first edit. */
    val customDraft: Boolean = false,
    val bass: BassWave? = null,
    /** Only features the buds report back appear here. */
    val switches: Map<Feature, Boolean> = emptyMap(),
    /** Switches the buds refused to turn on (e.g. LHDC on a phone without the codec). */
    val refused: Set<Feature> = emptySet(),
    val touch: List<TouchBinding> = emptyList(),
    val firmware: String? = null,
    /** Volume of the earbuds' own alert sounds (connected, low battery…), 1..10; null if unknown. */
    val promptVolume: Int? = null,
    /** Devices the earbuds are connected to (two with dual connection); null until read. */
    val links: List<BudsLink>? = null,
    /** True once the first full read is in (or after a short grace period), so screens stop shimmering. */
    val synced: Boolean = false,
) {
    /** The custom profile in play: the active one, else the last one used, else the first. */
    val customEq: CustomEq?
        get() = customEqs.firstOrNull { it.id == eqId } ?: customEqs.firstOrNull { it.active } ?: customEqs.firstOrNull()

    fun action(pod: Pod, gesture: Gesture): TouchAction? = touch
        .firstOrNull { it.side == pod.id && it.context == gesture.context && it.gesture == gesture.id }
        ?.let { TouchAction.fromId(it.action) }

    /** Gestures this unit actually stores, for one side. */
    fun gestures(pod: Pod): List<Gesture> = Gesture.entries.filter { g ->
        touch.any { it.side == pod.id && it.context == g.context && it.gesture == g.id }
    }
}

/**
 * The session holding the buds' control link while Cadence is on screen, if any. The buds take
 * one link at a time, so a notification button pressed just then goes through it.
 */
object LiveSession {
    @Volatile var session: OnePlusSession? = null

    /** The open session for [address], once its link is talking. */
    fun ready(address: String): OnePlusSession? =
        session?.takeIf { it.address == address && it.state.value.link == ControlLink.Ready }
}

/**
 * One control connection to OnePlus Buds 4. Reads run on an IO coroutine; setters may be called
 * from the main thread: they update state optimistically, queue the write, then read back, since an
 * ack from the buds only means "parsed", not "applied".
 */
@SuppressLint("MissingPermission") // Only started once BLUETOOTH_CONNECT is granted (BtStatus.Ready).
class OnePlusSession(
    private val scope: CoroutineScope,
    /** Kept open in the background (the live notification): never poll faster than once a minute. */
    private val background: Boolean = false,
) {

    private val _state = MutableStateFlow(OnePlusState())
    val state: StateFlow<OnePlusState> = _state.asStateFlow()

    private var job: Job? = null
    private var device: BluetoothDevice? = null
    /** The buds this session is for, if it has been started. */
    val address: String? get() = device?.address
    private var bassWrite: Job? = null
    private var eqWrite: Job? = null
    private var promptWrite: Job? = null
    @Volatile private var creating = false
    @Volatile private var pendingGains: List<Int>? = null
    @Volatile private var listWaiter: CompletableDeferred<List<CustomEq>>? = null
    /**
     * Switch writes still settling: feature → (value written, previous value, sent at). The buds
     * ack at once but apply some switches (game mode) a moment later, and the feature table keeps
     * reporting the old value until then, so reads of it are ignored while a write settles.
     */
    private val settling = java.util.concurrent.ConcurrentHashMap<Feature, Triple<Boolean, Boolean, Long>>()
    /** The switch most recently written, so its set-ack (which doesn't name it) can be matched. */
    @Volatile private var lastSwitch: Feature? = null

    @Volatile private var socket: BluetoothSocket? = null
    @Volatile private var outbox: Channel<ByteArray>? = null
    /** True once the buds confirm they'll push changes to this connection. */
    @Volatile private var pushes = false
    private val seq = AtomicInteger(0x30)

    fun start(target: BluetoothDevice) {
        if (job?.isActive == true && device?.address == target.address) return
        stop()
        device = target
        job = scope.launch(Dispatchers.IO) { run(target) }
        LiveSession.session = this
    }

    fun retry() {
        val target = device ?: return
        stop()
        start(target)
    }

    fun stop() {
        if (LiveSession.session === this) LiveSession.session = null
        job?.cancel()
        job = null
        closeSocket() // unblocks a pending connect()/read()
        _state.value = OnePlusState()
    }

    // --- Controls ---

    fun setNoise(mode: NoiseMode) {
        _state.update { it.copy(noise = mode) }
        noiseAsked = true
        send(OnePlusProtocol.S_ANC, T_SET, bytes(0x01, 0x01, mode.raw and 0xFF, mode.raw shr 8 and 0xFF))
        readBack(C_ANC, bytes(0x01, 0x01))
    }

    /** Sets which modes the "Switch noise mode" gesture cycles through; the buds need at least two. */
    fun setNoiseCycle(modes: Set<NoiseMode>) {
        if (modes.size < 2) return
        _state.update { it.copy(noiseCycle = modes) }
        noiseAsked = false
        send(OnePlusProtocol.S_ANC, T_SET, OnePlusProtocol.noiseCyclePayload(modes))
        readBack(C_ANC, bytes(OnePlusProtocol.ANC_CYCLE, 0x01))
    }

    fun setEq(preset: EqPreset) {
        _state.update { it.copy(eq = preset, eqId = preset.id, customDraft = false) }
        send(OnePlusProtocol.S_EQ, T_SET, bytes(preset.id))
        readBack(C_EQ)
    }

    /** Coalesces slider drags into one write per pause, so the buds aren't flooded. */
    fun setBassLevel(level: Int) {
        val current = _state.value.bass ?: return
        val clamped = level.coerceIn(current.min, current.max)
        _state.update { it.copy(bass = current.copy(level = clamped)) }
        bassWrite?.cancel()
        bassWrite = scope.launch {
            delay(140)
            send(OnePlusProtocol.S_BASSWAVE, T_SET, bytes(current.min, current.max, clamped))
            delay(300)
            send(C_BASSWAVE, T_REQUEST)
        }
    }

    /**
     * Writes gains to the buds' custom profile and makes it the active EQ. Drags are coalesced,
     * like HeyMelody's own editor. With no profile on the buds yet, exactly one ("My sound") is
     * created on the first edit, and its real id is taken from the buds' reply before any
     * further write, so a second profile is never made by accident.
     */
    fun setCustomEq(gains: List<Int>) {
        val existing = _state.value.customEq?.takeIf { it.id != 0 }
        val base = existing ?: CustomEq(
            id = 0, name = "My sound", min = CustomEq.DEFAULT_MIN, max = CustomEq.DEFAULT_MAX,
            active = true, freqs = CustomEq.DEFAULT_FREQS, gains = emptyList(),
        )
        val profile = base.copy(active = true, gains = base.freqs.indices.map { gains.getOrElse(it) { 0 }.coerceIn(base.min, base.max) })
        pendingGains = profile.gains
        _state.update { s ->
            s.copy(
                eq = EqPreset.Custom,
                customDraft = false,
                eqId = if (existing == null) s.eqId else profile.id,
                customEqs = if (existing == null) listOf(profile) else s.customEqs.map { if (it.id == profile.id) profile else it.copy(active = false) },
            )
        }
        if (existing == null && creating) return // the creation in flight will apply pendingGains
        eqWrite?.cancel()
        eqWrite = scope.launch {
            delay(300)
            val target = if (existing != null) profile else {
                creating = true
                try {
                    val before = _state.value.customEqs.map { it.id }.toSet()
                    val waiter = CompletableDeferred<List<CustomEq>>().also { listWaiter = it }
                    send(OnePlusProtocol.S_CUSTOM_EQ, T_SET, OnePlusProtocol.customEqPayload(OnePlusProtocol.EQ_ADD, profile))
                    delay(400)
                    send(C_CUSTOM_EQ, T_REQUEST)
                    val list = withTimeoutOrNull(2_000) { waiter.await() } ?: return@launch
                    // The buds assign the id: the profile that wasn't there before.
                    val made = list.firstOrNull { it.id !in before && it.id != 0 } ?: list.lastOrNull() ?: return@launch
                    _state.update { it.copy(customEqs = list, eqId = made.id) }
                    made.copy(gains = pendingGains ?: profile.gains)
                } finally {
                    creating = false
                    listWaiter = null
                }
            }
            send(OnePlusProtocol.S_CUSTOM_EQ, T_SET, OnePlusProtocol.customEqPayload(OnePlusProtocol.EQ_APPLY, target))
            delay(400)
            send(C_EQ, T_REQUEST)
            send(C_CUSTOM_EQ, T_REQUEST)
        }
    }

    /**
     * Sets the alert sound volume; slider drags are coalesced into one write. The buds accept
     * this but never report the level back (no getter answers), so the caller remembers it; the
     * set acknowledgement echoes the level the buds took.
     */
    fun setPromptVolume(level: Int) {
        val v = level.coerceIn(OnePlusProtocol.PROMPT_MIN, OnePlusProtocol.PROMPT_MAX)
        _state.update { it.copy(promptVolume = v) }
        promptWrite?.cancel()
        promptWrite = scope.launch {
            delay(200)
            send(OnePlusProtocol.S_PROMPT_VOLUME, T_SET, bytes(v))
        }
    }

    /** Switches to another custom profile stored on the buds, with its own curve. */
    fun selectCustomProfile(id: Int) {
        val profile = _state.value.customEqs.firstOrNull { it.id == id } ?: return
        _state.update { it.copy(eqId = id) }
        setCustomEq(profile.gains)
    }

    /**
     * Deletes a custom profile from the buds (HeyMelody's action 3: the profile's own record).
     * If it was the one playing, the buds fall back on their own; both are read back.
     */
    fun deleteCustomProfile(id: Int) {
        val profile = _state.value.customEqs.firstOrNull { it.id == id } ?: return
        _state.update { s ->
            val rest = s.customEqs.filterNot { it.id == id }
            s.copy(customEqs = rest, eqId = if (s.eqId == id) rest.firstOrNull()?.id else s.eqId)
        }
        send(OnePlusProtocol.S_CUSTOM_EQ, T_SET, OnePlusProtocol.customEqPayload(OnePlusProtocol.EQ_DELETE, profile))
        scope.launch {
            delay(400)
            send(C_CUSTOM_EQ, T_REQUEST)
            send(C_EQ, T_REQUEST)
        }
    }

    /**
     * Re-selects the stored custom profile. With none on the buds, opens a flat draft in the
     * editor instead and writes nothing until the first edit.
     */
    fun selectCustomEq() {
        val current = _state.value.customEq?.takeIf { it.id != 0 }
        if (current == null) {
            _state.update { it.copy(eq = EqPreset.Custom, customDraft = true, customEqs = emptyList()) }
            return
        }
        setCustomEq(current.gains)
    }

    fun setSwitch(feature: Feature, on: Boolean) {
        val previous = _state.value.switches[feature] ?: return
        settling[feature] = Triple(on, previous, System.currentTimeMillis())
        lastSwitch = feature
        _state.update { it.copy(switches = it.switches + (feature to on), refused = it.refused - feature) }
        send(OnePlusProtocol.S_SWITCH, T_SET, bytes(feature.id, if (on) 1 else 0))
        // Confirm once the buds have had time to apply it; a push usually confirms sooner.
        scope.launch {
            delay(SWITCH_SETTLE_MS)
            settling.remove(feature)
            send(C_MISC, T_REQUEST, bytes(0x01, feature.id))
        }
    }

    /** Re-points one stored gesture; the whole table is read back to confirm. */
    fun setGesture(pod: Pod, gesture: Gesture, action: TouchAction) {
        val table = _state.value.touch
        val index = table.indexOfFirst {
            it.side == pod.id && it.context == gesture.context && it.gesture == gesture.id
        }
        if (index < 0 || action !in gesture.actions) return
        val updated = table[index].copy(action = action.id)
        _state.update { it.copy(touch = table.toMutableList().also { list -> list[index] = updated }) }
        send(
            OnePlusProtocol.S_TOUCH, T_SET,
            bytes(0x01, updated.side, updated.context, updated.gesture, updated.action),
        )
        readBack(C_TOUCH)
    }

    /** Re-reads where the earbuds are (in an ear, out, in the case): when the app comes back on screen. */
    fun recheckWear() = send(C_WEAR, T_REQUEST)

    /** Re-reads which devices the earbuds are connected to. */
    fun refreshLinks() = send(OnePlusProtocol.C_DEVICES, T_REQUEST)

    /**
     * Rings exactly [pods]. The find setter takes one count-prefixed list of buds (`01 01` left,
     * `01 02` right, `02 01 02` both), so the list is the whole set that should be sounding: a bud
     * left out of it isn't asked to ring. The tone ends on its own after a while.
     */
    fun ring(pods: Set<Pod>) {
        val ids = pods.map { it.id }.sorted()
        if (ids.isNotEmpty()) send(OnePlusProtocol.S_FIND, T_SET, bytes(ids.size, *ids.toIntArray()))
    }

    /** Asks the buds to go quiet (an empty list, as sent for [pod] before). */
    fun stopRing(pod: Pod) = send(OnePlusProtocol.S_FIND, T_SET, bytes(0x00, pod.id))

    /** Debug builds only: sends [payload] to the find setter as is, to learn what the buds do with it. */
    fun probeFind(payload: ByteArray) {
        if (DEBUG_FRAMES) send(OnePlusProtocol.S_FIND, T_SET, payload)
    }

    private val _findRefused = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Fires when the buds turn down a ring or stop request (set-ack with a non-zero status). */
    val findRefused: SharedFlow<Unit> = _findRefused.asSharedFlow()

    private val _noiseRefused = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** The buds turned down a noise mode change (they do while they aren't being worn). */
    val noiseRefused: SharedFlow<Unit> = _noiseRefused.asSharedFlow()
    private var noiseAsked = false

    // --- Connection ---

    private suspend fun run(target: BluetoothDevice) {
        var failures = 0
        while (currentCoroutineContext().isActive && failures < MAX_FAILURES) {
            _state.update { it.copy(link = ControlLink.Connecting) }
            val talked = try {
                session(target)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d(TAG, "control link failed: $e")
                false
            } finally {
                closeSocket()
            }
            failures = if (talked) 0 else failures + 1
            delay(if (talked) 1_000L else 1_500L * failures)
        }
        _state.value = OnePlusState(link = ControlLink.Unavailable)
    }

    /** Returns true if the buds spoke to us at all before the link ended. */
    private suspend fun session(target: BluetoothDevice): Boolean = coroutineScope {
        val s = target.createRfcommSocketToServiceRecord(OnePlusProtocol.CONTROL_UUID)
        socket = s
        s.connect() // blocking; stop() closes the socket to abort
        val output = s.outputStream
        val input = s.inputStream

        val box = Channel<ByteArray>(Channel.UNLIMITED)
        outbox = box
        val writer = launch {
            for (bytes in box) {
                output.write(bytes)
                output.flush()
            }
        }
        box.trySend(OnePlusProtocol.HELLO)
        val poller = launch {
            delay(150)
            box.trySend(OnePlusProtocol.REGISTER)
            delay(100)
            pushes = false
            // Subscribe to pushes, as HeyMelody does: changes (noise mode from a tap, in-ear,
            // battery, the case) then arrive the moment they happen.
            send(OnePlusProtocol.N_CAPABILITIES, T_NOTIFY)
            requestAll()
            // Whatever hasn't arrived by now isn't coming quickly; stop showing placeholders.
            launch {
                delay(2_500)
                _state.update { it.copy(synced = true) }
            }
            // Fallback only. With pushes on, battery once a minute is plenty, but where the buds
            // are is re-read every 15 s while Cadence is on screen: a single missed wear push would
            // otherwise leave a bud shown in the case long after it was taken out. If the buds never
            // confirm the subscription, keep things live with a light poll while Cadence is on screen.
            var tick = 0
            while (true) {
                if (pushes) {
                    delay(15_000)
                    tick++
                    if (!background) send(C_WEAR, T_REQUEST)
                    if (tick % 4 == 0) send(C_BATTERY, T_REQUEST)
                    continue
                }
                if (background) {
                    // Off screen there's no one to keep up with: battery and mode once a minute.
                    delay(60_000)
                    send(C_BATTERY, T_REQUEST)
                    send(C_ANC, T_REQUEST, bytes(0x01, 0x01))
                    continue
                }
                delay(2_000)
                if (pushes) continue
                tick++
                send(C_WEAR, T_REQUEST)
                send(C_ANC, T_REQUEST, bytes(0x01, 0x01))
                if (tick % 4 == 0) {
                    send(C_BATTERY, T_REQUEST)
                    if (eqWrite?.isActive != true && !_state.value.customDraft) send(C_EQ, T_REQUEST)
                    val ids = Feature.entries.map { it.id }
                    send(C_MISC, T_REQUEST, bytes(ids.size, *ids.toIntArray()))
                }
            }
        }

        var talked = false
        val decoder = OnePlusProtocol.Decoder()
        val buffer = ByteArray(1024)
        try {
            while (isActive) {
                val n = input.read(buffer)
                if (n < 0) break
                decoder.feed(buffer, n) { frame ->
                    if (!talked) {
                        talked = true
                        _state.update { it.copy(link = ControlLink.Ready) }
                    }
                    handle(frame)
                }
            }
        } catch (_: IOException) {
            // Link dropped or closed by stop().
        } finally {
            outbox = null
            box.close()
            writer.cancel()
            poller.cancel()
        }
        talked
    }

    private fun requestAll() {
        send(C_BATTERY, T_REQUEST)
        send(C_WEAR, T_REQUEST)
        send(C_ANC, T_REQUEST, bytes(0x01, 0x01))
        send(C_ANC, T_REQUEST, bytes(OnePlusProtocol.ANC_CYCLE, 0x01))
        send(C_EQ, T_REQUEST)
        send(C_CUSTOM_EQ, T_REQUEST)
        send(C_BASSWAVE, T_REQUEST)
        // Fewer than 15 ids, so the getter's 32-byte reply cap can't truncate it.
        val ids = Feature.entries.map { it.id }
        send(C_MISC, T_REQUEST, bytes(ids.size, *ids.toIntArray()))
        send(C_TOUCH, T_REQUEST)
        send(C_FIRMWARE, T_REQUEST)
        refreshLinks()
    }

    private fun markSyncedIfComplete() {
        _state.update { s ->
            if (s.synced) s
            else if (s.battery.isNotEmpty() && s.noise != null && s.eq != null && s.touch.isNotEmpty() && s.switches.isNotEmpty()) s.copy(synced = true)
            else s
        }
    }

    private fun handle(f: OpFrame) {
        handleFrame(f)
        markSyncedIfComplete()
    }

    private fun handleFrame(f: OpFrame) {
        val p = f.payload
        if (Log.isLoggable(TAG, Log.DEBUG) || DEBUG_FRAMES) {
            Log.d(TAG, "rx cmd=%02x type=%02x %s".format(f.cmd, f.type, p.joinToString("") { "%02x".format(it) }))
        }
        when (f.type) {
            T_REPLY -> {
                if (p.isEmpty() || p[0].toInt() != 0) return // non-zero status: refused
                when (f.cmd) {
                    // The earbuds only report the case while a bud is in it, so a reply without it
                    // keeps the case's last known level instead of dropping it.
                    C_BATTERY -> OnePlusProtocol.parseLevels(p, 1).takeIf { it.isNotEmpty() }
                        ?.let { b -> _state.update { s -> s.copy(battery = s.battery.filterKeys { it == Pod.Case } + b) } }
                    C_WEAR -> OnePlusProtocol.parseWear(p, 1).takeIf { it.isNotEmpty() }
                        ?.let { w -> _state.update { it.withWear(w) } }
                    C_ANC -> OnePlusProtocol.parseAnc(p, 1)?.let { m -> _state.update { it.copy(noise = m) } }
                        ?: OnePlusProtocol.parseNoiseCycle(p, 1)?.let { c -> _state.update { it.copy(noiseCycle = c) } }
                    C_EQ -> p.getOrNull(1)?.let { it.toInt() and 0xFF }
                        ?.let { id -> _state.update { if (it.customDraft) it else it.copy(eq = EqPreset.fromReported(id), eqId = id) } }
                    C_CUSTOM_EQ -> {
                        val list = OnePlusProtocol.parseCustomEqs(p, 1)
                        listWaiter?.complete(list)
                        _state.update { st ->
                            // An edit still being sent wins over the stored gains for its profile.
                            val editing = st.customEq?.id?.takeIf { eqWrite?.isActive == true }
                            val merged = list.map { prof ->
                                if (prof.id == editing) prof.copy(gains = st.customEq?.gains ?: prof.gains) else prof
                            }
                            // A draft (no profile yet) stays a draft until the first edit.
                            if (st.customDraft && merged.isEmpty()) st else st.copy(customEqs = merged)
                        }
                    }
                    C_BASSWAVE -> OnePlusProtocol.parseBass(p, 1)?.let { b -> _state.update { it.copy(bass = b) } }
                    C_MISC -> mergeSwitches(OnePlusProtocol.parseMisc(p, 1))
                    C_TOUCH -> OnePlusProtocol.parseTouch(p, 1).takeIf { it.isNotEmpty() }
                        ?.let { t -> _state.update { it.copy(touch = t) } }
                    OnePlusProtocol.C_DEVICES -> OnePlusProtocol.parseDevices(p, 1)
                        ?.let { l -> _state.update { it.copy(links = l) } }
                    C_FIRMWARE -> OnePlusProtocol.parseFirmware(p, 1)
                        ?.let { v -> _state.update { it.copy(firmware = v) } }
                }
            }

            OnePlusProtocol.T_SET_ACK -> when {
                f.cmd == OnePlusProtocol.S_FIND && p.isNotEmpty() && p[0].toInt() != 0 -> _findRefused.tryEmit(Unit)
                // The read-back that follows puts the old mode back on screen; this says why.
                f.cmd == OnePlusProtocol.S_ANC && noiseAsked && p.isNotEmpty() && p[0].toInt() != 0 -> _noiseRefused.tryEmit(Unit)
                f.cmd == OnePlusProtocol.S_PROMPT_VOLUME && p.size > 1 && p[0].toInt() == 0 -> {
                    val v = p[1].toInt() and 0xFF
                    if (promptWrite?.isActive != true) _state.update { it.copy(promptVolume = v) }
                }
                // A refused switch (status ≠ 0): put it back and remember why it won't move.
                f.cmd == OnePlusProtocol.S_SWITCH && p.isNotEmpty() && p[0].toInt() != 0 -> {
                    val feature = lastSwitch ?: return
                    val (_, previous, _) = settling.remove(feature) ?: return
                    _state.update { it.copy(switches = it.switches + (feature to previous), refused = it.refused + feature) }
                }
            }

            OnePlusProtocol.T_NOTIFY_REPLY -> when (f.cmd) {
                OnePlusProtocol.N_CAPABILITIES -> if (p.isNotEmpty() && p[0].toInt() == 0) {
                    // Only what the buds offer. (Buds 4 refuse event 15, the alert-volume
                    // announcement, with status 2; if a firmware ever offers it, it's handled.)
                    val events = OnePlusProtocol.parseEventIds(p, 1)
                    Log.d(TAG, "push events supported: $events")
                    if (events.isNotEmpty()) {
                        send(OnePlusProtocol.N_REGISTER_MANY, T_NOTIFY, bytes(events.size, *events.toIntArray()))
                    }
                }
                // `[?][count]` then count × `[event][status]`; any 0 status means pushes flow.
                OnePlusProtocol.N_REGISTER_MANY -> {
                    val accepted = OnePlusProtocol.parseRegistered(p)
                    Log.d(TAG, "push events registered: $accepted")
                    if (accepted.isNotEmpty()) pushes = true
                }
            }

            T_NOTIFY -> if (f.cmd == OnePlusProtocol.P_TOPIC && p.isNotEmpty()) {
                when (p[0].toInt()) {
                    OnePlusProtocol.TOPIC_BATTERY -> OnePlusProtocol.parseLevels(p, 1)
                        .let { b -> if (b.isNotEmpty()) _state.update { it.copy(battery = it.battery + b) } }
                    OnePlusProtocol.TOPIC_WEAR -> OnePlusProtocol.parseWear(p, 1)
                        .let { w -> if (w.isNotEmpty()) _state.update { it.withWear(it.wear + w) } }
                    OnePlusProtocol.TOPIC_ANC -> OnePlusProtocol.parseAnc(p, 1)
                        ?.let { m -> _state.update { it.copy(noise = m) } }
                    // A device joined or left (pushed for both; state byte tells which).
                    OnePlusProtocol.TOPIC_DEVICES -> OnePlusProtocol.parseDevices(p, 1)
                        ?.let { l -> _state.update { it.copy(links = l) } }
                    // Game mode, announced once the buds have actually switched: `[0x05][0|1]`.
                    OnePlusProtocol.TOPIC_GAME -> p.getOrNull(1)?.let { v ->
                        settling.remove(Feature.GameMode)
                        _state.update { it.copy(switches = it.switches + (Feature.GameMode to (v.toInt() != 0))) }
                    }
                    OnePlusProtocol.EVENT_PUBLIC -> OnePlusProtocol.parseAlertVolume(p)
                        ?.takeIf { promptWrite?.isActive != true }
                        ?.let { v -> _state.update { it.copy(promptVolume = v) } }
                }
            }

            T_NOTIFY_ALT -> when (f.cmd) {
                OnePlusProtocol.P_MISC -> mergeSwitches(OnePlusProtocol.parseMisc(p, 0))
                OnePlusProtocol.P_EQ -> p.getOrNull(0)?.let { it.toInt() and 0xFF }
                    ?.let { id -> _state.update { if (it.customDraft) it else it.copy(eq = EqPreset.fromReported(id), eqId = id) } }
                OnePlusProtocol.P_BASSWAVE -> OnePlusProtocol.parseBass(p, 0)
                    ?.let { b -> _state.update { it.copy(bass = b) } }
            }
        }
    }

    /** Takes a new wear report, noting a bud that goes quiet straight from the case as shut in. */
    private fun OnePlusState.withWear(next: Map<Pod, Int>): OnePlusState {
        var closed = shut
        for (pod in listOf(Pod.Left, Pod.Right)) {
            val now = next[pod] ?: continue
            closed = when {
                now and 0x04 != 0 -> closed - pod
                budInCase(wear[pod]) -> closed + pod
                else -> closed
            }
        }
        return copy(wear = next, shut = closed)
    }

    private fun mergeSwitches(raw: Map<Int, Int>) {
        val now = System.currentTimeMillis()
        val known = raw.mapNotNull { (id, v) -> Feature.fromId(id)?.let { it to (v != 0) } }
            .filter { (f, _) -> settling[f]?.let { now - it.third >= SWITCH_SETTLE_MS } ?: true }
            .toMap()
        if (known.isNotEmpty()) _state.update { it.copy(switches = it.switches + known) }
    }

    private fun send(cmd: Int, type: Int, payload: ByteArray = OnePlusProtocol.EMPTY) {
        val box = outbox ?: return
        if (DEBUG_FRAMES && type == T_SET) {
            Log.d(TAG, "tx cmd=%02x type=%02x %s".format(cmd, type, payload.joinToString("") { "%02x".format(it) }))
        }
        box.trySend(OnePlusProtocol.encode(cmd, type, nextSeq(), payload))
    }

    private fun readBack(cmd: Int, payload: ByteArray = OnePlusProtocol.EMPTY) {
        scope.launch {
            delay(300)
            send(cmd, T_REQUEST, payload)
        }
    }

    private fun nextSeq(): Int {
        while (true) {
            val s = seq.getAndIncrement() and 0xFF
            if (s != 0xFF) return s // 0xFF is used by the buds for pushes
        }
    }

    private fun closeSocket() {
        socket?.let { runCatching { it.close() } }
        socket = null
    }

    private companion object {
        const val TAG = "CadenceOnePlus"
        const val MAX_FAILURES = 3
        /** How long a switch write may take to show up in the feature table. */
        const val SWITCH_SETTLE_MS = 2_000L
        val DEBUG_FRAMES = com.shayor.cadence.BuildConfig.DEBUG
    }
}
