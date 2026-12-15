package com.shayor.cadence.ui

import android.app.Application
import android.bluetooth.BluetoothDevice
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shayor.cadence.data.AudioController
import com.shayor.cadence.data.AudioDevice
import com.shayor.cadence.data.BtStatus
import com.shayor.cadence.data.BudsRepository
import com.shayor.cadence.data.DeviceScanner
import com.shayor.cadence.data.oneplus.BudsLink
import com.shayor.cadence.data.NowPlaying
import com.shayor.cadence.data.SoundCheck
import com.shayor.cadence.data.Track
import com.shayor.cadence.data.NearbyDevice
import com.shayor.cadence.data.LinkState
import com.shayor.cadence.data.MediaHandoff
import androidx.compose.ui.graphics.toArgb
import com.shayor.cadence.data.oneplus.EqPreset
import com.shayor.cadence.ui.theme.Accents
import com.shayor.cadence.notify.ConnectNotifier
import com.shayor.cadence.ui.theme.ThemeMode
import com.shayor.cadence.data.oneplus.Feature
import com.shayor.cadence.data.oneplus.Gesture
import com.shayor.cadence.data.oneplus.TouchAction
import com.shayor.cadence.data.oneplus.NoiseMode
import com.shayor.cadence.data.oneplus.OnePlusSession
import com.shayor.cadence.data.oneplus.OnePlusState
import com.shayor.cadence.data.oneplus.Pod
import com.shayor.cadence.data.oneplus.RingWay
import com.shayor.cadence.data.oneplus.budInEar
import com.shayor.cadence.data.oneplus.ringWay
import com.shayor.cadence.data.oneplus.toneAimable
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first

class CadenceViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = BudsRepository(app)
    private val audio = AudioController(app)

    private val prefs = app.getSharedPreferences("cadence", android.content.Context.MODE_PRIVATE)
    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString(KEY_MODE, null) ?: "") }.getOrDefault(ThemeMode.Auto),
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _accent = MutableStateFlow(prefs.getInt(KEY_ACCENT, Accents.Default.toArgb()))
    /** ARGB accent colour; every other colour is derived from it. */
    val accent: StateFlow<Int> = _accent.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString(KEY_MODE, mode.name).apply()
    }

    fun setAccent(argb: Int) {
        _accent.value = argb
        prefs.edit().putInt(KEY_ACCENT, argb).apply()
    }

    // --- Connect summary notification ---

    private val _connectNotice = MutableStateFlow(prefs.getBoolean(ConnectNotifier.KEY_ENABLED, true))
    val connectNotice: StateFlow<Boolean> = _connectNotice.asStateFlow()

    fun setConnectNotice(on: Boolean) {
        _connectNotice.value = on
        prefs.edit().putBoolean(ConnectNotifier.KEY_ENABLED, on).apply()
        if (!on) com.shayor.cadence.notify.LiveBattery.stop(getApplication())
    }

    private val _liveBattery = MutableStateFlow(prefs.getBoolean(com.shayor.cadence.notify.LiveBattery.KEY, false))
    val liveBattery: StateFlow<Boolean> = _liveBattery.asStateFlow()

    /** Live battery in the notification: starts the small service now if the earbuds are connected. */
    fun setLiveBattery(on: Boolean) {
        _liveBattery.value = on
        prefs.edit().putBoolean(com.shayor.cadence.notify.LiveBattery.KEY, on).apply()
        val app = getApplication<Application>()
        val device = selected.value
        if (on && device != null && device.onePlus && device.link == LinkState.Connected && !demo.value) {
            com.shayor.cadence.notify.LiveBattery.start(app, device.address)
        } else if (!on) {
            com.shayor.cadence.notify.LiveBattery.stop(app)
        }
    }

    // --- Saved EQ curves (kept on the phone; one is written to the buds when applied) ---

    private val _savedEqs = MutableStateFlow(SavedEq.decode(prefs.getString(KEY_SAVED_EQ, null)))
    val savedEqs: StateFlow<List<SavedEq>> = _savedEqs.asStateFlow()

    fun saveEq(name: String, gains: List<Int>) {
        val clean = name.trim().take(24).ifEmpty { return }
        val list = _savedEqs.value.filterNot { it.name.equals(clean, ignoreCase = true) } + SavedEq(clean, gains)
        _savedEqs.value = list
        prefs.edit().putString(KEY_SAVED_EQ, SavedEq.encode(list)).apply()
        notify("Saved \u201c$clean\u201d", Notice.Tone.Done)
    }

    fun deleteSavedEq(eq: SavedEq) {
        val list = _savedEqs.value - eq
        _savedEqs.value = list
        prefs.edit().putString(KEY_SAVED_EQ, SavedEq.encode(list)).apply()
    }

    fun setCustomEq(gains: List<Int>) {
        // Any edit plays the edited curve, so a comparison with the original preset ends.
        _comparing.value = false
        if (demo.value) {
            demoOnePlus.update { s ->
                val p = s.customEq ?: return@update s
                s.copy(eq = EqPreset.Custom, eqId = p.id, customEqs = s.customEqs.map { if (it.id == p.id) it.copy(gains = gains) else it })
            }
        } else {
            onePlus.setCustomEq(gains)
        }
    }

    // --- Fine-tuning a preset -------------------------------------------------------------------
    // The presets are fixed tunings in the earbuds; their curves are never reported. Fine-tuning
    // starts the custom slot from a curve shaped like the preset, and lets the person flip between
    // the real preset and their version to tune by ear. Nothing here is kept between launches.

    private val _tuning = MutableStateFlow<EqPreset?>(null)
    /** The preset being fine-tuned in the custom slot, or null when not tuning. */
    val tuning: StateFlow<EqPreset?> = _tuning.asStateFlow()

    private val _comparing = MutableStateFlow(false)
    /** True while the earbuds play the original preset, for comparison. */
    val comparing: StateFlow<Boolean> = _comparing.asStateFlow()

    /** Starts fine-tuning [from]: writes [start] to the custom slot and plays it. */
    fun startTuning(from: EqPreset, start: List<Int>) {
        setCustomEq(start)
        _tuning.value = from
    }

    /** Plays the original preset ([original] true) or the tuned version, without changing either. */
    fun compareOriginal(original: Boolean) {
        val from = _tuning.value ?: return
        if (_comparing.value == original) return
        _comparing.value = original
        setEq(if (original) from else EqPreset.Custom)
    }

    /** Leaves fine-tuning; whatever is playing keeps playing. */
    fun endTuning() {
        _tuning.value = null
        _comparing.value = false
    }

    /** Debug builds only: sample data so every screen can be seen without real earbuds. */
    private val demo = MutableStateFlow(false)

    val status: StateFlow<BtStatus> = combine(repo.status, demo) { s, d -> if (d) BtStatus.Ready else s }
        .stateIn(viewModelScope, SharingStarted.Eagerly, repo.status.value)
    /** Demo only: whether the sample earbuds play this phone's music (switching is simulated). */
    private val demoMedia = MutableStateFlow(true)
    val devices: StateFlow<List<AudioDevice>> = combine(repo.devices, demo, demoMedia) { list, d, media ->
        if (d) DemoData.devices.mapIndexed { i, it -> if (i == 0) it.copy(media = media) else it } else list
    }.stateIn(viewModelScope, SharingStarted.Eagerly, repo.devices.value)

    private val chosen = MutableStateFlow<String?>(null)

    /** The device the screen is about: the one the user picked, else whatever is connected. */
    val selected: StateFlow<AudioDevice?> = combine(devices, chosen) { list, address ->
        list.firstOrNull { it.address == address }
            ?: list.firstOrNull { it.link == LinkState.Connected }
            ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val nowPlaying = NowPlaying(app)
    /** The song or video playing on the phone, when Notification access allows it. */
    val track: StateFlow<Track?> = nowPlaying.track
    val trackAccess: StateFlow<Boolean> = nowPlaying.access
    fun trackAccessIntent(): android.content.Intent = nowPlaying.accessSettingsIntent()

    private val _soundCheck = MutableStateFlow<Boolean?>(null)
    /** Sound check in progress: true = left note, false = right note, null = idle. */
    val soundCheck: StateFlow<Boolean?> = _soundCheck.asStateFlow()

    fun runSoundCheck() {
        if (_soundCheck.value != null) return
        viewModelScope.launch {
            try {
                SoundCheck.play { left -> _soundCheck.value = left }
            } finally {
                _soundCheck.value = null
            }
        }
    }

    val volume: StateFlow<Int> = audio.volume
    val maxVolume: Int = audio.maxVolume
    val playing: StateFlow<Boolean> = audio.playing
    val finding: StateFlow<Boolean> = audio.finding

    private val _notice = MutableStateFlow<Notice?>(null)
    val notice: StateFlow<Notice?> = _notice.asStateFlow()
    private var noticeJob: Job? = null

    private val onePlus = OnePlusSession(viewModelScope)
    private val demoOnePlus = MutableStateFlow(DemoData.onePlus.copy(synced = true))
    val onePlusState: StateFlow<OnePlusState> = combine(onePlus.state, demo, demoOnePlus) { live, d, sample ->
        if (d) sample else live
    }.stateIn(viewModelScope, SharingStarted.Eagerly, OnePlusState())
    private val foreground = MutableStateFlow(false)

    fun enableDemo() {
        val debuggable = getApplication<Application>().applicationInfo.flags and
            android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (debuggable) {
            demo.value = true
            // Show the loading state briefly, then the sample values, as a real connection would.
            demoOnePlus.value = OnePlusState(link = com.shayor.cadence.data.oneplus.ControlLink.Ready)
            viewModelScope.launch {
                delay(1_500)
                demoOnePlus.value = DemoData.onePlus.copy(synced = true)
            }
            // Debug only: show the connect summary once with the sample data, to review its look.
            val d = DemoData.onePlus
            ConnectNotifier.post(
                getApplication(), DemoData.devices.first().address, "Buds 4",
                com.shayor.cadence.data.oneplus.OnePlusQuick.Status(d.battery, d.noise),
            )
        }
    }

    init {
        repo.start()
        audio.start()
        // Hold the buds' control channel only while Cadence is on screen, so HeyMelody (or anything
        // else) can have it the rest of the time.
        viewModelScope.launch {
            combine(selected, foreground, demo) { device, visible, isDemo ->
                device?.takeIf { !isDemo && visible && it.onePlus && it.link == LinkState.Connected }?.address
            }.distinctUntilChanged().collect { address ->
                val target = address?.let(repo::remoteDevice)
                if (target == null) onePlus.stop() else onePlus.start(target)
            }
        }
        // While Cadence holds the earbuds' link, the notification follows their levels and mode
        // live (only if it's still in the shade: a swiped-away notification stays gone).
        viewModelScope.launch {
            onePlus.state
                .map { st -> if (st.link == com.shayor.cadence.data.oneplus.ControlLink.Ready && st.synced) st.battery to st.noise else null }
                .distinctUntilChanged()
                .collect { pair ->
                    val (battery, noise) = pair ?: return@collect
                    val address = onePlus.address ?: return@collect
                    if (demo.value || battery.isEmpty()) return@collect
                    val app = getApplication<Application>()
                    if (!ConnectNotifier.isShowing(app, address)) return@collect
                    val shown = ConnectNotifier.shown(app, address) ?: return@collect
                    // The earbuds only report the case while a bud is in it: keep its last known level.
                    val merged = shown.status.battery.filterKeys { it == Pod.Case } + battery
                    ConnectNotifier.post(app, address, shown.name, com.shayor.cadence.data.oneplus.OnePlusQuick.Status(merged, noise ?: shown.status.noise))
                }
        }
    }

    private val scanner = DeviceScanner(app) { address ->
        chosen.value = address
        repo.refresh()
    }
    val nearby: StateFlow<List<NearbyDevice>> = scanner.nearby
    val scanning: StateFlow<Boolean> = scanner.scanning

    fun startScan() = scanner.start()
    fun stopScan() = scanner.stop()
    fun pairNearby(address: String) = scanner.pair(address)

    fun setForeground(visible: Boolean) {
        // The live battery service, if running, hands the earbuds' one control link to the app.
        if (visible) com.shayor.cadence.notify.LiveBattery.yieldToApp() else com.shayor.cadence.notify.LiveBattery.resume()
        foreground.value = visible
        // Buds may have gone in or out of the case while Cadence was away: ask where they are now.
        if (visible && !demo.value) onePlus.recheckWear()
        // What's playing is only watched while Cadence is on screen.
        if (visible) nowPlaying.start() else nowPlaying.stop()
        // Leaving the screen ends a ring. The chime holds the media volume at full, and it must be
        // put back before the app can be swiped away, or the next song would start at full volume.
        if (!visible && _ringing.value.isNotEmpty()) {
            ringJob?.cancel()
            if (audio.finding.value) audio.stopFind() else _ringing.value.firstOrNull()?.let(onePlus::stopRing)
            _ringing.value = emptySet()
        }
    }

    fun setNoise(mode: NoiseMode) =
        if (demo.value) demoOnePlus.update { it.copy(noise = mode) } else onePlus.setNoise(mode)

    fun setNoiseCycle(modes: Set<NoiseMode>) =
        if (demo.value) demoOnePlus.update { it.copy(noiseCycle = modes) } else onePlus.setNoiseCycle(modes)

    fun setEq(preset: EqPreset) = when {
        demo.value -> demoOnePlus.update { it.copy(eq = preset) }
        // The custom slot is selected through its own setter, as HeyMelody does.
        preset == EqPreset.Custom -> onePlus.selectCustomEq()
        else -> onePlus.setEq(preset)
    }

    fun setBassLevel(level: Int) =
        if (demo.value) demoOnePlus.update { s -> s.copy(bass = s.bass?.copy(level = level)) } else onePlus.setBassLevel(level)
    fun selectCustomProfile(id: Int) =
        if (demo.value) {
            demoOnePlus.update { s -> s.copy(eq = EqPreset.Custom, eqId = id) }
        } else {
            onePlus.selectCustomProfile(id)
        }

    fun deleteCustomProfile(id: Int) =
        if (demo.value) demoOnePlus.update { s -> s.copy(customEqs = s.customEqs.filterNot { it.id == id }) }
        else onePlus.deleteCustomProfile(id)

    private val _alertVolume = MutableStateFlow(prefs.getInt(KEY_ALERT_VOLUME, 6))
    /** The earbuds' alert volume as last set here; the buds can't report it. */
    val alertVolume: StateFlow<Int> = _alertVolume.asStateFlow()

    fun setPromptVolume(level: Int) {
        _alertVolume.value = level
        prefs.edit().putInt(KEY_ALERT_VOLUME, level).apply()
        if (demo.value) demoOnePlus.update { it.copy(promptVolume = level) } else onePlus.setPromptVolume(level)
    }

    fun setSwitch(feature: Feature, on: Boolean) =
        if (demo.value) demoOnePlus.update { it.copy(switches = it.switches + (feature to on)) }
        else onePlus.setSwitch(feature, on)

    fun setGesture(pod: Pod, gesture: Gesture, action: TouchAction) =
        if (demo.value) {
            demoOnePlus.update { s ->
                s.copy(touch = s.touch.map {
                    if (it.side == pod.id && it.context == gesture.context && it.gesture == gesture.id) it.copy(action = action.id) else it
                })
            }
        } else {
            onePlus.setGesture(pod, gesture, action)
        }

    fun retryControls() = onePlus.retry()

    // --- Ringing an earbud to find it ---------------------------------------------------------------
    // One earbud sounds at a time, with Cadence's chime sent to its side (see ringWay for why,
    // and for when the buds' own tone stands in). The buds drop a tone request that arrives while
    // a tone is sounding, but go quiet at once when asked, so a switch silences first. Nothing
    // reports when a sound ends, so a bud counts as ringing until it's stopped here or its sound
    // would have run out.

    private val _ringing = MutableStateFlow<Set<Pod>>(emptySet())
    /** The bud ringing right now (never more than one). */
    val ringing: StateFlow<Set<Pod>> = _ringing.asStateFlow()
    private var ringJob: Job? = null

    init {
        viewModelScope.launch {
            onePlus.noiseRefused.collect {
                notify("Noise mode didn't change", Notice.Tone.Problem, "Your earbuds only switch noise mode while you're wearing them.")
            }
        }
        // A request the buds turn down: nothing new is sounding, so don't claim it is.
        viewModelScope.launch {
            onePlus.findRefused.collect {
                ringJob?.cancel()
                _ringing.value = emptySet()
            }
        }
    }

    // Debug builds only: `adb shell am broadcast -a com.shayor.cadence.PROBE_FIND --es hex 020102`
    // sends those bytes to the find setter, for working out the earbuds' behaviour on hardware.
    // Like the tiles, it won't start a sound while a bud is being worn.
    private val probe = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
            // `--es ring left|right`: the same as tapping that earbud's Ring tile.
            intent.getStringExtra("ring")?.let { side ->
                val pod = if (side == "left") Pod.Left else Pod.Right
                android.util.Log.d("CadenceOnePlus", "probe ring=$side way=${ringWay(onePlus.state.value.wear, pod)} ringing=${_ringing.value}")
                ringBud(pod)
                return
            }
            // `--es notify <address>`: posts the earbuds' notification with sample levels, to see it without a reconnect.
            intent.getStringExtra("notify")?.let { address ->
                com.shayor.cadence.notify.ConnectNotifier.post(
                    context.applicationContext, address, "OnePlus Buds 4",
                    com.shayor.cadence.data.oneplus.OnePlusQuick.Status(
                        mapOf(Pod.Left to com.shayor.cadence.data.oneplus.Level(82, false), Pod.Right to com.shayor.cadence.data.oneplus.Level(76, false), Pod.Case to com.shayor.cadence.data.oneplus.Level(54, true)),
                        com.shayor.cadence.data.oneplus.NoiseMode.Adaptive,
                    ),
                )
                return
            }
            // `--es chime on|off`: the media chime, to hear which bud plays ordinary audio.
            intent.getStringExtra("chime")?.let { want ->
                val a2dp = audio.hasA2dpOutput()
                android.util.Log.d("CadenceOnePlus", "probe chime=$want a2dp=$a2dp worn=${budWorn()}")
                if (want == "on" && a2dp && !budWorn()) audio.startFind() else audio.stopFind()
                return
            }
            val bytes = intent.getStringExtra("hex")?.chunked(2)?.mapNotNull { it.toIntOrNull(16)?.toByte() }?.toByteArray() ?: return
            if (bytes.isEmpty() || (bytes[0].toInt() != 0 && budWorn())) return
            onePlus.probeFind(bytes)
        }
    }

    init {
        if (com.shayor.cadence.BuildConfig.DEBUG) {
            androidx.core.content.ContextCompat.registerReceiver(
                app, probe, android.content.IntentFilter("com.shayor.cadence.PROBE_FIND"),
                androidx.core.content.ContextCompat.RECEIVER_EXPORTED,
            )
        }
    }

    private fun budWorn(): Boolean =
        onePlus.state.value.wear.any { (p, flags) -> p != Pod.Case && budInEar(flags) }

    init {
        // A bud going into an ear mid-ring doesn't end it, but it stops being full volume at once.
        viewModelScope.launch {
            onePlus.state.collect { if (audio.finding.value && budWorn()) audio.softenFind() }
        }
    }

    /** Sounds [pod] (silencing the other bud first if it's sounding), or stops it if it's the one sounding. */
    fun ringBud(pod: Pod) {
        val current = _ringing.value.firstOrNull()
        val wear = onePlus.state.value.wear
        var way = ringWay(wear, pod)
        if (current != pod && way != RingWay.Tone && way != RingWay.Chime) return
        // The chime needs this phone's sound to be going to the earbuds. When it isn't (the music
        // is on another device), the buds' own tone stands in, where it can be aimed.
        if (way == RingWay.Chime && !audio.hasA2dpOutput() && toneAimable(wear)) way = RingWay.Tone
        ringJob?.cancel()
        val chiming = audio.finding.value
        if (chiming) audio.stopFind()
        if (current == pod) {
            if (!chiming) onePlus.stopRing(pod)
            _ringing.value = emptySet()
            return
        }
        _ringing.value = setOf(pod)
        ringJob = viewModelScope.launch {
            if (current != null && !chiming) {
                onePlus.stopRing(current)
                delay(RING_SWITCH_MS)
            }
            if (way == RingWay.Chime) {
                // With a bud in an ear the chime keeps to the volume already set, not full volume.
                val started = audio.hasA2dpOutput() && audio.startFind(right = pod == Pod.Right, loud = !budWorn())
                if (com.shayor.cadence.BuildConfig.DEBUG) android.util.Log.d("CadenceOnePlus", "chime to $pod started=$started")
                if (!started) {
                    _ringing.value = emptySet()
                    notify("Couldn't ring it", Notice.Tone.Problem, "Sound from this phone isn't going to your earbuds right now.")
                    return@launch
                }
                delay(AudioController.CHIME_MS)
            } else {
                onePlus.ring(setOf(pod))
                delay(RING_MS)
            }
            _ringing.value = emptySet()
        }
    }

    fun refresh() {
        repo.refresh()
        audio.sync()
    }

    fun select(address: String) {
        chosen.value = address
    }

    /** False means Android wants the user to finish in Bluetooth settings. */
    fun connect(device: AudioDevice): Boolean =
        repo.setConnected(device.address, connect = true)
            .also { if (!it) notify("Couldn't connect from here", Notice.Tone.Problem, "Tap your earbuds in Bluetooth settings") }

    fun disconnect(device: AudioDevice): Boolean =
        repo.setConnected(device.address, connect = false)
            .also { if (!it) notify("Couldn't disconnect from here", Notice.Tone.Problem, "Use Bluetooth settings instead") }

    // --- Dual connection switching ---
    // The earbuds have no "switch source" command (HeyMelody only lists the devices), but they play
    // whichever connected device streams to them. So switching away drops only this phone's media
    // link (calls and Cadence's controls stay connected), and switching back restores it.

    private var switchJob: Job? = null

    private val _switchingTo = MutableStateFlow<String?>(null)
    /** Address of the device a switch is moving the music to, while it runs; else null. */
    val switchingTo: StateFlow<String?> = _switchingTo.asStateFlow()
    /** Runs for a few seconds after switching away, pausing anything that resumes on this phone. */
    private var quietJob: Job? = null

    /**
     * Something is playing media on this phone, even muted or on the speaker. Media sessions are the
     * truth when Cadence can see them; otherwise Android's live "music active" flag.
     */
    private fun phonePlaying(): Boolean = nowPlaying.anyPlaying() ?: audio.musicActiveNow()

    /** Like [phonePlaying], but also counts players without a media session (games, some videos). */
    private fun anythingPlaying(): Boolean = phonePlaying() || audio.musicActiveNow()

    private fun pauseEverything() {
        if (!nowPlaying.pauseAll() && !nowPlaying.pause()) audio.mediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
    }

    /** Moves the music to the earbuds' other device; both stay connected. */
    fun switchTo(link: BudsLink) {
        if (switchJob?.isActive == true) return
        if (demo.value) return demoSwitch(link.address, here = false, "Switched to ${link.name}")
        val buds = selected.value ?: return
        _switchingTo.value = link.address
        switchJob = viewModelScope.launch {
          try {
            if (phonePlaying()) {
                pauseEverything()
                // Let the player really stop first, or its last moment comes out of the phone's speaker.
                withTimeoutOrNull(2_500) { while (anythingPlaying()) delay(100) }
                delay(300)
            }
            if (!repo.setMediaConnected(buds.address, connect = false)) {
                notify("Couldn't switch", Notice.Tone.Problem, "Paused here instead")
                return@launch
            }
            // Only a confirmed switch counts: wait for Android to report this phone's media link gone.
            val moved = withTimeoutOrNull(4_000) { devices.first { list -> list.any { it.address == buds.address && !it.media } } } != null
            if (!moved) {
                notify("Couldn't switch to ${link.name}", Notice.Tone.Problem, "Music stays on this phone")
                onePlus.refreshLinks()
                return@launch
            }
            MediaHandoff.markAway(getApplication(), buds.address)
            notify("Switched to ${link.name}", Notice.Tone.Done)
            onePlus.refreshLinks()
            // Some players resume by themselves when the media link drops (the call link stays up and
            // looks like a headset to them); keep this phone quiet while the switch settles.
            quietJob?.cancel()
            quietJob = viewModelScope.launch {
                repeat(QUIET_CHECKS) {
                    delay(QUIET_STEP_MS)
                    if (phonePlaying()) pauseEverything()
                }
            }
          } finally {
            _switchingTo.value = null
          }
        }
    }

    /**
     * Brings the music back to this phone and resumes what was playing. The earbuds keep whichever
     * stream started first, so if the other device is still playing it has to be paused there.
     */
    fun switchHere() {
        if (switchJob?.isActive == true) return
        val links = onePlusState.value.links
        if (demo.value) return demoSwitch(links?.firstOrNull { it.here }?.address, here = true, "Switched to this phone")
        val buds = selected.value ?: return
        val other = links?.firstOrNull { !it.here && it.connected }?.name
        quietJob?.cancel()
        _switchingTo.value = links?.firstOrNull { it.here }?.address ?: buds.address
        switchJob = viewModelScope.launch {
          try {
            if (!buds.media) {
                if (!repo.setMediaConnected(buds.address, connect = true)) {
                    notify("Couldn't switch", Notice.Tone.Problem, "Try again in a moment")
                    return@launch
                }
                // Resume only once Android routes media to the earbuds, or the speaker would play it.
                // Without that confirmation, nothing is resumed and the switch is reported as failed.
                val back = withTimeoutOrNull(6_000) {
                    devices.first { list -> list.any { it.address == buds.address && it.media } }
                    while (!audio.hasA2dpOutput()) delay(100)
                } != null
                if (!back) {
                    notify("Couldn't switch to this phone", Notice.Tone.Problem, "Try again in a moment")
                    onePlus.refreshLinks()
                    return@launch
                }
                delay(300)
            }
            MediaHandoff.clear(getApplication())
            if (!phonePlaying() && !nowPlaying.play()) audio.mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
            notify("Switched to this phone", Notice.Tone.Done, other?.let { "If $it is still playing, pause it there" })
            onePlus.refreshLinks()
          } finally {
            _switchingTo.value = null
          }
        }
    }

    /** Demo only: shows a switch (spinner, then the notice) without touching Bluetooth. */
    private fun demoSwitch(to: String?, here: Boolean, done: String) {
        _switchingTo.value = to
        switchJob = viewModelScope.launch {
            try {
                delay(1_200)
                demoMedia.value = here
                notify(done, Notice.Tone.Done)
            } finally {
                _switchingTo.value = null
            }
        }
    }

    /** Puts this phone's media link back if it was switched away, without playing anything. */
    private fun restoreMedia(why: Pair<String, String>?) {
        if (demo.value) return
        val buds = selected.value ?: return
        if (buds.media || buds.link != LinkState.Connected) return
        if (!repo.setMediaConnected(buds.address, connect = true)) return
        MediaHandoff.clear(getApplication())
        if (why != null) notify(why.first, Notice.Tone.Info, why.second)
    }

    init {
        // Safety nets, so this phone is never left without its media link (its music would then come
        // out of the speaker): the other device left, or something started playing on this phone.
        viewModelScope.launch {
            combine(selected, onePlusState, audio.changes) { buds, op, _ -> buds to op.links }
                .collect { (buds, links) ->
                    if (demo.value || buds == null || buds.media || buds.link != LinkState.Connected) return@collect
                    if (switchJob?.isActive == true || quietJob?.isActive == true) return@collect
                    when {
                        links != null && links.none { !it.here && it.connected } -> restoreMedia("Music is back on this phone" to "Your other device disconnected")
                        anythingPlaying() -> restoreMedia("Switched back to this phone" to "Something started playing here")
                    }
                }
        }
    }

    // Straight to the playing app when Cadence can see it; a media key otherwise.
    fun togglePlay() {
        // Switched to the other device: bring the music back first, then play (switchHere resumes),
        // so nothing starts on this phone's speaker.
        val buds = selected.value
        if (buds != null && buds.link == LinkState.Connected && !buds.media && !phonePlaying()) return switchHere()
        if (!nowPlaying.togglePlay()) audio.mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    }
    fun next() { if (!nowPlaying.next()) audio.mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) }
    fun previous() { if (!nowPlaying.previous()) audio.mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }
    fun setVolume(level: Int) = audio.setVolume(level)

    fun toggleFind() {
        if (audio.finding.value) {
            audio.stopFind()
        } else {
            audio.startFind()
            notify("Chiming — keep them out of your ears")
        }
    }

    fun onPaired(device: BluetoothDevice) {
        chosen.value = device.address
        if (repo.bond(device)) notify("Pairing…") else notify("Couldn't start pairing", Notice.Tone.Problem)
    }

    fun notify(message: String, tone: Notice.Tone = Notice.Tone.Info, detail: String? = null) {
        noticeJob?.cancel()
        val notice = Notice(message, tone, detail)
        _notice.value = notice
        noticeJob = viewModelScope.launch {
            delay(notice.durationMs)
            if (_notice.value === notice) _notice.value = null
        }
    }

    fun dismissNotice() {
        noticeJob?.cancel()
        _notice.value = null
    }

    private companion object {
        const val KEY_MODE = "theme_mode"
        const val KEY_ACCENT = "accent"
        const val KEY_SAVED_EQ = "saved_eq"
        /** How long a bud's find tone runs if it isn't stopped. */
        const val RING_MS = 15_000L
        /** The pause between silencing one bud and ringing the other, so the buds are idle again. */
        const val RING_SWITCH_MS = 500L
        const val QUIET_CHECKS = 20
        const val QUIET_STEP_MS = 400L
        const val KEY_ALERT_VOLUME = "alert_volume"
    }

    override fun onCleared() {
        restoreMedia(null)
        onePlus.stop()
        if (com.shayor.cadence.BuildConfig.DEBUG) runCatching { getApplication<Application>().unregisterReceiver(probe) }
        scanner.stop()
        nowPlaying.stop()
        audio.stop()
        repo.stop()
    }
}

/** A short message shown over the app: what happened, and optionally a quieter line of detail. */
data class Notice(val text: String, val tone: Tone, val detail: String? = null) {
    enum class Tone { Done, Info, Problem }

    /** How long it stays up; a second line gets more time to read. */
    val durationMs: Long get() = if (detail != null) 4_800 else 3_200
}

/** A named EQ curve kept on the phone. */
data class SavedEq(val name: String, val gains: List<Int>) {
    companion object {
        // name<TAB>g,g,g… one per line; names can't contain tabs or newlines.
        fun encode(list: List<SavedEq>): String = list.joinToString("\n") { e ->
            e.name.replace('\t', ' ').replace('\n', ' ') + "\t" + e.gains.joinToString(",")
        }

        fun decode(raw: String?): List<SavedEq> = raw.orEmpty().lines().mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size != 2 || parts[0].isBlank()) return@mapNotNull null
            val gains = parts[1].split(',').mapNotNull { it.trim().toIntOrNull() }
            if (gains.isEmpty()) null else SavedEq(parts[0], gains)
        }
    }
}
