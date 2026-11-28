package com.shayor.buddy.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shayor.buddy.ui.components.AppTile
import com.shayor.buddy.ui.components.PillButton
import com.shayor.buddy.ui.components.reveal
import com.shayor.buddy.ui.theme.Buddy

/** Full-screen moment for the states before the app can work: permission, Bluetooth off, no Bluetooth. */
@Composable
fun GateScreen(title: String, body: String, action: String?, onAction: () -> Unit) {
    val c = Buddy.colors
    Box(Modifier.fillMaxSize().background(c.background)) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            AppTile(Modifier.reveal(0), size = 88.dp)
            Spacer(Modifier.height(36.dp))
            Text(title, style = MaterialTheme.typography.displayMedium, color = c.text, textAlign = TextAlign.Center, modifier = Modifier.reveal(1))
            Spacer(Modifier.height(12.dp))
            Text(body, style = MaterialTheme.typography.bodyLarge, color = c.textDim, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 8.dp).reveal(2))
            Spacer(Modifier.weight(1.3f))
            if (action != null) PillButton(action, onAction, Modifier.fillMaxWidth().reveal(3))
        }
    }
}
