package com.futurecode.voicelockscreen.ui.afterlogin

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.graphics.PointF
import android.provider.Settings
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import androidx.core.view.doOnLayout
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.databinding.ViewTimeLockTutorialBinding
import com.futurecode.voicelockscreen.ui.custom.TimeDialView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * First-run coach mark for Time Lock setup.
 *
 * Step 1 loops a hand dragging the hour hand, then the minute hand, then sweeps both back
 * to where they started. Next (or a tap on the scrim) moves to step 2, which loops a double
 * tap on the dial centre. Got it / a tap ends the tutorial; Skip ends it at any time.
 *
 * The dial is driven with [TimeDialView.setPreviewAngles] only, so the selected time,
 * [TimeDialView.onTimeChanged] and the submit click are never triggered by the demo.
 */
internal class TimeLockTutorial(
    private val host: FrameLayout,
    private val dial: TimeDialView,
    private val scope: CoroutineScope,
    private val onPreviewTime: (hour: Int, minute: Int) -> Unit,
    private val onFinished: () -> Unit
) {
    private val binding = ViewTimeLockTutorialBinding.inflate(LayoutInflater.from(host.context), host, false)
    private val animated = Settings.Global.getFloat(
        host.context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
    ) != 0f
    /** Material fast-out-slow-in curve. */
    private val easing: TimeInterpolator = PathInterpolator(0.4f, 0f, 0.2f, 1f)
    private val density = host.resources.displayMetrics.density
    private val handPos = PointF()
    private var job: Job? = null
    private var step = 0
    private var done = false
    private var startHour = 0f
    private var startMinute = 0f

    fun start() {
        host.addView(binding.root, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        dial.isInteractive = false
        binding.root.setOnClickListener { advance() }
        binding.tutorialNext.setOnClickListener { advance() }
        binding.tutorialSkip.setOnClickListener { finish() }
        if (animated) {
            binding.root.alpha = 0f
            binding.root.animate().alpha(1f).setDuration(FADE_MS).start()
        }
        binding.root.doOnLayout { dial.doOnLayout { if (!done) showDragStep() } }
    }

    /** Ends without saving anything, e.g. from onDestroyView or on recreation. */
    fun cancel() {
        if (done) return
        done = true
        teardown()
        host.removeView(binding.root)
    }

    private fun advance() {
        if (step == 1) showTapStep() else finish()
    }

    private fun finish() {
        if (done) return
        done = true
        teardown()
        if (animated) {
            binding.root.animate().alpha(0f).setDuration(FADE_MS)
                .withEndAction { host.removeView(binding.root) }.start()
        } else {
            host.removeView(binding.root)
        }
        onFinished()
    }

    private fun teardown() {
        job?.cancel()
        job = null
        binding.tutorialHand.animate().cancel()
        binding.tutorialRipple.animate().cancel()
        binding.root.animate().cancel()
        binding.root.setOnClickListener(null)
        binding.root.isClickable = false
        dial.clearPreview()
        dial.isInteractive = true
        // Re-emit the real (default) time so the hint and readout chip are restored.
        dial.setTime(dial.selectedHour, dial.selectedMinute)
    }

    // ---------------------------------------------------------------- step 1: drag demo

    private fun showDragStep() {
        step = 1
        startHour = dial.hourAngle
        startMinute = dial.minuteAngle
        binding.tutorialCaption.setText(R.string.time_lock_tutorial_drag)
        binding.tutorialNext.setText(R.string.time_lock_tutorial_next)
        placeCaption()
        job?.cancel()
        if (!animated) {
            moveHandTo(target(startHour, TimeDialView.HOUR_HAND_UNITS))
            binding.tutorialHand.alpha = 1f
            return
        }
        job = scope.launch { while (true) dragDemo() }
    }

    private suspend fun dragDemo() {
        val hand = binding.tutorialHand
        val hourTo = startHour + HOUR_SWEEP
        val minuteTo = startMinute + MINUTE_SWEEP
        val rest = target(REST_ANGLE, REST_UNITS)
        moveHandTo(rest)
        tween(FADE_MS) { hand.alpha = it }

        glide(target(startHour, TimeDialView.HOUR_HAND_UNITS), 650)
        press()
        tween(1100) { f ->
            val angle = lerp(startHour, hourTo, f)
            dial.setPreviewAngles(angle, startMinute)
            moveHandTo(target(angle, TimeDialView.HOUR_HAND_UNITS))
            preview(angle, startMinute)
        }
        release()
        delay(250)

        glide(target(startMinute, TimeDialView.MINUTE_HAND_UNITS), 550)
        press()
        tween(1100) { f ->
            val angle = lerp(startMinute, minuteTo, f)
            dial.setPreviewAngles(hourTo, angle)
            moveHandTo(target(angle, TimeDialView.MINUTE_HAND_UNITS))
            preview(hourTo, angle)
        }
        release()
        delay(300)

        // Lift the finger away while both hands settle back on their default position.
        val from = PointF(handPos.x, handPos.y)
        tween(750) { f ->
            val h = lerp(hourTo, startHour, f)
            val m = lerp(minuteTo, startMinute, f)
            dial.setPreviewAngles(h, m)
            preview(h, m)
            moveHandTo(PointF(lerp(from.x, rest.x, f), lerp(from.y, rest.y, f)))
        }
        dial.clearPreview()
        preview(startHour, startMinute)
        tween(FADE_MS) { hand.alpha = 1f - it }
        delay(700)
    }

    // ---------------------------------------------------------------- step 2: tap demo

    private fun showTapStep() {
        step = 2
        job?.cancel()
        dial.clearPreview()
        preview(startHour, startMinute)
        binding.tutorialCaption.setText(R.string.time_lock_tutorial_tap)
        binding.tutorialNext.setText(R.string.time_lock_tutorial_got_it)
        binding.tutorialHand.scaleX = 1f
        binding.tutorialHand.scaleY = 1f
        if (!animated) {
            moveHandTo(target(0f, 0f))
            binding.tutorialHand.alpha = 1f
            return
        }
        job = scope.launch { while (true) tapDemo() }
    }

    private suspend fun tapDemo() {
        val hand = binding.tutorialHand
        if (hand.alpha < 1f) {
            moveHandTo(target(REST_ANGLE, REST_UNITS))
            val a = hand.alpha
            tween(FADE_MS) { hand.alpha = lerp(a, 1f, it) }
        }
        glide(target(0f, 0f), 600)
        repeat(2) {
            press()
            delay(90)
            release()
            delay(260)
        }
        delay(900)
        glide(target(REST_ANGLE, REST_UNITS * 0.7f), 450)
    }

    // ---------------------------------------------------------------- helpers

    /** Point on the dial (clockwise degrees from 12, dial units) in overlay coordinates. */
    private fun target(angle: Float, units: Float): PointF {
        val local = dial.dialPoint(angle, units)
        val d = IntArray(2)
        val o = IntArray(2)
        dial.getLocationInWindow(d)
        binding.root.getLocationInWindow(o)
        return PointF(local.x + d[0] - o[0], local.y + d[1] - o[1])
    }

    /** Puts the fingertip of the hand drawable exactly on [p]. */
    private fun moveHandTo(p: PointF) {
        val hand = binding.tutorialHand
        handPos.set(p)
        hand.pivotX = hand.width * TIP_X
        hand.pivotY = hand.height * TIP_Y
        hand.translationX = p.x - hand.width * TIP_X
        hand.translationY = p.y - hand.height * TIP_Y
    }

    private suspend fun glide(to: PointF, duration: Long) {
        val from = PointF(handPos.x, handPos.y)
        tween(duration) { f -> moveHandTo(PointF(lerp(from.x, to.x, f), lerp(from.y, to.y, f))) }
    }

    private suspend fun press() {
        val ripple = binding.tutorialRipple
        ripple.animate().cancel()
        ripple.translationX = handPos.x - ripple.width / 2f
        ripple.translationY = handPos.y - ripple.height / 2f
        ripple.scaleX = 0.3f
        ripple.scaleY = 0.3f
        ripple.alpha = 0.9f
        ripple.animate().scaleX(1.5f).scaleY(1.5f).alpha(0f).setDuration(480).setInterpolator(easing).start()
        val hand = binding.tutorialHand
        tween(140) { f -> lerp(1f, PRESSED_SCALE, f).let { hand.scaleX = it; hand.scaleY = it } }
    }

    private suspend fun release() {
        val hand = binding.tutorialHand
        tween(140) { f -> lerp(PRESSED_SCALE, 1f, f).let { hand.scaleX = it; hand.scaleY = it } }
    }

    private fun preview(hourAngle: Float, minuteAngle: Float) {
        val hour = Math.floorMod((hourAngle / 30f).roundToInt(), 12)
        val minute = Math.floorMod((minuteAngle / 6f).roundToInt(), 60)
        onPreviewTime(hour, minute)
    }

    /** Caption sits just under the dial, kept clear of the Skip / Next row on short screens. */
    private fun placeCaption() {
        val caption = binding.tutorialCaption
        caption.doOnLayout {
            val bottom = target(180f, 150f).y
            val maxY = binding.root.height - binding.tutorialActions.height - caption.height - 8 * density
            caption.translationY = minOf(bottom + 16 * density, maxY).coerceAtLeast(0f)
        }
    }

    private suspend fun tween(duration: Long, update: (Float) -> Unit) =
        suspendCancellableCoroutine { cont ->
            val animator = ValueAnimator.ofFloat(0f, 1f).apply {
                this.duration = duration
                interpolator = easing
                addUpdateListener { update(it.animatedValue as Float) }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (cont.isActive) cont.resume(Unit)
                    }
                })
            }
            cont.invokeOnCancellation {
                animator.removeAllUpdateListeners()
                animator.removeAllListeners()
                animator.cancel()
            }
            animator.start()
        }

    private fun lerp(a: Float, b: Float, f: Float) = a + (b - a) * f

    private companion object {
        /** Fingertip of ic_tutorial_hand as a fraction of its 48 x 54 viewport. */
        const val TIP_X = 18f / 48f
        const val TIP_Y = 3.5f / 54f
        const val HOUR_SWEEP = 120f
        const val MINUTE_SWEEP = 150f
        const val REST_ANGLE = 140f
        const val REST_UNITS = 175f
        const val PRESSED_SCALE = 0.88f
        const val FADE_MS = 220L
    }
}
