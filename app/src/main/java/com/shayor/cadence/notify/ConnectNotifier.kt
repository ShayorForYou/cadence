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
 * The earbuds' notification, drawn as glass. It appears when they connect, with battery for each
 * earbud and the case, and stays until it's swiped away or they disconnect. Its four noise buttons
 * change the mode on the spot, and its round button reads the levels again (see
 * [BudsActionReceiver]).
 *
 * It is an ordinary notification: nothing keeps running behind it (holding the earbuds' one control
 * link all day would lock other apps out and cost battery). So the levels are as of the last read,
 * and it says when that was. Reads happen on connect, on any tap, on refresh, and continuously
 * while Cadence is open (see CadenceViewModel).
 */
object ConnectNotifier {
    const val CHANNEL = "connect_summary"
    const val KEY_ENABLED = "connect_notice"
    const val ACTION_MODE = "com.shayor.cadence.notify.SET_MODE"
    const val EXTRA_ADDRESS = "address"
    const val EXTRA_MODE = "mode"

    const val ACTION_REFRESH = "com.shayor.cadence.notify.REFRESH"

    /** What the notification last showed for a pair of earbuds, and when it was read, kept so a tap can redraw it. */
    data class Shown(val name: String, val status: OnePlusQuick.Status, val at: Long)

    private fun key(address: String) = "notif_shown_$address"

    private fun remember(context: Context, address: String, name: String, status: OnePlusQuick.Status, at: Long) {
        fun level(pod: Pod) = status.battery[pod]?.let { "${it.percent}:${if (it.charging) 1 else 0}" } ?: "-"
        val line = listOf(level(Pod.Left), level(Pod.Right), level(Pod.Case), status.noise?.name ?: "-", at.toString(), name).joinToString("|")
        context.getSharedPreferences("cadence", Context.MODE_PRIVATE).edit().putString(key(address), line).apply()
    }

    fun shown(context: Context, address: String): Shown? {
        val line = context.getSharedPreferences("cadence", Context.MODE_PRIVATE).getString(key(address), null) ?: return null
        val parts = line.split("|", limit = 6)
        if (parts.size < 6) return null
        fun level(text: String) = text.split(":").takeIf { it.size == 2 }
            ?.let { (p, c) -> p.toIntOrNull()?.let { com.shayor.cadence.data.oneplus.Level(it, c == "1") } }
        val battery = listOf(Pod.Left, Pod.Right, Pod.Case).zip(parts.take(3)).mapNotNull { (pod, t) -> level(t)?.let { pod to it } }.toMap()
        return Shown(parts[5], OnePlusQuick.Status(battery, NoiseMode.entries.firstOrNull { it.name == parts[3] }), parts[4].toLongOrNull() ?: 0L)
    }

    /** True while the earbuds' notification is in the shade (not swiped away). */
    fun isShowing(context: Context, address: String): Boolean =
        runCatching {
            context.getSystemService(NotificationManager::class.java)?.activeNotifications?.any { it.id == id(address) } == true
        }.getOrDefault(false)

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

    fun id(address: String) = 4200 + (address.hashCode() and 0xFFF)

    @android.annotation.SuppressLint("MissingPermission") // canPost() is checked first.
    /**
     * Shows (or redraws) the notification. [at] is when [status] was read from the earbuds (keep the
     * old time when redrawing old levels); [working] marks a tap still on its way to the earbuds;
     * [note] is a line under the noise buttons saying why one didn't take.
     */
    fun post(
        context: Context,
        address: String,
        name: String,
        status: OnePlusQuick.Status,
        note: String? = null,
        working: String? = null,
        at: Long = System.currentTimeMillis(),
    ) {
        if (!canPost(context)) return
        NotificationManagerCompat.from(context).notify(id(address), build(context, address, name, status, note, working, at))
    }

    /** The notification itself, for [post] and for the live battery service's startForeground. */
    fun build(
        context: Context,
        address: String,
        name: String,
        status: OnePlusQuick.Status,
        note: String? = null,
        working: String? = null,
        at: Long = System.currentTimeMillis(),
    ): android.app.Notification {
        ensureChannel(context)
        val live = LiveBattery.running == address
        remember(context, address, name, status, at)
        // The accent tuned for the shade's light or dark look, exactly as the app does.
        val night = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val picked = context.getSharedPreferences("cadence", Context.MODE_PRIVATE).getInt("accent", Accents.Default.toArgb())
        val colors = buildColors(androidx.compose.ui.graphics.Color(picked), night)
        val accent = colors.accent.toArgb()
        val charge = 0xFF4FC27E.toInt()
        val low = 0xFFD9826F.toInt()
        val quiet = ContextCompat.getColor(context, R.color.notif_quiet)

        val left = status.battery[Pod.Left]
        val right = status.battery[Pod.Right]
        val case = status.battery[Pod.Case]
        fun pct(p: Int?) = p?.let { "$it%" } ?: "–"
        // Collapsed, room is tight: the % sign drops to a smaller size, so the noise mode keeps its full name.
        fun mini(p: Int?): CharSequence = p?.let {
            android.text.SpannableString("$it%").apply {
                setSpan(android.text.style.RelativeSizeSpan(0.72f), length - 1, length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        } ?: "–"
        fun tone(l: com.shayor.cadence.data.oneplus.Level?) = when {
            l?.charging == true -> charge
            l != null && l.percent <= 20 -> low
            else -> accent
        }
        val time = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(at))
        val summary = buildList {
            add("L ${pct(left?.percent)}")
            add("R ${pct(right?.percent)}")
            if (case != null) add("Case ${pct(case.percent)}")
            status.noise?.let { add(shortName(it)) }
        }.joinToString(" · ")

        val refresh = PendingIntent.getBroadcast(
            context, (address + "refresh").hashCode(),
            Intent(context, BudsActionReceiver::class.java).setAction(ACTION_REFRESH).putExtra(EXTRA_ADDRESS, address),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val big = RemoteViews(context.packageName, R.layout.notification_status).apply {
            setTextViewText(R.id.title_value, name)
            setOnClickPendingIntent(R.id.refresh, refresh)
            // Live, it's always current: no need to ask.
            setViewVisibility(R.id.refresh, if (live) View.GONE else View.VISIBLE)
            setInt(R.id.refresh, "setColorFilter", quiet)
            data class Tile(val level: com.shayor.cadence.data.oneplus.Level?, val col: Int, val value: Int, val bar: Int, val note: Int, val bolt: Int, val label: String)
            val tiles = listOf(
                Tile(left, R.id.left_col, R.id.left_value, R.id.left_bar, R.id.left_note, R.id.left_bolt, "Left"),
                Tile(right, R.id.right_col, R.id.right_value, R.id.right_bar, R.id.right_note, R.id.right_bolt, "Right"),
                Tile(case, R.id.case_col, R.id.case_value, R.id.case_bar, R.id.case_note, R.id.case_bolt, "Case"),
            )
            for (t in tiles) {
                if (t.label == "Case" && t.level == null) {
                    setViewVisibility(t.col, View.GONE)
                    continue
                }
                setViewVisibility(t.col, View.VISIBLE)
                setTextViewText(t.value, pct(t.level?.percent))
                setProgressBar(t.bar, 100, t.level?.percent ?: 0, false)
                setTextViewText(t.note, t.label)
                setContentDescription(t.col, "${t.label} ${pct(t.level?.percent)}" + if (t.level?.charging == true) ", charging" else "")
                setViewVisibility(t.bolt, if (t.level?.charging == true) View.VISIBLE else View.GONE)
                setInt(t.bolt, "setColorFilter", charge)
                if (Build.VERSION.SDK_INT >= 31) setColorStateList(t.bar, "setProgressTintList", ColorStateList.valueOf(tone(t.level)))
            }
            // Noise control: the current (or just-tapped) mode rests under a piece of glass, in the accent.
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
                // The current mode's name takes the accent, on its glass; the rest stay quiet.
                if (current) setTextColor(label, accent)
                setInt(button, "setBackgroundResource", if (current) R.drawable.notif_lens else 0)
                setInt(icon, "setColorFilter", if (current) accent else quiet)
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
            setTextViewText(R.id.as_of, working ?: if (live) "Live · updates as your earbuds change" else "Battery as of $time · tap ↻ to update")
        }

        val small = RemoteViews(context.packageName, R.layout.notification_compact).apply {
            setTextViewText(R.id.left_mini, mini(left?.percent))
            setTextViewText(R.id.right_mini, mini(right?.percent))
            if (case != null) {
                setViewVisibility(R.id.case_mini_group, View.VISIBLE)
                setTextViewText(R.id.case_mini, mini(case.percent))
            } else {
                setViewVisibility(R.id.case_mini_group, View.GONE)
            }
            val mode = status.noise
            if (mode != null) {
                setImageViewResource(R.id.mode_mini_icon, mode.notifIcon())
                setInt(R.id.mode_mini_icon, "setColorFilter", accent)
                setTextViewText(R.id.mode_mini_label, shortName(mode))
            } else {
                setTextViewText(R.id.mode_mini_label, "–")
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
            .setSubText(working ?: if (note != null) "Not changed" else if (live) "Live" else "Connected")
            // The header's time is when the levels were read, so how fresh they are is always in view.
            .setWhen(at)
            .setShowWhen(true)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(small)
            .setCustomBigContentView(big)
            .setContentIntent(open)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            // Stays until it's swiped away (or the earbuds leave); opening Cadence from it keeps it.
            .setAutoCancel(false)
            // Live, it's the service's notification and stays while the earbuds are connected.
            .setOngoing(live)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
        return builder.build()
    }
}
