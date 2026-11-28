package com.itayvak.iknowwhy.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import com.itayvak.iknowwhy.R
import com.itayvak.iknowwhy.ui.formatDuration

/**
 * The "live activity" for a running session: an ongoing notification with a ticking timer.
 * On Android 16+ it asks to be promoted to a Live Update (status-bar chip, top of the shade,
 * lock screen) and shows a progress bar toward the planned time. Turns red once over plan.
 */
class SessionNotifier(private val context: Context) {

    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.session_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.session_channel_description)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)

        // High importance so the over-plan alert pops up as a banner and vibrates once.
        val alertChannel = NotificationChannel(
            ALERT_CHANNEL_ID,
            context.getString(R.string.over_alert_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.over_alert_channel_description)
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 250, 120, 250)
            setShowBadge(false)
        }
        manager.createNotificationChannel(alertChannel)
    }

    /**
     * Shows or refreshes the timer. [plannedMillis] is null for quick opens, which have no plan.
     * While [running] is false (screen off) the clock is frozen instead of ticking.
     */
    fun show(packageName: String, appLabel: String, elapsedMillis: Long, plannedMillis: Long?, running: Boolean) {
        if (!manager.areNotificationsEnabled()) return
        val over = isOverPlan(elapsedMillis, plannedMillis)
        val res = context.resources

        val text = when {
            plannedMillis == null -> context.getString(R.string.session_no_plan)
            over -> context.getString(
                R.string.session_over_plan,
                formatDuration(res, plannedMillis)
            )
            else -> context.getString(R.string.session_planned, formatDuration(res, plannedMillis))
        }

        val builder = Notification.Builder(context, CHANNEL_ID)
            // The status-bar chip's color is up to the system, so "over plan" is shown by its icon
            // (? becomes !) and, on Android 16, by overtime text in place of the timer (below).
            .setSmallIcon(if (over) R.drawable.ic_stat_over else R.drawable.ic_stat_session)
            .setContentTitle(appLabel)
            .setContentText(text)
            .setColor(if (over) COLOR_OVER else COLOR_NORMAL)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            // The timer starts at "now - elapsed", so it reads the session time and ticks on its own.
            .setWhen(System.currentTimeMillis() - elapsedMillis)
            .setShowWhen(true)
            .setUsesChronometer(running)

        if (!running) builder.setSubText(context.getString(R.string.session_paused, formatDuration(res, elapsedMillis)))

        context.packageManager.getLaunchIntentForPackage(packageName)?.let { launch ->
            builder.setContentIntent(
                PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            builder.setRequestPromotedOngoing(true)
            if (plannedMillis != null) builder.setStyle(progressStyle(elapsedMillis, plannedMillis))
            if (over && plannedMillis != null) builder.setShortCriticalText(overtimeLabel(elapsedMillis - plannedMillis))
        }

        manager.notify(NOTIFICATION_ID, builder.build())
    }

    fun hide() {
        manager.cancel(NOTIFICATION_ID)
        manager.cancel(ALERT_NOTIFICATION_ID)
    }

    /** One-time nudge the moment a session passes its plan: a banner and a short vibration. */
    fun alertOverPlan(appLabel: String, plannedMillis: Long) {
        if (!manager.areNotificationsEnabled()) return
        val res = context.resources
        val notification = Notification.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_over)
            .setContentTitle(context.getString(R.string.over_alert_title))
            .setContentText(context.getString(R.string.over_alert_text, formatDuration(res, plannedMillis), appLabel))
            .setColor(COLOR_OVER)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setTimeoutAfter(ALERT_TIMEOUT_MILLIS)
            .build()
        manager.notify(ALERT_NOTIFICATION_ID, notification)
    }

    /** Bar toward the plan; once over, a red segment shows the overtime. */
    private fun progressStyle(elapsedMillis: Long, plannedMillis: Long): Notification.ProgressStyle {
        val plannedSec = (plannedMillis / 1000).toInt().coerceAtLeast(1)
        val elapsedSec = (elapsedMillis / 1000).toInt()
        val over = elapsedSec > plannedSec
        val segments = buildList {
            add(Notification.ProgressStyle.Segment(plannedSec).setColor(if (over) COLOR_OVER else COLOR_NORMAL))
            if (over) add(Notification.ProgressStyle.Segment(elapsedSec - plannedSec).setColor(COLOR_OVER))
        }
        return Notification.ProgressStyle()
            .setStyledByProgress(true)
            .setProgressSegments(segments)
            .setProgress(elapsedSec)
    }

    companion object {
        private const val CHANNEL_ID = "session_timer"
        private const val NOTIFICATION_ID = 1
        private const val ALERT_CHANNEL_ID = "over_plan_alert"
        private const val ALERT_NOTIFICATION_ID = 2
        private const val ALERT_TIMEOUT_MILLIS = 10_000L

        private const val COLOR_NORMAL = 0xFF7B6CE0.toInt() // app violet, readable on light and dark
        private const val COLOR_OVER = 0xFFE5484D.toInt()   // red once over plan

        fun isOverPlan(elapsedMillis: Long, plannedMillis: Long?): Boolean =
            plannedMillis != null && elapsedMillis > plannedMillis

        /**
         * Overtime for the status-bar chip, e.g. "+3m" or "+1h05m". Kept under 7 characters so the
         * chip always shows it whole. Rounds up, so the first second over already reads "+1m".
         */
        fun overtimeLabel(overMillis: Long): String {
            val minutes = ((overMillis + 59_999) / 60_000).coerceAtLeast(1)
            val hours = minutes / 60
            return when {
                hours == 0L -> "+${minutes}m"
                hours < 10 -> "+${hours}h%02dm".format(minutes % 60)
                else -> "+${hours}h" // "+10h05m" would be 7 characters, too long for the chip
            }
        }
    }
}
