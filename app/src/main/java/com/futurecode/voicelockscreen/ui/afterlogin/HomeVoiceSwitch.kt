package com.futurecode.voicelockscreen.ui.afterlogin

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.widget.Switch
import androidx.appcompat.widget.AppCompatCheckBox
import androidx.core.content.ContextCompat
import com.futurecode.voicelockscreen.R

/** Draws the reference pill inside the switch's full-height touch target. */
class HomeVoiceSwitch(context: Context, attrs: AttributeSet) : AppCompatCheckBox(context, attrs) {
    private val trackHeight = resources.getDimension(R.dimen.home_reference_switch_height)
    private val thumbRadius = resources.getDimension(R.dimen.home_reference_switch_thumb) / 2f
    private val thumbInset = (trackHeight - thumbRadius * 2f) / 2f
    private val track = requireNotNull(ContextCompat.getDrawable(context, R.drawable.bg_home_reference_track))
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.surfaceElevated)
    }
    private var thumbPosition = 0f
    private var thumbAnimator: ValueAnimator? = null

    init {
        buttonDrawable = null
    }

    override fun getAccessibilityClassName(): CharSequence = Switch::class.java.name

    override fun setChecked(checked: Boolean) {
        super.setChecked(checked)
        if (!isLaidOut) return
        val target = if (isChecked) 1f else 0f
        thumbAnimator?.cancel()
        thumbAnimator = ValueAnimator.ofFloat(thumbPosition, target).apply {
            duration = 150L
            addUpdateListener {
                thumbPosition = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val top = ((h - trackHeight) / 2f).toInt()
        track.setBounds(0, top, w, top + trackHeight.toInt())
        thumbPosition = if (isChecked) 1f else 0f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        track.state = drawableState
        track.draw(canvas)
        val direction = if (layoutDirection == LAYOUT_DIRECTION_RTL) 1f - thumbPosition else thumbPosition
        val start = thumbInset + thumbRadius
        canvas.drawCircle(start + (width - 2f * start) * direction, track.bounds.exactCenterY(), thumbRadius, thumbPaint)
    }

    override fun onDetachedFromWindow() {
        thumbAnimator?.cancel()
        thumbAnimator = null
        thumbPosition = if (isChecked) 1f else 0f
        super.onDetachedFromWindow()
    }
}
