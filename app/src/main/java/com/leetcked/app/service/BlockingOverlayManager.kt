package com.leetcked.app.service

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.leetcked.app.R
import com.leetcked.app.domain.Submission
import com.leetcked.app.domain.VerificationResult
import com.leetcked.app.domain.VerificationUiState
import com.leetcked.app.platform.InstalledApp
import java.time.Clock
import java.time.Duration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class BlockingOverlayManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val clock: Clock,
    private val verify: () -> Unit,
    private val navigateHome: () -> Unit,
    private val startBypass: suspend () -> Boolean,
) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private var overlay: Overlay? = null
    private var ticker: Job? = null
    private var success: Job? = null
    private var emergencyStart: Job? = null
    private var verification = VerificationUiState()

    val isShowing: Boolean get() = overlay?.root?.isAttachedToWindow == true

    fun show(packageName: String, app: InstalledApp?, bypassUsed: Boolean, state: VerificationUiState) {
        verification = state
        val existing = overlay
        if (existing?.packageName == packageName && success?.isActive != true) {
            existing.bypassUsed = bypassUsed
            existing.update()
            return
        }
        remove()
        val next = Overlay(packageName, app, bypassUsed)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = context.getString(R.string.app_name)
        }
        requireNotNull(windows).addView(next.root, params)
        overlay = next
        next.registerBack()
        next.animateEntry()
        next.update()
        ticker = scope.launch {
            while (isActive) {
                next.update()
                delay(250)
            }
        }
    }

    fun updateVerification(state: VerificationUiState) {
        verification = state
        val displayed = overlay ?: return
        displayed.update()
    }

    fun allowAccess(packageName: String, solution: Submission?, celebrate: Boolean) {
        val displayed = overlay ?: return
        if (displayed.packageName != packageName || !celebrate || !displayed.verificationRequested) {
            remove()
            return
        }
        val accepted = solution ?: (verification.result as? VerificationResult.Verified)?.submission
        if (success?.isActive == true) {
            accepted?.let(displayed::showAcceptedProblem)
            return
        }
        displayed.showSuccess(accepted)
        success = scope.launch {
            delay(750)
            remove()
        }
    }

    fun remove() {
        ticker?.cancel()
        success?.cancel()
        emergencyStart?.cancel()
        success = null
        val previous = overlay ?: return
        overlay = null
        previous.unregisterBack()
        runCatching { windows?.removeViewImmediate(previous.root) }
    }

    private inner class Overlay(
        val packageName: String,
        app: InstalledApp?,
        var bypassUsed: Boolean,
    ) {
        val root = BlockingRoot(context).apply { onBack = navigateHome }
        private val title = label(context.getString(R.string.overlay_locked, app?.label ?: context.getString(R.string.overlay_app_fallback)), 30, PrimaryText, true)
        private val detail = label(context.getString(R.string.overlay_requirement), 16, SecondaryText)
        private val progress = label(context.getString(R.string.overlay_progress), 14, Accent, true).apply {
            typeface = Typeface.create("monospace", Typeface.NORMAL)
        }
        private val feedback = label("", 14, ErrorColor).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            visibility = View.GONE
        }
        private val spinner = ProgressBar(context).apply {
            indeterminateTintList = ColorStateList.valueOf(Accent)
            visibility = View.GONE
        }
        private val verifyButton = button(R.string.overlay_verify, Accent, Background) {
            localError = null
            verificationRequested = true
            verify()
        }
        private val emergencyButton = button(R.string.overlay_emergency, Background, SecondaryText) { showEmergency() }
        private val emergencyPanel = column().apply { visibility = View.GONE }
        private val confirmButton = button(R.string.overlay_emergency_confirm, Accent, Background) { confirmEmergency() }
        private val homeButton = button(R.string.overlay_home, Surface, PrimaryText, navigateHome)
        private val appIcon = ImageView(context).apply {
            val drawable = app?.icon
            setImageDrawable(drawable?.constantState?.newDrawable()?.mutate() ?: drawable)
            if (drawable == null) setImageResource(R.drawable.brand_mark)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            contentDescription = null
        }
        private var confirmAfter = 0L
        private var localError: String? = null
        private var celebrating = false
        private var backDispatcher: OnBackInvokedDispatcher? = null
        private var backCallback: OnBackInvokedCallback? = null
        var verificationRequested = false

        init {
            root.setBackgroundColor(Background)
            val scroll = ScrollView(context).apply {
                isFillViewport = true
                clipToPadding = false
            }
            val body = column().apply {
                gravity = Gravity.CENTER
                setPadding(dp(28), dp(24), dp(28), dp(24))
            }
            body.addView(appIcon, LinearLayout.LayoutParams(dp(56), dp(56)))
            body.addView(title, row(14))
            body.addView(label(context.getString(R.string.overlay_tagline), 16, SecondaryText), row(3))
            body.addView(progress, row(24))
            body.addView(detail, row(8))
            body.addView(spinner, LinearLayout.LayoutParams(dp(28), dp(28)).apply { topMargin = dp(12) })
            body.addView(feedback, row(10))
            body.addView(verifyButton, row(20))
            body.addView(homeButton, row(8))
            body.addView(emergencyButton, row(8))

            emergencyPanel.addView(
                label(context.getString(R.string.overlay_emergency_explanation), 15, SecondaryText),
                row(12),
            )
            emergencyPanel.addView(confirmButton, row(10))
            emergencyPanel.addView(button(R.string.overlay_emergency_cancel, Surface, PrimaryText) {
                emergencyPanel.visibility = View.GONE
                emergencyButton.visibility = View.VISIBLE
            }, row(8))
            body.addView(emergencyPanel, row(0))

            scroll.addView(body, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_HORIZONTAL))
            root.addView(scroll, FrameLayout.LayoutParams(-1, -1))
            ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }

        fun animateEntry() {
            // Keep the opaque touch barrier in place throughout the reveal.
            appIcon.scaleX = .72f
            appIcon.scaleY = .72f
            appIcon.animate().scaleX(1f).scaleY(1f)
                .setInterpolator(android.view.animation.OvershootInterpolator(1.6f))
                .setDuration(320).start()
            title.translationY = dp(10).toFloat()
            title.animate().translationY(0f).setDuration(230).start()
        }

        fun registerBack() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                root.findOnBackInvokedDispatcher()?.let { dispatcher ->
                    val callback = OnBackInvokedCallback(navigateHome)
                    dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY, callback)
                    backDispatcher = dispatcher
                    backCallback = callback
                }
            }
            root.requestFocus()
        }

        fun unregisterBack() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                backCallback?.let { backDispatcher?.unregisterOnBackInvokedCallback(it) }
            }
        }

        fun update() {
            if (celebrating) return
            val cooldown = verification.cooldownUntil?.let {
                val remaining = Duration.between(clock.instant(), it)
                if (remaining.isNegative) 0 else remaining.seconds + if (remaining.nano == 0) 0 else 1
            } ?: 0
            verifyButton.text = when {
                verification.inProgress -> context.getString(R.string.overlay_verifying)
                cooldown > 0 -> context.getString(R.string.overlay_retry, formatWait(cooldown))
                else -> context.getString(R.string.overlay_verify)
            }
            verifyButton.isEnabled = !verification.inProgress && cooldown == 0L
            spinner.visibility = if (verification.inProgress) View.VISIBLE else View.GONE
            val message = localError ?: if (verificationRequested) verificationMessage() else null
            if (feedback.text.toString() != message.orEmpty()) feedback.text = message
            feedback.visibility = if (message == null) View.GONE else View.VISIBLE
            if (emergencyPanel.isVisible) {
                val seconds = ((confirmAfter - SystemClock.elapsedRealtime() + 999) / 1000).coerceAtLeast(0)
                confirmButton.isEnabled = seconds == 0L && emergencyStart?.isActive != true
                confirmButton.text = if (seconds == 0L) context.getString(R.string.overlay_emergency_confirm)
                else context.getString(R.string.overlay_emergency_countdown, seconds)
            }
        }

        fun showSuccess(solution: Submission?) {
            celebrating = true
            title.setText(R.string.overlay_unlocked)
            progress.setTextColor(Success)
            if (solution == null) progress.setText(R.string.overlay_unlocked) else showAcceptedProblem(solution)
            progress.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            detail.visibility = View.GONE
            feedback.visibility = View.GONE
            spinner.visibility = View.GONE
            verifyButton.visibility = View.GONE
            emergencyButton.visibility = View.GONE
            emergencyPanel.visibility = View.GONE
            appIcon.setImageResource(R.drawable.brand_mark)
            appIcon.scaleX = .8f
            appIcon.scaleY = .8f
            appIcon.animate().scaleX(1f).scaleY(1f).setDuration(240).start()
        }

        fun showAcceptedProblem(solution: Submission) {
            val format = if (solution.simulated) R.string.overlay_completed_simulated else R.string.overlay_completed
            progress.text = context.getString(format, solution.title)
        }

        private fun verificationMessage(): String? = when (val result = verification.result) {
            VerificationResult.NoQualifyingSubmission -> context.getString(R.string.overlay_empty)
            VerificationResult.UsernameChanged -> context.getString(R.string.overlay_username_changed)
            is VerificationResult.Failed -> result.error.message
            else -> null
        }

        private fun showEmergency() {
            if (bypassUsed) {
                localError = context.getString(R.string.overlay_bypass_used)
            } else {
                localError = null
                confirmAfter = SystemClock.elapsedRealtime() + 5_000
                emergencyPanel.visibility = View.VISIBLE
                emergencyButton.visibility = View.GONE
            }
            update()
        }

        private fun confirmEmergency() {
            if (SystemClock.elapsedRealtime() < confirmAfter || emergencyStart?.isActive == true) return
            emergencyStart = scope.launch {
                try {
                    if (!startBypass()) {
                        localError = context.getString(R.string.overlay_bypass_used)
                        emergencyPanel.visibility = View.GONE
                        emergencyButton.visibility = View.VISIBLE
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    localError = context.getString(R.string.overlay_bypass_error)
                }
            }
        }
    }

    private fun button(resource: Int, fill: Int, ink: Int, action: () -> Unit): TextView =
        label(context.getString(resource), 15, ink, true).apply {
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            minHeight = dp(48)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = RippleDrawable(
                ColorStateList.valueOf(0x33808899),
                GradientDrawable().apply {
                    setColor(fill)
                    cornerRadius = dp(12).toFloat()
                },
                null,
            )
            setOnClickListener { action() }
            accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(
                    host: View,
                    info: android.view.accessibility.AccessibilityNodeInfo,
                ) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = android.widget.Button::class.java.name
                }
            }
        }

    private fun column() = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
    }

    private fun label(value: String, size: Int, ink: Int, bold: Boolean = false) = TextView(context).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(ink)
        gravity = Gravity.CENTER
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun row(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }
    private fun dp(value: Int) = (value * context.resources.displayMetrics.density + .5f).toInt()

    private fun formatWait(seconds: Long): String = when {
        seconds < 60 -> "${seconds}s"
        seconds < 3_600 -> "${seconds / 60}m ${seconds % 60}s"
        else -> "${seconds / 3_600}h ${seconds / 60 % 60}m"
    }

    private companion object {
        val Background = Color.rgb(13, 15, 18)
        val Surface = Color.rgb(27, 31, 38)
        val Accent = Color.rgb(255, 161, 22)
        val PrimaryText = Color.rgb(245, 247, 250)
        val SecondaryText = Color.rgb(156, 163, 175)
        val ErrorColor = Color.rgb(248, 113, 113)
        val Success = Color.rgb(52, 211, 153)
    }
}

private class BlockingRoot(context: Context) : FrameLayout(context) {
    var onBack: (() -> Unit)? = null

    init {
        isFocusableInTouchMode = true
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onBack?.invoke()
        return true
    }
}
