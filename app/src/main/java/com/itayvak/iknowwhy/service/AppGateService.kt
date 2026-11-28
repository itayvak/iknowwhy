package com.itayvak.iknowwhy.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.font.createFontFamilyResolver
import com.itayvak.iknowwhy.R
import com.itayvak.iknowwhy.data.AppRepository
import com.itayvak.iknowwhy.data.GateAnswers
import com.itayvak.iknowwhy.ui.theme.GoogleSansFamily
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Watches foreground-window changes, gates tracked apps behind "Are you sure?", and times the
 * session that follows each confirmed open.
 */
class AppGateService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var repository: AppRepository
    private lateinit var overlay: OverlayController
    private lateinit var gate: GateState

    private val session = SessionTracker()
    private var sessionEventId: Deferred<Long>? = null
    private var checkpointJob: Job? = null
    private lateinit var notifier: SessionNotifier
    private var notifierJob: Job? = null
    private var sessionLabel = ""
    private var sessionPlannedMillis: Long? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    session.pause(now())
                    saveSessionProgress()
                    refreshNotification()
                }
                // With a lock screen, time resumes on unlock; without one, as soon as the screen is on.
                Intent.ACTION_USER_PRESENT -> resumeSession()
                Intent.ACTION_SCREEN_ON ->
                    if (!getSystemService(KeyguardManager::class.java).isKeyguardLocked) resumeSession()
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        repository = AppRepository.get(this)
        overlay = OverlayController(this)
        gate = GateState(::isIgnored)
        notifier = SessionNotifier(this)
        // Fetch Google Sans now so the gate never draws its first frame in the fallback font.
        scope.launch { runCatching { createFontFamilyResolver(this@AppGateService).preload(GoogleSansFamily) } }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        val className = event.className?.toString()
        // Only a real app screen (an Activity) means the user switched apps. Overlays, popups and
        // dialogs drawn over the current app - our own gate, or another app's floating window such
        // as a notification island reacting to the session timer - must not end the session.
        if (!isActivity(packageName, className)) {
            Log.d(TAG, "ignored window $packageName/$className")
            return
        }

        val decision = gate.onForeground(packageName, repository.trackedApps.value)
        Log.d(TAG, "foreground $packageName/$className -> $decision")
        if (session.isActive && gate.allowedPackage != session.packageName) {
            Log.d(TAG, "session for ${session.packageName} ended: left for $packageName")
            endSession()
        }

        when (decision) {
            GateState.Decision.Keep -> Unit
            GateState.Decision.Hide -> overlay.hide()
            is GateState.Decision.Show -> overlay.show(
                title = repository.gateTitle.value.trim().ifEmpty { getString(R.string.gate_title) },
                appLabel = labelFor(decision.packageName),
                onConfirm = ::onConfirm,
                onQuickOpen = { onConfirm(null) },
                onDecline = ::onDecline
            )
        }
    }

    /** [answers] is null when the user chose Quick open. */
    private fun onConfirm(answers: GateAnswers?) {
        val confirmed = gate.confirm()
        overlay.hide()
        if (confirmed != null) startSession(confirmed, answers)
    }

    private fun onDecline() {
        gate.dismiss()
        overlay.hide()
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    private fun startSession(packageName: String, answers: GateAnswers?) {
        endSession()
        sessionEventId = repository.logOpenAsync(packageName, answers)
        session.start(packageName, now())
        Log.d(TAG, "session for $packageName started")
        sessionLabel = labelFor(packageName)
        sessionPlannedMillis = answers?.intendedMinutes?.let { it * 60_000L }
        startNotifierTicker()
        // Periodic saves so a killed service loses at most one interval of session time.
        checkpointJob = scope.launch {
            while (isActive) {
                delay(CHECKPOINT_INTERVAL_MILLIS)
                saveSessionProgress()
            }
        }
    }

    private fun resumeSession() {
        if (!session.isActive || session.isRunning) return
        session.resume(now())
        startNotifierTicker()
    }

    /**
     * Keeps the live timer current: the clock ticks on its own, but the progress bar and the
     * switch to red need refreshes. Wakes exactly when the plan runs out so red is on time.
     */
    private fun startNotifierTicker() {
        notifierJob?.cancel()
        notifierJob = scope.launch {
            while (isActive && session.isRunning) {
                refreshNotification()
                val remaining = sessionPlannedMillis?.let { it - session.elapsed(now()) }
                delay(if (remaining != null && remaining in 1 until NOTIFICATION_REFRESH_MILLIS) remaining + 50 else NOTIFICATION_REFRESH_MILLIS)
            }
        }
    }

    private fun refreshNotification() {
        val packageName = session.packageName ?: return
        notifier.show(packageName, sessionLabel, session.elapsed(now()), sessionPlannedMillis, session.isRunning)
    }

    private fun saveSessionProgress() {
        val eventId = sessionEventId ?: return
        if (session.isActive) repository.saveSessionDuration(eventId, session.elapsed(now()))
    }

    private fun endSession() {
        checkpointJob?.cancel()
        checkpointJob = null
        notifierJob?.cancel()
        notifierJob = null
        if (session.isActive) notifier.hide()
        val total = session.end(now()) ?: return
        sessionEventId?.let { repository.saveSessionDuration(it, total) }
        sessionEventId = null
    }

    private fun now() = SystemClock.elapsedRealtime()

    private val activityCache = HashMap<String, Boolean>()

    /**
     * Whether [className] is one of [packageName]'s activities (cached; looked up once per class).
     * Only works for packages visible to us: launchable apps and the home screen (see <queries>).
     */
    private fun isActivity(packageName: String, className: String?): Boolean {
        if (className == null) return false
        return activityCache.getOrPut("$packageName/$className") {
            try {
                packageManager.getActivityInfo(ComponentName(packageName, className), 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
    }

    /** Windows that shouldn't count as "leaving" or "entering" an app. */
    private fun isIgnored(packageName: String): Boolean {
        if (packageName == SYSTEM_UI) return true
        val imm = getSystemService(InputMethodManager::class.java)
        return imm.enabledInputMethodList.any { it.packageName == packageName }
    }

    private fun labelFor(packageName: String): String = try {
        packageManager.getApplicationInfo(packageName, 0).loadLabel(packageManager).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        packageName
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (::overlay.isInitialized) {
            overlay.hide()
            endSession()
            unregisterReceiver(screenReceiver)
        }
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "IKW-gate"
        const val SYSTEM_UI = "com.android.systemui"
        const val CHECKPOINT_INTERVAL_MILLIS = 30_000L
        const val NOTIFICATION_REFRESH_MILLIS = 5_000L
    }
}
