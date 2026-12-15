package com.shayor.cadence.notify

import android.annotation.SuppressLint
import android.app.Service
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.shayor.cadence.data.oneplus.ControlLink
import com.shayor.cadence.data.oneplus.OnePlusQuick
import com.shayor.cadence.data.oneplus.OnePlusSession
import com.shayor.cadence.data.oneplus.Pod
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Live battery in the notification, an opt-in. When it's on and the earbuds connect, a small
 * foreground service holds their control link so the notification follows battery and noise mode
 * as they change.
 *
 * Kept light on purpose: the Bluetooth link is already up for audio, the earbuds push changes (no
 * polling; a battery check once a minute at most), and the service loads none of the app's UI. The
 * cost that remains is the one control link the earbuds allow: while it's held, other earbud apps
 * can't connect. So it's off by default, it steps aside while Cadence itself is open (the app's own
 * link takes over), and it ends the moment the earbuds disconnect or the setting is turned off.
 */
object LiveBattery {
    const val KEY = "live_battery"
    const val EXTRA_ADDRESS = "address"

    /** The earbuds the service is following, while it runs. */
    @Volatile var running: String? = null

    /** True while Cadence is on screen: then the app's own link talks to the earbuds instead. */
    val appVisible = MutableStateFlow(false)

    /** The service's own link, so the app can close it at once before opening its own. */
    @Volatile internal var session: OnePlusSession? = null

    fun wanted(context: Context): Boolean =
        context.getSharedPreferences("cadence", Context.MODE_PRIVATE).getBoolean(KEY, false) && ConnectNotifier.enabled(context)

    fun start(context: Context, address: String) {
        runCatching {
            ContextCompat.startForegroundService(context, Intent(context, LiveBatteryService::class.java).putExtra(EXTRA_ADDRESS, address))
        }.onFailure {
            // Android refused a start from the background; the ordinary notification still shows.
            if (com.shayor.cadence.BuildConfig.DEBUG) android.util.Log.w("CadenceLive", "couldn't start live battery", it)
        }
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, LiveBatteryService::class.java))
    }

    /** Cadence came on screen: drop the service's link now, so the app's can open without a clash. */
    fun yieldToApp() {
        appVisible.value = true
        session?.stop()
    }

    fun resume() {
        appVisible.value = false
    }
}

@SuppressLint("MissingPermission") // Started only once BLUETOOTH_CONNECT is granted (see BudsEventReceiver).
class LiveBatteryService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var work: Job? = null
    private var address: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val target = intent?.getStringExtra(LiveBattery.EXTRA_ADDRESS) ?: address
        val device = target?.let {
            runCatching { getSystemService(BluetoothManager::class.java)?.adapter?.getRemoteDevice(it) }.getOrNull()
        }
        if (target == null || device == null || !LiveBattery.wanted(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        LiveBattery.running = target
        val shown = ConnectNotifier.shown(this, target)
        val name = shown?.name ?: runCatching { if (Build.VERSION.SDK_INT >= 30) device.alias else device.name }.getOrNull() ?: "Earbuds"
        val status = shown?.status ?: OnePlusQuick.Status(emptyMap(), null)
        ServiceCompat.startForeground(
            this, ConnectNotifier.id(target),
            ConnectNotifier.build(this, target, name, status, at = shown?.at ?: System.currentTimeMillis()),
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0,
        )
        if (address == target && work?.isActive == true) return START_NOT_STICKY
        address = target
        work?.cancel()
        work = scope.launch { follow(target, name, device) }
        return START_NOT_STICKY
    }

    private suspend fun follow(target: String, name: String, device: android.bluetooth.BluetoothDevice) = kotlinx.coroutines.coroutineScope {
        val session = OnePlusSession(this, background = true)
        LiveBattery.session = session
        // Hold the link only while Cadence is off screen; the app's own link covers the rest.
        launch {
            LiveBattery.appVisible.collect { visible -> if (visible) session.stop() else session.start(device) }
        }
        // If the earbuds can't be reached (back in the case, another app holding them), try again
        // now and then, gently, rather than giving up or hammering them.
        launch {
            session.state.map { it.link == ControlLink.Unavailable }.distinctUntilChanged().collect { lost ->
                if (lost && !LiveBattery.appVisible.value) {
                    delay(90_000)
                    if (!LiveBattery.appVisible.value) session.retry()
                }
            }
        }
        session.state
            .map { st -> if (st.link == ControlLink.Ready && st.synced && st.battery.isNotEmpty()) st.battery to st.noise else null }
            .distinctUntilChanged()
            .collect { pair ->
                val (battery, noise) = pair ?: return@collect
                val shown = ConnectNotifier.shown(this@LiveBatteryService, target)
                // The earbuds only report the case while a bud is in it: keep its last known level.
                val merged = (shown?.status?.battery?.filterKeys { it == Pod.Case } ?: emptyMap()) + battery
                ConnectNotifier.post(this@LiveBatteryService, target, shown?.name ?: name, OnePlusQuick.Status(merged, noise ?: shown?.status?.noise))
            }
    }

    override fun onDestroy() {
        LiveBattery.session?.stop()
        LiveBattery.session = null
        val was = address
        LiveBattery.running = null
        scope.cancel()
        // Leave the notification as an ordinary one (it can be swiped away again), with the last levels.
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
        if (was != null) {
            ConnectNotifier.shown(this, was)?.let { ConnectNotifier.post(this, was, it.name, it.status, at = it.at) }
        }
        super.onDestroy()
    }
}
