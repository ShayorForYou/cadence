package com.shayor.buddy

import android.graphics.Color
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.shayor.buddy.ui.theme.BuddyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // Hardware volume keys adjust media (the earbuds), not the ringer.
        volumeControlStream = AudioManager.STREAM_MUSIC
        setContent {
            BuddyTheme {
                BuddyApp(demo = intent.getBooleanExtra("demo", false))
            }
        }
    }
}
