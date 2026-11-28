package com.itayvak.iknowwhy.service

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.itayvak.iknowwhy.data.GateAnswers
import com.itayvak.iknowwhy.ui.GateOverlay
import com.itayvak.iknowwhy.ui.ResumeOffer
import com.itayvak.iknowwhy.ui.theme.IKnowWhyTheme

/** Adds / removes the full-screen gate window above whatever app is in front. */
class OverlayController(private val service: AccessibilityService) {

    private val windowManager = service.getSystemService(WindowManager::class.java)
    private var view: View? = null
    private var owner: OverlayLifecycleOwner? = null

    val isShowing: Boolean get() = view != null

    fun show(
        title: String,
        appLabel: String,
        resumeOffer: ResumeOffer?,
        onContinue: () -> Unit,
        onConfirm: (GateAnswers) -> Unit,
        onQuickOpen: () -> Unit,
        onDecline: () -> Unit
    ) {
        hide()

        val lifecycleOwner = OverlayLifecycleOwner()
        var shownAt = Long.MAX_VALUE
        var quickOpened = false
        // ComposeView is final, so a plain container catches the Back key and the quick-open gesture.
        val root = object : FrameLayout(service) {
            // Sees every touch before the form does, so a finger landing on a text field still counts.
            override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                if (!quickOpened &&
                    event.actionMasked == MotionEvent.ACTION_POINTER_DOWN &&
                    QuickOpenGesture.matches(event.pointerCount, event.eventTime - shownAt)
                ) {
                    quickOpened = true
                    onQuickOpen()
                    return true
                }
                return super.dispatchTouchEvent(event)
            }

            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.action == KeyEvent.ACTION_UP) onDecline()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            lifecycleOwner.attachTo(this)
            isFocusableInTouchMode = true
            addView(ComposeView(service).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setContent {
                    IKnowWhyTheme {
                        GateOverlay(
                            title = title,
                            appLabel = appLabel,
                            resumeOffer = resumeOffer,
                            onContinue = onContinue,
                            onConfirm = onConfirm,
                            onDecline = onDecline
                        )
                    }
                }
            })
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            // Shrink the window when the keyboard opens so the form can scroll above it.
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        lifecycleOwner.start()
        windowManager.addView(root, params)
        shownAt = SystemClock.uptimeMillis() // same clock as MotionEvent.eventTime
        root.requestFocus()
        view = root
        owner = lifecycleOwner
    }

    fun hide() {
        view?.let { runCatching { windowManager.removeView(it) } }
        owner?.stop()
        view = null
        owner = null
    }
}
