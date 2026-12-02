package com.shayor.cadence

import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Hardware volume keys adjust media (the earbuds), not the ringer.
        volumeControlStream = AudioManager.STREAM_MUSIC
        setContent {
            CadenceApp(demo = intent.getBooleanExtra("demo", false))
        }
    }
}
