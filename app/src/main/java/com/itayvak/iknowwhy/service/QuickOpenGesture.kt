package com.itayvak.iknowwhy.service

/**
 * The hidden quick-open gesture: a second finger touching the gate while its content is still
 * fading in. Pure logic so it can be unit tested.
 */
object QuickOpenGesture {

    /** How long the gate's text takes to fade in, and so how long the gesture is accepted. */
    const val WINDOW_MILLIS = 500L

    fun matches(pointerCount: Int, millisSinceShown: Long): Boolean =
        pointerCount >= 2 && millisSinceShown in 0..WINDOW_MILLIS
}
