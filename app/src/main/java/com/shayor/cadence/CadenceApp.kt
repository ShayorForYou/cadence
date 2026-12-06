package com.shayor.cadence

import android.Manifest
import android.app.Activity
import android.app.UiModeManager
import androidx.compose.runtime.LaunchedEffect
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.shayor.cadence.ui.screens.PairSheet
import com.shayor.cadence.ui.theme.CadenceTheme
import com.shayor.cadence.ui.theme.ThemeMode
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shayor.cadence.data.BtStatus
import com.shayor.cadence.data.rememberPairAction
import com.shayor.cadence.ui.CadenceViewModel
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.shayor.cadence.ui.screens.GateScreen
import com.shayor.cadence.ui.screens.MainScreen

@Composable
fun CadenceApp(vm: CadenceViewModel = viewModel(), demo: Boolean = false) {
    val mode by vm.themeMode.collectAsStateWithLifecycle()
    val accent by vm.accent.collectAsStateWithLifecycle()
    // Tell Android the app's own light/dark choice, so the next launch screen matches it.
    val appContext = LocalContext.current.applicationContext
    LaunchedEffect(mode) {
        if (Build.VERSION.SDK_INT >= 31) {
            val night = when (mode) {
                ThemeMode.Light -> UiModeManager.MODE_NIGHT_NO
                ThemeMode.Dark -> UiModeManager.MODE_NIGHT_YES
                ThemeMode.Auto -> UiModeManager.MODE_NIGHT_AUTO
            }
            runCatching { appContext.getSystemService(UiModeManager::class.java)?.setApplicationNightMode(night) }
        }
    }
    val dark = when (mode) {
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
        ThemeMode.Auto -> isSystemInDarkTheme()
    }
    // Status and navigation bar icons follow the theme: dark icons on light themes.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CadenceTheme(Color(accent), dark) {
        // The launch intro plays once per launch, over the app as it loads; not again on rotation.
        var intro by rememberSaveable { mutableStateOf(true) }
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
            CadenceContent(vm, demo)
            if (intro) com.shayor.cadence.ui.components.Intro(onDone = { intro = false })
        }
    }
}

@Composable
private fun CadenceContent(vm: CadenceViewModel, demo: Boolean) {
    val context = LocalContext.current
    if (demo) androidx.compose.runtime.LaunchedEffect(Unit) { vm.enableDemo() }
    val status by vm.status.collectAsStateWithLifecycle()

    // Permission or Bluetooth may have changed while we were away.
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }
    LifecycleStartEffect(Unit) {
        vm.setForeground(true)
        onStopOrDispose { vm.setForeground(false) }
    }

    var askedPermission by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        askedPermission = true
        vm.refresh()
    }
    val enableLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        vm.refresh()
    }
    val openBluetoothSettings = { context.open(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
    // Android 12+: Cadence's own sheet (needs "Nearby devices"). Older versions would need location
    // permission to scan, so they use the system chooser instead.
    val systemPair = rememberPairAction(
        onDevice = vm::onPaired,
        onError = vm::notify,
        onUnavailable = openBluetoothSettings,
    )
    var showPairSheet by rememberSaveable { mutableStateOf(false) }
    val scanLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showPairSheet = true else systemPair()
    }
    val pair: () -> Unit = {
        when {
            Build.VERSION.SDK_INT < 31 -> systemPair()
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED -> showPairSheet = true
            else -> scanLauncher.launch(Manifest.permission.BLUETOOTH_SCAN)
        }
    }
    if (showPairSheet && status == BtStatus.Ready) {
        PairSheet(vm, onDismiss = { showPairSheet = false }, onOpenSettings = openBluetoothSettings)
    }

    AnimatedContent(
        targetState = status,
        transitionSpec = { fadeIn(tween(600, delayMillis = 150)) togetherWith fadeOut(tween(300)) },
        label = "gate",
    ) { state ->
        when (state) {
            BtStatus.Ready -> MainScreen(vm, onPair = pair, onOpenSettings = openBluetoothSettings)

            BtStatus.NeedsPermission -> GateScreen(
                title = "Your earbuds, simply.",
                body = "Cadence needs Bluetooth access to find your earbuds and adjust their settings.",
                action = "Allow Bluetooth",
                onAction = {
                    val permission = Manifest.permission.BLUETOOTH_CONNECT
                    val activity = context as? Activity
                    val blocked = askedPermission && activity != null &&
                        !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
                    if (blocked || Build.VERSION.SDK_INT < 31) {
                        context.open(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                        )
                    } else {
                        permissionLauncher.launch(permission)
                    }
                },
            )

            BtStatus.Off -> GateScreen(
                title = "Bluetooth is off",
                body = "Turn it on and Cadence will find your earbuds.",
                quiet = true,
                action = "Turn on Bluetooth",
                onAction = {
                    runCatching { enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
                        .onFailure { openBluetoothSettings() }
                },
            )

            BtStatus.Unsupported -> GateScreen(
                title = "No Bluetooth here",
                body = "This device doesn't have Bluetooth, so there's nothing for Cadence to talk to.",
                quiet = true,
                action = null,
                onAction = {},
            )
        }
    }
}

private fun Context.open(intent: Intent) {
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
