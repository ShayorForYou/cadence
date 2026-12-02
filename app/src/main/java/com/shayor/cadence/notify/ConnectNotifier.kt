package com.shayor.cadence.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.shayor.cadence.MainActivity
import com.shayor.cadence.R
import com.shayor.cadence.data.oneplus.NoiseMode
import com.shayor.cadence.data.oneplus.OnePlusQuick
import com.shayor.cadence.data.oneplus.Pod
import com.shayor.cadence.ui.theme.Accents
import com.shayor.cadence.ui.theme.buildColors

/**
 * The short summary shown when the earbuds connect: battery for each earbud and the case, and
 * the current noise mode. It dismisses itself after a few seconds; nothing keeps running in the
 * background.
 */
object ConnectNotifier {
    const val CHANNEL = "connect_summary"
    const val KEY_ENABLED = "connect_notice"
    private const val TIMEOUT_MS = 12_000L

    private fun NoiseMode.notifIcon() = when (this) {
        NoiseMode.Cancelling -> R.drawable.ic_mode_anc
        NoiseMode.Adaptive -> R.drawable.ic_mode_adaptive
        NoiseMode.Transparency -> R.drawable.ic_mode_transparency
        NoiseMode.Off -> R.drawable.ic_mode_off
    }

    /** The same names as the app (NoiseMode.title), each clear on its own. */
    fun shortName(mode: NoiseMode) = mode.title

    fun canPost(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    fun enabled(context: Context): Boolean =
        context.getSharedPreferences("cadence", Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true) && canPost(context)

    private fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        // Re-creating an existing channel only updates its name and description, never the user's choices.
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "When earbuds connect", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "A short summary of battery and noise mode."
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
    }

    private fun id(address: String) = 4200 + (address.hashCode() and 0xFFF)

    @android.annotation.SuppressLint("MissingPermission") // canPost() is checked first.
    fun post(context: Context, address: String, name: String, status: OnePlusQuick.Status) {
        if (!canPost(context)) return
        ensureChannel(context)
        // The accent tuned for the shade's light or dark look, exactly as the app does.
        val night = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val picked = context.getSharedPreferences("cadence", Context.MODE_PRIVATE).getInt("accent", Accents.Default.toArgb())
        val accent = buildColors(androidx.compose.ui.graphics.Color(picked), night).accent.toArgb()

        val left = status.battery[Pod.Left]
        val right = status.battery[Pod.Right]
        val case = status.battery[Pod.Case]
        fun pct(p: Int?) = p?.let { "$it%" } ?: "–"
        val summary = buildList {
            add("L ${pct(left?.percent)}")
            add("R ${pct(right?.percent)}")
            if (case != null) add("Case ${pct(case.percent)}")
            status.noise?.let { add(shortName(it)) }
        }.joinToString(" · ")

        val big = RemoteViews(context.packageName, R.layout.notification_status).apply {
            setTextViewText(R.id.title_value, name)
            setTextViewText(R.id.left_value, pct(left?.percent))
            setProgressBar(R.id.left_bar, 100, left?.percent ?: 0, false)
            setTextViewText(R.id.left_note, if (left?.charging == true) "Charging" else "Left")
            setTextViewText(R.id.right_value, pct(right?.percent))
            setProgressBar(R.id.right_bar, 100, right?.percent ?: 0, false)
            setTextViewText(R.id.right_note, if (right?.charging == true) "Charging" else "Right")
            if (case != null) {
                setViewVisibility(R.id.case_col, View.VISIBLE)
                setTextViewText(R.id.case_value, pct(case.percent))
                setProgressBar(R.id.case_bar, 100, case.percent, false)
                setTextViewText(R.id.case_note, if (case.charging) "Case · charging" else "Case")
            } else {
                setViewVisibility(R.id.case_col, View.GONE)
            }
            // Noise control is shown, not offered: the earbuds take changes from one app at a time,
            // so the mode is changed in Cadence, not from the shade.
            val mode = status.noise
            if (mode == null) {
                setViewVisibility(R.id.mode_row, View.GONE)
            } else {
                setViewVisibility(R.id.mode_row, View.VISIBLE)
                setImageViewResource(R.id.mode_icon, mode.notifIcon())
                setInt(R.id.mode_icon, "setColorFilter", accent)
                if (Build.VERSION.SDK_INT >= 31) {
                    setColorStateList(R.id.mode_icon, "setBackgroundTintList", ColorStateList.valueOf((accent and 0x00FFFFFF) or 0x2E000000))
                }
                setTextViewText(R.id.mode_value, shortName(mode))
                setContentDescription(R.id.mode_row, "Noise control: ${mode.title}")
            }
            if (Build.VERSION.SDK_INT >= 31) {
                val tint = ColorStateList.valueOf(accent)
                for (bar in intArrayOf(R.id.left_bar, R.id.right_bar, R.id.case_bar)) {
                    setColorStateList(bar, "setProgressTintList", tint)
                }
            }
        }

        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_buds)
            .setColor(accent)
            .setContentTitle(name)
            .setContentText(summary)
            .setSubText("Connected")
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomBigContentView(big)
            .setContentIntent(open)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setTimeoutAfter(TIMEOUT_MS)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
        NotificationManagerCompat.from(context).notify(id(address), builder.build())
    }
}
