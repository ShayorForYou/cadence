package com.shayor.cadence.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * A soft two-note chime, left then right, through whatever is playing audio: if both notes are
 * heard in the right ears, the earbuds are connected and both channels work. Synthesised on the
 * spot (no sound file), about a second long, at a gentle level on the media stream.
 */
object SoundCheck {
    private const val RATE = 44_100

    /** Plays the chime; [onSide] is told "left" then "right" as each note starts. */
    suspend fun play(onSide: (left: Boolean) -> Unit) = withContext(Dispatchers.Default) {
        val note = 0.42
        val gap = 0.12
        val total = ((note * 2 + gap) * RATE).toInt()
        val pcm = ShortArray(total * 2) // stereo, interleaved
        fun tone(startSec: Double, freq: Double, left: Boolean) {
            val start = (startSec * RATE).toInt()
            val n = (note * RATE).toInt()
            for (i in 0 until n) {
                val t = i.toDouble() / RATE
                // Soft bell: quick attack, gentle exponential fade, a touch of the octave.
                val env = (1 - exp(-t * 180)) * exp(-t * 6.5)
                val s = (sin(2 * PI * freq * t) + 0.25 * sin(2 * PI * freq * 2 * t)) * env * 0.28
                val v = (s * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                val idx = (start + i) * 2 + if (left) 0 else 1
                if (idx < pcm.size) pcm[idx] = v
            }
        }
        tone(0.0, 659.25, left = true)          // E5, left
        tone(note + gap, 880.0, left = false)   // A5, right

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            withContext(Dispatchers.Main) { onSide(true) }
            delay(((note + gap) * 1000).toLong())
            withContext(Dispatchers.Main) { onSide(false) }
            delay((note * 1000).toLong() + 150)
        } finally {
            runCatching { track.stop() }
            track.release()
        }
    }
}
