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
            .setSmallIcon(R.drawable.ic_stat_session)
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
        }

        manager.notify(NOTIFICATION_ID, builder.build())
    }

    fun hide() = manager.cancel(NOTIFICATION_ID)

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

        private const val COLOR_NORMAL = 0xFF7B6CE0.toInt() // app violet, readable on light and dark
        private const val COLOR_OVER = 0xFFE5484D.toInt()   // red once over plan

        fun isOverPlan(elapsedMillis: Long, plannedMillis: Long?): Boolean =
            plannedMillis != null && elapsedMillis > plannedMillis
    }
}
