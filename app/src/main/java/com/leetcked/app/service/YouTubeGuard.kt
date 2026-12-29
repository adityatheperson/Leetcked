package com.leetcked.app.service

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.graphics.Rect
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.TextView

internal const val YOUTUBE = "com.google.android.youtube"

/** Match only IDs reported directly by YouTube. Never request a window root or node. */
internal class YouTubeGuard(service: AccessibilityService) {
    private val ids = mutableSetOf<Int>()
    private val manager = service.getSystemService(WindowManager::class.java)
    private val cover = TextView(service).apply {
        text = "YouTube locked · Drag to dismiss"
        gravity = Gravity.CENTER
        setBackgroundColor(0xff14171c.toInt())
        setTextColor(0xffffa116.toInt())
    }
    private var bounds: Rect? = null

    fun observe(id: Int) {
        if (id >= 0) ids.add(id)
    }

    fun owns(id: Int) = id in ids

    fun forget(id: Int) { ids.remove(id) }

    fun sync(windows: List<AccessibilityWindowInfo>, locked: Boolean): Set<Int> {
        val players = windows.filter { it.id in ids && it.isInPictureInPictureMode }
        val rect = Rect()
        if (locked) players.firstOrNull()?.getBoundsInScreen(rect)
        if (rect.isEmpty) hide() else if (rect != bounds) {
            val layout = WindowManager.LayoutParams(
                rect.width(), rect.height(), WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.OPAQUE,
            ).apply {
                gravity = Gravity.TOP or Gravity.LEFT
                // PiP bounds are screen-relative, including the status bar.
                if (android.os.Build.VERSION.SDK_INT >= 30) setFitInsetsTypes(0)
                x = rect.left
                y = rect.top
                title = "Leetcked video cover"
            }
            try {
                if (bounds == null) manager?.addView(cover, layout) else manager?.updateViewLayout(cover, layout)
                bounds = rect
            } catch (_: RuntimeException) { hide() }
        }
        return players.map { it.id }.toSet()
    }

    fun hide() {
        if (bounds != null) runCatching { manager?.removeViewImmediate(cover) }
        bounds = null
    }
}
