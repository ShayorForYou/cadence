package com.shayor.buddy.ui

import android.app.Application
import android.bluetooth.BluetoothDevice
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shayor.buddy.data.AudioController
import com.shayor.buddy.data.AudioDevice
import com.shayor.buddy.data.BtStatus
import com.shayor.buddy.data.BudsRepository
import com.shayor.buddy.data.DeviceScanner
import com.shayor.buddy.data.NearbyDevice
import com.shayor.buddy.data.LinkState
import com.shayor.buddy.data.oneplus.EqPreset
import com.shayor.buddy.data.oneplus.NoiseMode
import com.shayor.buddy.data.oneplus.OnePlusSession
import com.shayor.buddy.data.oneplus.OnePlusState
import com.shayor.buddy.data.oneplus.Pod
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

class BuddyViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = BudsRepository(app)
    private val audio = AudioController(app)

    private val prefs = app.getSharedPreferences("buddy", android.content.Context.MODE_PRIVATE)
    private val _palette = MutableStateFlow(prefs.getInt(KEY_PALETTE, 0))
    /** Index into Palettes.all; remembered across launches. */
    val palette: StateFlow<Int> = _palette.asStateFlow()

    fun setPalette(index: Int) {
        _palette.value = index
        prefs.edit().putInt(KEY_PALETTE, index).apply()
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

    val volume: StateFlow<Int> = audio.volume
    val maxVolume: Int = audio.maxVolume
    val playing: StateFlow<Boolean> = audio.playing
    val finding: StateFlow<Boolean> = audio.finding

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()
    private var noticeJob: Job? = null

    private val onePlus = OnePlusSession(viewModelScope)
    private val demoOnePlus = MutableStateFlow(DemoData.onePlus)
    val onePlusState: StateFlow<OnePlusState> = combine(onePlus.state, demo, demoOnePlus) { live, d, sample ->
        if (d) sample else live
    }.stateIn(viewModelScope, SharingStarted.Eagerly, OnePlusState())
    private val foreground = MutableStateFlow(false)

    fun enableDemo() {
        val debuggable = getApplication<Application>().applicationInfo.flags and
            android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (debuggable) demo.value = true
    }

    init {
        repo.start()
        audio.start()
        // Hold the buds' control channel only while Buddy is on screen, so HeyMelody (or anything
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
    }

    fun setNoise(mode: NoiseMode) =
        if (demo.value) demoOnePlus.update { it.copy(noise = mode) } else onePlus.setNoise(mode)

    fun setEq(preset: EqPreset) =
        if (demo.value) demoOnePlus.update { it.copy(eq = preset) } else onePlus.setEq(preset)

    fun setBassLevel(level: Int) =
        if (demo.value) demoOnePlus.update { s -> s.copy(bass = s.bass?.copy(level = level)) } else onePlus.setBassLevel(level)
    fun retryControls() = onePlus.retry()

    fun ringBud(pod: Pod) {
        onePlus.ring(pod)
        notify("Ringing ${if (pod == Pod.Left) "left" else "right"} — keep it out of your ear")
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

    fun togglePlay() = audio.mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    fun next() = audio.mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
    fun previous() = audio.mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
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
        const val KEY_PALETTE = "palette"
    }

    override fun onCleared() {
        onePlus.stop()
        scanner.stop()
        audio.stop()
        repo.stop()
    }
}
