package com.dtsykunov.pause

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.Build
import android.os.CountDownTimer
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.Animation
import android.view.animation.ScaleAnimation
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.R as MaterialR
import com.google.android.material.color.MaterialColors
import com.dtsykunov.pause.databinding.OverlayInterventionBinding

/**
 * The full-screen "screen cover" shown over a paused app: a panel slides up to cover the
 * screen, a breathing circle pulses while a countdown runs, then the choice buttons appear.
 * The panel slides back down when dismissed.
 */
class InterventionOverlay(
    private val service: AccessibilityService,
    private val appLabel: String,
    private val attempts: Int,
    private val lastOpenedAt: Long?,
    private val seconds: Int,
    private val phrase: String,
    private val showTimer: Boolean,
    private val isReminder: Boolean = false,
    private val onOpenAnyway: () -> Unit,
    private val onClose: () -> Unit,
) {
    private val wm = service.getSystemService(AccessibilityService.WINDOW_SERVICE) as WindowManager
    // Material widgets require a Material theme on the inflating context; the bare service
    // context has none, so wrap it in the app theme.
    private val themedContext = ContextThemeWrapper(service, Prefs.palette(service).theme)
    private val binding = OverlayInterventionBinding.inflate(LayoutInflater.from(themedContext))
    private val segmented = Prefs.segmentedCountdown(service)

    var isShowing = false
        private set

    private var timer: CountDownTimer? = null
    private var removed = false
    private var dismissing = false

    fun show() {
        bindTexts()

        binding.closeButton.setOnClickListener { dismiss(onClose) }
        binding.openButton.setOnClickListener { dismiss(onOpenAnyway) }

        // Let the overlay handle the back key as "not now".
        binding.root.isFocusableInTouchMode = true
        binding.root.setOnKeyListener { _, keyCode, ev ->
            if (keyCode == KeyEvent.KEYCODE_BACK && ev.action == KeyEvent.ACTION_UP) {
                dismiss(onClose); true
            } else false
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            0,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP }

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val types = WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
            val top = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                wm.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(
                    WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout()
                ).top
            } else {
                insets.getInsetsIgnoringVisibility(types).top
            }
            view.setPadding(0, top, 0, 0)
            insets
        }

        wm.addView(binding.root, params)
        isShowing = true
        binding.root.requestFocus()

        // Cover the screen instantly so the app behind isn't briefly visible; ease the
        // content in rather than sliding the whole panel up.
        binding.content.alpha = 0f
        binding.content.post {
            if (removed || dismissing) return@post
            binding.content.animate().alpha(1f).setDuration(250).start()
            if (!segmented) startBreathing()
            startCountdown()
        }
    }

    private fun bindTexts() {
        val ctx = binding.root.context
        // A check-in interrupts an app the user is already in, so "Opening X" / "Open anyway" /
        // "Cancel" all misdescribe the choice, and there's no open attempt to count.
        binding.openingText.text = ctx.getString(
            if (isReminder) R.string.overlay_still_using else R.string.overlay_opening,
            appLabel,
        )
        binding.openButton.text =
            ctx.getString(if (isReminder) R.string.overlay_continue else R.string.overlay_open)
        binding.closeButton.text =
            ctx.getString(if (isReminder) R.string.overlay_leave else R.string.overlay_close)
        binding.attemptsText.visibility = if (isReminder) View.GONE else View.VISIBLE
        val sinceLast = lastOpenedAt?.let { System.currentTimeMillis() - it }?.takeIf { it >= 0 }
        binding.attemptsText.text = when {
            sinceLast != null && attempts <= 1 ->
                ctx.getString(R.string.overlay_last_opened_one, formatAgo(sinceLast))
            sinceLast != null ->
                ctx.getString(R.string.overlay_last_opened_many, formatAgo(sinceLast), attempts)
            attempts <= 1 -> ctx.getString(R.string.overlay_attempts_one)
            else -> ctx.getString(R.string.overlay_attempts_many, attempts)
        }
        binding.countdownText.text = seconds.toString()
        binding.countdownText.visibility = if (showTimer) View.VISIBLE else View.GONE
        if (segmented) {
            binding.breathCircle.visibility = View.GONE
            binding.segmentedCountdown.visibility = View.VISIBLE
            binding.segmentedCountdown.update(seconds, seconds)
            binding.countdownText.setTextColor(
                MaterialColors.getColor(binding.countdownText, MaterialR.attr.colorOnSurface)
            )
        }
        binding.breatheText.text = phrase
    }

    /** Compact elapsed time for "Last opened … ago": "45s", "10m", "3h", "2d". */
    private fun formatAgo(ms: Long): String {
        val sec = ms / 1000
        return when {
            sec < 60 -> "${sec}s"
            sec < 3600 -> "${sec / 60}m"
            sec < 86400 -> "${sec / 3600}h"
            else -> "${sec / 86400}d"
        }
    }

    private fun startBreathing() {
        val anim = ScaleAnimation(
            0.72f, 1f, 0.72f, 1f,
            Animation.RELATIVE_TO_SELF, 0.5f,
            Animation.RELATIVE_TO_SELF, 0.5f
        ).apply {
            // ~5s per phase => ~10s inhale/exhale cycle, a slow deep-breathing pace.
            duration = 5000
            repeatCount = Animation.INFINITE
            repeatMode = Animation.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
        }
        binding.breathCircle.startAnimation(anim)
    }

    private fun startCountdown() {
        val duration = seconds * 1000L
        val interval = if (showTimer || segmented) 1000L else duration
        timer = object : CountDownTimer(duration, interval) {
            override fun onTick(msLeft: Long) {
                val left = ((msLeft + 999L) / 1000L).toInt()
                if (showTimer) binding.countdownText.text = left.toString()
                if (segmented) binding.segmentedCountdown.update(left, seconds)
            }

            override fun onFinish() {
                if (showTimer) binding.countdownText.text = "0"
                if (segmented) binding.segmentedCountdown.update(0, seconds)
                binding.breathCircle.clearAnimation()
                revealButtons()
            }
        }.start()
    }

    private fun revealButtons() {
        binding.openButton.alpha = 0f
        binding.openButton.visibility = View.VISIBLE
        binding.openButton.animate().alpha(1f).setDuration(300).start()
    }

    /** Run [action] (onClose/onOpenAnyway) and start the dismiss animation, once only — the
     *  close button, open button, and back key all stay live during the slide-out, so without
     *  this guard a fast double-tap would double-record stats. */
    private fun dismiss(action: () -> Unit) {
        if (dismissing) return
        dismissing = true
        action()
        slideOutAndRemove()
    }

    private fun slideOutAndRemove() {
        timer?.cancel()
        binding.breathCircle.clearAnimation()
        val h = binding.panel.height.toFloat()
        binding.panel.animate()
            .translationY(h)
            .setDuration(360)
            .withEndAction { removeView() }
            .start()
    }

    /** Remove immediately without animation (e.g. when the service is shutting down). */
    fun dismissNow() {
        timer?.cancel()
        binding.breathCircle.clearAnimation()
        removeView()
    }

    private fun removeView() {
        if (removed) return
        removed = true
        isShowing = false
        try {
            wm.removeView(binding.root)
        } catch (_: Exception) {
        }
    }
}
