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
 * The earbuds' notification. It appears when they connect, with battery for each earbud and the
 * case, and stays until it's swiped away or they disconnect. Its four noise buttons change the
 * mode on the spot (see [BudsActionReceiver]). It is an ordinary notification: nothing keeps
 * running behind it, so what it shows is as of the last connect or tap.
 */
object ConnectNotifier {
    const val CHANNEL = "connect_summary"
    const val KEY_ENABLED = "connect_notice"
    const val ACTION_MODE = "com.shayor.cadence.notify.SET_MODE"
    const val EXTRA_ADDRESS = "address"
    const val EXTRA_MODE = "mode"

    /** What the notification last showed for a pair of earbuds, kept so a tap can redraw it. */
    data class Shown(val name: String, val status: OnePlusQuick.Status)

    private fun key(address: String) = "notif_shown_$address"

    private fun remember(context: Context, address: String, name: String, status: OnePlusQuick.Status) {
        fun level(pod: Pod) = status.battery[pod]?.let { "${it.percent}:${if (it.charging) 1 else 0}" } ?: "-"
        val line = listOf(level(Pod.Left), level(Pod.Right), level(Pod.Case), status.noise?.name ?: "-", name).joinToString("|")
        context.getSharedPreferences("cadence", Context.MODE_PRIVATE).edit().putString(key(address), line).apply()
    }

    fun shown(context: Context, address: String): Shown? {
        val line = context.getSharedPreferences("cadence", Context.MODE_PRIVATE).getString(key(address), null) ?: return null
        val parts = line.split("|", limit = 5)
        if (parts.size < 5) return null
        fun level(text: String) = text.split(":").takeIf { it.size == 2 }
            ?.let { (p, c) -> p.toIntOrNull()?.let { com.shayor.cadence.data.oneplus.Level(it, c == "1") } }
        val battery = listOf(Pod.Left, Pod.Right, Pod.Case).zip(parts.take(3)).mapNotNull { (pod, t) -> level(t)?.let { pod to it } }.toMap()
        return Shown(parts[4], OnePlusQuick.Status(battery, NoiseMode.entries.firstOrNull { it.name == parts[3] }))
    }

    /** Takes the notification down (the earbuds disconnected). */
    fun cancel(context: Context, address: String) {
        NotificationManagerCompat.from(context).cancel(id(address))
    }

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
            NotificationChannel(CHANNEL, "Connected earbuds", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Battery and noise control while your earbuds are connected."
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
    }

    private fun id(address: String) = 4200 + (address.hashCode() and 0xFFF)
    /** Icon colour for a mode that isn't on: readable on a light or a dark shade. */
    private const val QUIET = 0xFF8A9096.toInt()

    @android.annotation.SuppressLint("MissingPermission") // canPost() is checked first.
    /**
     * Shows (or redraws) the notification. [working] marks a tap still on its way to the earbuds;
     * [note] is a line under the noise buttons saying why one didn't take.
     */
    fun post(context: Context, address: String, name: String, status: OnePlusQuick.Status, note: String? = null, working: Boolean = false) {
        if (!canPost(context)) return
        ensureChannel(context)
        remember(context, address, name, status)
        // The accent tuned for the shade's light or dark look, exactly as the app does.
        val night = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val picked = context.getSharedPreferences("cadence", Context.MODE_PRIVATE).getInt("accent", Accents.Default.toArgb())
        val colors = buildColors(androidx.compose.ui.graphics.Color(picked), night)
        val accent = colors.accent.toArgb()
        val onAccent = colors.onAccent.toArgb()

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
            // Noise control: four buttons, the current (or just-tapped) mode filled with the accent.
            val modes = listOf(
                Triple(NoiseMode.Cancelling, R.id.mode_anc, R.id.mode_anc_icon to R.id.mode_anc_label),
                Triple(NoiseMode.Adaptive, R.id.mode_adaptive, R.id.mode_adaptive_icon to R.id.mode_adaptive_label),
                Triple(NoiseMode.Transparency, R.id.mode_transparency, R.id.mode_transparency_icon to R.id.mode_transparency_label),
                Triple(NoiseMode.Off, R.id.mode_off, R.id.mode_off_icon to R.id.mode_off_label),
            )
            for ((mode, button, parts) in modes) {
                val (icon, label) = parts
                val current = mode == status.noise
                setTextViewText(label, shortName(mode))
                if (Build.VERSION.SDK_INT >= 31) {
                    // A filled accent disc for the current mode; a quiet grey one for the rest.
                    setInt(icon, "setBackgroundResource", if (current) R.drawable.notif_mode_bg_on else R.drawable.notif_mode_bg)
                    setColorStateList(icon, "setBackgroundTintList", if (current) ColorStateList.valueOf(accent) else null)
                    setInt(icon, "setColorFilter", if (current) onAccent else QUIET)
                } else {
                    setInt(icon, "setColorFilter", if (current) accent else QUIET)
                }
                setContentDescription(button, mode.title + if (current) ", on" else "")
                setOnClickPendingIntent(
                    button,
                    PendingIntent.getBroadcast(
                        context, (address + mode.name).hashCode(),
                        Intent(context, BudsActionReceiver::class.java).setAction(ACTION_MODE)
                            .putExtra(EXTRA_ADDRESS, address).putExtra(EXTRA_MODE, mode.name),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    ),
                )
            }
            if (note == null) {
                setViewVisibility(R.id.mode_note, View.GONE)
            } else {
                setViewVisibility(R.id.mode_note, View.VISIBLE)
                setTextViewText(R.id.mode_note, note)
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
            .setSubText(if (working) "Switching…" else if (note != null) "Not changed" else "Connected")
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomBigContentView(big)
            .setContentIntent(open)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            // Stays until it's swiped away (or the earbuds leave); opening Cadence from it keeps it.
            .setAutoCancel(false)
            .setOngoing(false)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
        NotificationManagerCompat.from(context).notify(id(address), builder.build())
    }
}
