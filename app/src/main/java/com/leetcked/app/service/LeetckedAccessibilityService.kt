package com.leetcked.app.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.leetcked.app.LeetckedApplication
import com.leetcked.app.R
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class LeetckedAccessibilityService : AccessibilityService() {
    private val container get() = (application as LeetckedApplication).container
    private var serviceScope: CoroutineScope? = null
    private var overlay: BlockingOverlayManager? = null
    private var foregroundPackage: String? = null
    private val meteringDay = MutableStateFlow<Pair<java.time.LocalDate, String>?>(null)

    private suspend fun meter(day: java.time.LocalDate, pkg: String) {
        var last = SystemClock.elapsedRealtime()
        // Track the last write locally while DataStore and Room propagate the update.
        var remaining = container.restrictions.state.value.remainingFor(pkg)
        try {
            while (remaining > 0) {
                delay(minOf(remaining, 5000L))
                val now = SystemClock.elapsedRealtime()
                withContext(NonCancellable) {
                    container.chargeUsage(pkg, day, now - last)
                    remaining -= now - last
                    last = now
                }
            }
        } finally {
            val tail = SystemClock.elapsedRealtime() - last
            if (remaining > 0 && tail > 0) withContext(NonCancellable) { container.chargeUsage(pkg, day, tail) }
        }
    }
    private var lastEventTime = 0L
    private var lastFallbackTime = -10_000L
    private var wakeJob: Job? = null
    private val video by lazy { YouTubeGuard(this) }
    private var exitJob: Job? = null
    private var homeDeadline = 0L
    private var lastExit = -5000L
    private var pinned = emptySet<Int>()
    private var receiverRegistered = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    wakeJob?.cancel()
                    meteringDay.value = null
                    cancelExit()
                    video.hide()
                    overlay?.remove()
                }
                Intent.ACTION_USER_PRESENT, Intent.ACTION_SCREEN_ON -> {
                    wakeJob?.cancel()
                    wakeJob = serviceScope?.launch {
                        delay(180)
                        container.restrictions.refresh()
                        reconcile()
                    }
                }
            }
        }
    }

    override fun onServiceConnected() {
        serviceScope?.cancel()
        overlay?.remove()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        serviceScope = scope
        overlay = BlockingOverlayManager(
            context = this,
            scope = scope,
            clock = container.clock,
            verify = container::verify,
            navigateHome = ::returnHome,
            startBypass = container::startBypass,
        )
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
            receiverRegistered = true
        }
        container.setServiceConnected(true)
        container.refresh()
        scope.launch { meteringDay.collectLatest { day -> if (day != null) meter(day.first, day.second) } }
        scope.launch { container.restrictions.state.collect { reconcile() } }
        scope.launch { container.apps.apps.collect { reconcile() } }
        scope.launch {
            container.verification.state.collect {
                overlay?.updateVerification(it)
                reconcile()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            if (event.windowChanges and AccessibilityEvent.WINDOWS_CHANGE_REMOVED != 0) {
                video.forget(event.windowId)
            }
            updateVideo()
            return
        }
        val packageName = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        if (packageName == YOUTUBE) {
            video.observe(event.windowId)
            updateVideo()
            if (event.windowId in pinned) return
        }
        // Recents may resume an existing task without another window-state event.
        // Only a selected app can reassert itself via an interaction. Never use
        // event text, source nodes or coordinates, or dismiss on a background scroll.
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> Unit
            AccessibilityEvent.TYPE_VIEW_FOCUSED,
            AccessibilityEvent.TYPE_VIEW_CLICKED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                val state = container.restrictions.state.value
                if (!state.pending || packageName !in state.selectedPackages ||
                    overlay?.isShowing == true || packageName == this.packageName
                ) return
            }
            else -> return
        }
        if (packageName == this.packageName) {
            // The overlay itself can emit window-state events. The app Activity is a real foreground change.
            if (event.className?.toString() == "com.leetcked.app.MainActivity") {
                cancelExit()
                meteringDay.value = null
                foregroundPackage = null
                overlay?.remove()
            }
            return
        }
        val now = SystemClock.uptimeMillis()
        if (packageName != YOUTUBE) {
            // Retain the independent verification panel only for the expected Home transition.
            if (now < homeDeadline && packageName == Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME).resolveActivity(packageManager)?.packageName
            ) {
                exitJob?.cancel()
                reconcile()
                return
            }
            cancelExit()
        }
        if (packageName == foregroundPackage && overlay?.isShowing == true && now - lastEventTime < 100) return
        foregroundPackage = packageName
        lastEventTime = now
        reconcile()
    }

    private fun cancelExit() {
        homeDeadline = 0
        exitJob?.cancel()
        exitJob = null
    }

    private fun interactive() = getSystemService(PowerManager::class.java)?.isInteractive == true &&
        getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == false

    private fun updateVideo() {
        val state = container.restrictions.state.value
        val active = state.pending && state.remainingFor(YOUTUBE) == 0L && YOUTUBE in state.selectedPackages && interactive()
        pinned = video.sync(if (active) runCatching { windows }.getOrDefault(emptyList()) else emptyList(), active)
    }

    private fun videoFocused() = interactive() && foregroundPackage == YOUTUBE &&
        container.restrictions.shouldBlock(YOUTUBE) && runCatching {
            windows.any { video.owns(it.id) && it.isFocused && !it.isInPictureInPictureMode }
        }.getOrDefault(false)

    private fun exitVideo(): Boolean {
        if (exitJob?.isActive == true) return true
        val now = SystemClock.uptimeMillis()
        if (now - lastExit < 2500) return false
        lastExit = now
        homeDeadline = now + 2400
        exitJob = serviceScope?.launch {
            // A task transition can report its package before focus settles.
            delay(110)
            if (!videoFocused()) {
                exitJob = null
                reconcile()
                return@launch
            }
            // Back may already leave YouTube. Never dispatch Home into another app.
            performGlobalAction(GLOBAL_ACTION_BACK)
            delay(180)
            if (videoFocused()) performGlobalAction(GLOBAL_ACTION_HOME)
            delay(300)
            exitJob = null
            reconcile()
        }
        return true
    }

    override fun onInterrupt() {
        cancelExit()
        video.hide()
        meteringDay.value = null
        foregroundPackage = null
        overlay?.remove()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        releaseResources()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        releaseResources()
        super.onDestroy()
    }

    private fun reconcile() {
        val blocking = overlay ?: return
        updateVideo()
        val packageName = foregroundPackage
        val current = container.restrictions.state.value
        meteringDay.value = if (packageName != null && current.pending && interactive() &&
            packageName in current.selectedPackages && current.remainingFor(packageName) > 0 &&
            container.apps.app(packageName) != null
        ) current.today to packageName else null
        if (packageName == null || getSystemService(PowerManager::class.java)?.isInteractive != true ||
            getSystemService(KeyguardManager::class.java)?.isKeyguardLocked != false
        ) {
            blocking.remove()
            return
        }

        try {
            if (!container.restrictions.shouldBlock(packageName)) {
                cancelExit()
                val state = container.restrictions.state.value
                val solvedId = state.completion?.submissionId
                val solved = state.submissions.firstOrNull { it.id == solvedId }
                blocking.allowAccess(packageName, solved, celebrate = state.completion != null)
                return
            }

            val app = container.apps.app(packageName)
            if (app == null) {
                blocking.remove()
                return
            }
            val state = container.restrictions.state.value
            if (packageName == YOUTUBE && !blocking.isShowing && exitVideo()) return
            blocking.show(packageName, app, state.bypassUsedToday, container.verification.state.value)
        } catch (error: CancellationException) {
            throw error
        } catch (_: RuntimeException) {
            blocking.remove()
            // If an OEM rejects the overlay, use Home once and keep system navigation available.
            val now = SystemClock.uptimeMillis()
            if (now - lastFallbackTime >= 2_000) {
                lastFallbackTime = now
                returnHome()
                Toast.makeText(this, R.string.overlay_fallback, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun returnHome() {
        cancelExit()
        meteringDay.value = null
        foregroundPackage = null
        overlay?.remove()
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    private fun releaseResources() {
        cancelExit()
        video.hide()
        if (serviceScope == null && !receiverRegistered) return
        if (receiverRegistered) {
            unregisterReceiver(screenReceiver)
            receiverRegistered = false
        }
        overlay?.remove()
        overlay = null
        serviceScope?.cancel()
        serviceScope = null
        meteringDay.value = null
        foregroundPackage = null
        container.setServiceConnected(false)
    }
}
