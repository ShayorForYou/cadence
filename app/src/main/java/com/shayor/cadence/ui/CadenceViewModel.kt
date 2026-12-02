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
import com.shayor.cadence.data.NowPlaying
import com.shayor.cadence.data.SoundCheck
import com.shayor.cadence.data.Track
import com.shayor.cadence.data.NearbyDevice
import com.shayor.cadence.data.LinkState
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
    }

    // --- Saved EQ curves (kept on the phone; one is written to the buds when applied) ---

    private val _savedEqs = MutableStateFlow(SavedEq.decode(prefs.getString(KEY_SAVED_EQ, null)))
    val savedEqs: StateFlow<List<SavedEq>> = _savedEqs.asStateFlow()

    fun saveEq(name: String, gains: List<Int>) {
        val clean = name.trim().take(24).ifEmpty { return }
        val list = _savedEqs.value.filterNot { it.name.equals(clean, ignoreCase = true) } + SavedEq(clean, gains)
        _savedEqs.value = list
        prefs.edit().putString(KEY_SAVED_EQ, SavedEq.encode(list)).apply()
        notify("Saved \u201c$clean\u201d")
    }

    fun deleteSavedEq(eq: SavedEq) {
        val list = _savedEqs.value - eq
        _savedEqs.value = list
        prefs.edit().putString(KEY_SAVED_EQ, SavedEq.encode(list)).apply()
    }

    fun setCustomEq(gains: List<Int>) =
        if (demo.value) {
            demoOnePlus.update { s ->
                val p = s.customEq ?: return@update s
                s.copy(eq = EqPreset.Custom, eqId = p.id, customEqs = s.customEqs.map { if (it.id == p.id) it.copy(gains = gains) else it })
            }
        } else {
            onePlus.setCustomEq(gains)
        }

    /** Debug builds only: sample data so every screen can be seen without real earbuds. */
    private val demo = MutableStateFlow(false)

    val status: StateFlow<BtStatus> = combine(repo.status, demo) { s, d -> if (d) BtStatus.Ready else s }
        .stateIn(viewModelScope, SharingStarted.Eagerly, repo.status.value)
    val devices: StateFlow<List<AudioDevice>> = combine(repo.devices, demo) { list, d -> if (d) DemoData.devices else list }
        .stateIn(viewModelScope, SharingStarted.Eagerly, repo.devices.value)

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

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()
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
        foreground.value = visible
        // What's playing is only watched while Cadence is on screen.
        if (visible) nowPlaying.start() else nowPlaying.stop()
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

    fun ringBud(pod: Pod) {
        onePlus.ring(pod)
        notify("Ringing the ${if (pod == Pod.Left) "left" else "right"} earbud")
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
            .also { if (!it) notify("Tap your earbuds in Bluetooth settings to connect") }

    fun disconnect(device: AudioDevice): Boolean =
        repo.setConnected(device.address, connect = false)
            .also { if (!it) notify("Disconnect from Bluetooth settings") }

    // Straight to the playing app when Cadence can see it; a media key otherwise.
    fun togglePlay() { if (!nowPlaying.togglePlay()) audio.mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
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
        notify(if (repo.bond(device)) "Pairing…" else "Couldn't start pairing")
    }

    fun notify(message: String) {
        noticeJob?.cancel()
        _notice.value = message
        noticeJob = viewModelScope.launch {
            delay(3_200)
            _notice.value = null
        }
    }

    private companion object {
        const val KEY_MODE = "theme_mode"
        const val KEY_ACCENT = "accent"
        const val KEY_SAVED_EQ = "saved_eq"
        const val KEY_ALERT_VOLUME = "alert_volume"
    }

    override fun onCleared() {
        onePlus.stop()
        scanner.stop()
        nowPlaying.stop()
        audio.stop()
        repo.stop()
    }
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
