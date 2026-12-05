package com.futurecode.voicelockscreen.ui.custom

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.res.ResourcesCompat
import com.futurecode.voicelockscreen.R
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

class TimeDialView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ink = context.getColor(R.color.textPrimary)
    private val violet = context.getColor(R.color.primary)
    private val secondaryViolet = context.getColor(R.color.brand_gradient_end)
    private val face = context.getColor(R.color.surfaceElevated)
    private val border = context.getColor(R.color.primaryOutline)
    private var hour = 0
    private var minute = 0
    private var gesture = Hand.NONE
    private var previewHourAngle: Float? = null
    private var previewMinuteAngle: Float? = null
    private enum class Hand { NONE, CENTER, HOUR, MINUTE }

    var onTimeChanged: ((Int, Int) -> Unit)? = null
    val code get() = (hour * 100 + minute).toString().padStart(4, '0')
    val selectedHour get() = hour
    val selectedMinute get() = minute
    /** Angles of the real selected time, clockwise degrees from 12. */
    val hourAngle get() = hour * 30f
    val minuteAngle get() = minute * 6f

    /** False while a tutorial overlay drives the dial; touches are then ignored. */
    var isInteractive = true

    /**
     * Display-only hand angles (clockwise degrees from 12) for demos. Does not change
     * [code], does not call [onTimeChanged] and never clicks. Pass null to show the real time.
     */
    fun setPreviewAngles(hourDegrees: Float?, minuteDegrees: Float?) {
        previewHourAngle = hourDegrees
        previewMinuteAngle = minuteDegrees
        invalidate()
    }

    fun clearPreview() = setPreviewAngles(null, null)

    /** View-local point at [units] (0..150 dial units) from the centre along [angleDegrees]. */
    fun dialPoint(angleDegrees: Float, units: Float, out: PointF = PointF()): PointF {
        val scale = minOf(width, height) / 300f
        val radians = Math.toRadians(angleDegrees.toDouble())
        out.set(
            width / 2f + units * scale * sin(radians).toFloat(),
            height / 2f - units * scale * cos(radians).toFloat()
        )
        return out
    }

    fun setTime(hour: Int, minute: Int) {
        this.hour = hour
        this.minute = minute
        onTimeChanged?.invoke(hour, minute)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val diameter = minOf(width, height).toFloat()
        canvas.save()
        canvas.translate((width - diameter) / 2, (height - diameter) / 2)
        canvas.scale(diameter / 300, diameter / 300)
        paint.style = Paint.Style.FILL
        paint.color = border
        canvas.drawCircle(150f, 150f, 146f, paint)
        paint.color = face
        canvas.drawCircle(150f, 150f, 137f, paint)
        paint.color = violet
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f
        canvas.drawCircle(150f, 150f, 133f, paint)
        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = ResourcesCompat.getFont(context, R.font.sora_medium) ?: Typeface.DEFAULT
        paint.textSize = resources.getDimension(R.dimen.text_dial_label) / resources.displayMetrics.density
        for (step in 0 until 60) {
            val major = step % 5 == 0
            canvas.save()
            canvas.rotate(step * 6f, 150f, 150f)
            paint.color = if (major) ink else border
            paint.strokeWidth = if (major) 2f else 1f
            canvas.drawLine(150f, 54f, 150f, if (major) 65f else 59f, paint)
            canvas.restore()
            if (major) {
                val radians = Math.toRadians(step * 6.0)
                paint.color = ink
                canvas.drawText(
                    (if (step == 0) 12 else step / 5).toString(),
                    150f + 113f * kotlin.math.sin(radians).toFloat(),
                    150f - 113f * kotlin.math.cos(radians).toFloat() + 7f,
                    paint
                )
            }
        }
        drawHand(canvas, previewHourAngle ?: hour * 30f, HOUR_HAND_UNITS, 9f, violet)
        drawHand(canvas, previewMinuteAngle ?: minute * 6f, MINUTE_HAND_UNITS, 5f, secondaryViolet)
        paint.color = violet
        canvas.drawCircle(150f, 150f, 17f, paint)
        paint.color = face
        paint.strokeWidth = 2f
        canvas.drawLine(143f, 150f, 148f, 155f, paint)
        canvas.drawLine(148f, 155f, 157f, 145f, paint)
        canvas.restore()
    }

    private fun drawHand(canvas: Canvas, angle: Float, length: Float, width: Float, color: Int) {
        canvas.save()
        canvas.rotate(angle, 150f, 150f)
        paint.color = color
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = width
        canvas.drawLine(150f, 150f, 150f, 150f - length, paint)
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled || !isInteractive) return false
        val scale = minOf(width, height) / 300f
        if (scale == 0f) return false
        val x = (event.x - width / 2f) / scale
        val y = (event.y - height / 2f) / scale
        val distance = hypot(x, y)
        val angle = (Math.toDegrees(atan2(x, -y).toDouble()).toFloat() + 360f) % 360f
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (distance > 148f) return false
                gesture = when {
                    distance <= 26f -> Hand.CENTER
                    distance <= 73f -> Hand.HOUR
                    else -> Hand.MINUTE
                }
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> if (distance > 26f) moveHand(angle)
            MotionEvent.ACTION_UP -> {
                if (gesture == Hand.CENTER && distance <= 26f) performClick()
                else if (distance > 26f) moveHand(angle)
                endGesture()
            }
            MotionEvent.ACTION_CANCEL -> endGesture()
        }
        return true
    }

    private fun moveHand(angle: Float) {
        when (gesture) {
            Hand.HOUR -> setTime((angle / 30f).roundToInt() % 12, minute)
            Hand.MINUTE -> setTime(hour, (angle / 6f).roundToInt() % 60)
            else -> Unit
        }
    }

    private fun endGesture() {
        gesture = Hand.NONE
        parent?.requestDisallowInterceptTouchEvent(false)
    }

    override fun performClick(): Boolean = super.performClick()

    companion object {
        /** Hand lengths in the dial's 300-unit coordinate space. */
        const val HOUR_HAND_UNITS = 58f
        const val MINUTE_HAND_UNITS = 91f
    }
}
