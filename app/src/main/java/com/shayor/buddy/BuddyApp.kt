package com.shayor.buddy

import android.Manifest
import android.app.Activity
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
import com.shayor.buddy.ui.screens.PairSheet
import com.shayor.buddy.ui.theme.BuddyTheme
import com.shayor.buddy.ui.theme.Palettes
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shayor.buddy.data.BtStatus
import com.shayor.buddy.data.rememberPairAction
import com.shayor.buddy.ui.BuddyViewModel
import com.shayor.buddy.ui.screens.GateScreen
import com.shayor.buddy.ui.screens.HomeScreen

@Composable
fun BuddyApp(vm: BuddyViewModel = viewModel(), demo: Boolean = false) {
    val paletteIndex by vm.palette.collectAsStateWithLifecycle()
    BuddyTheme(Palettes.all[paletteIndex.coerceIn(Palettes.all.indices)]) {
        BuddyContent(vm, demo)
    }
}

@Composable
private fun BuddyContent(vm: BuddyViewModel, demo: Boolean) {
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
    // Android 12+: Buddy's own sheet (needs "Nearby devices"). Older versions would need location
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
            BtStatus.Ready -> HomeScreen(vm, onPair = pair, onOpenSettings = openBluetoothSettings)

            BtStatus.NeedsPermission -> GateScreen(
                title = "Your sound, beautifully connected.",
                body = "Buddy needs Bluetooth access to see your earbuds, their battery and how they're connected.",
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
                title = "Bluetooth is resting.",
                body = "Turn it on and Buddy will find your earbuds.",
                action = "Turn on Bluetooth",
                onAction = {
                    runCatching { enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
                        .onFailure { openBluetoothSettings() }
                },
            )

            BtStatus.Unsupported -> GateScreen(
                title = "No Bluetooth here.",
                body = "This device doesn't have Bluetooth, so there's nothing for Buddy to talk to.",
                action = null,
                onAction = {},
            )
        }
    }
}

private fun Context.open(intent: Intent) {
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
