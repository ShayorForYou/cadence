package com.shayor.buddy.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shayor.buddy.ui.components.AmbientBackground
import com.shayor.buddy.ui.components.EarbudsArt
import com.shayor.buddy.ui.components.PillButton
import com.shayor.buddy.ui.components.rememberLoopClock
import com.shayor.buddy.ui.components.reveal
import com.shayor.buddy.ui.theme.Buddy

/** Full-screen moment for the states before the app can work: permission, Bluetooth off, no Bluetooth. */
@Composable
fun GateScreen(title: String, body: String, action: String?, onAction: () -> Unit) {
    val breath = rememberLoopClock(active = true, periodMillis = 7_000)
    val glow = remember { mutableFloatStateOf(0.6f) }
    Box(Modifier.fillMaxSize()) {
        AmbientBackground(glow = glow, breath = breath)
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp),
        ) {
            Spacer(Modifier.weight(1f))
            EarbudsArt(lifted = true, breath = breath, modifier = Modifier.fillMaxWidth().height(260.dp).reveal(0))
            Spacer(Modifier.height(40.dp))
            Text("BUDDY", style = MaterialTheme.typography.labelSmall, color = Buddy.TextFaint, modifier = Modifier.reveal(1))
            Spacer(Modifier.height(14.dp))
            Text(title, style = MaterialTheme.typography.displayMedium, modifier = Modifier.reveal(1))
            Spacer(Modifier.height(14.dp))
            Text(body, style = MaterialTheme.typography.bodyLarge, color = Buddy.TextDim, modifier = Modifier.reveal(2))
            Spacer(Modifier.weight(1f))
            if (action != null) PillButton(action, onAction, Modifier.fillMaxWidth().reveal(3))
        }
    }
}
