package com.shayor.cadence.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shayor.cadence.ui.components.CadenceButton
import com.shayor.cadence.ui.components.EmptyArt
import com.shayor.cadence.ui.components.EmptyState
import com.shayor.cadence.ui.components.LocalReveal
import com.shayor.cadence.ui.components.RevealOrder
import com.shayor.cadence.ui.components.reveal
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.shayor.cadence.ui.theme.Cadence

/** Calm full-screen step for the states before the app can work: permission, Bluetooth off, none. */
@Composable
fun GateScreen(title: String, body: String, action: String?, onAction: () -> Unit, quiet: Boolean = false) {
    val c = Cadence.colors
    CompositionLocalProvider(LocalReveal provides remember { RevealOrder() }) {
        com.shayor.cadence.ui.components.GlassBackdrop()
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            EmptyState(
                art = if (quiet) EmptyArt.PairQuiet else EmptyArt.Pair,
                title = title,
                body = body,
                artSize = 180.dp,
            )
            Spacer(Modifier.weight(1.2f))
            if (action != null) CadenceButton(action, onAction, Modifier.fillMaxWidth().reveal())
        }
    }
}
