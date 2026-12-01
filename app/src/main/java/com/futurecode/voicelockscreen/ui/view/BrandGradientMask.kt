package com.futurecode.voicelockscreen.ui.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.core.content.ContextCompat
import com.futurecode.voicelockscreen.R

/** Applies the brand gradient to the alpha of the content drawn in an isolated layer. */
internal class BrandGradientMask(context: Context) {
    private val colors = intArrayOf(
        ContextCompat.getColor(context, R.color.brand_gradient_start),
        ContextCompat.getColor(context, R.color.brand_gradient_center),
        ContextCompat.getColor(context, R.color.brand_gradient_end),
    )
    private val paint = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    }

    fun resize(width: Int, height: Int) {
        paint.shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            colors, null, Shader.TileMode.CLAMP,
        )
    }

    inline fun draw(canvas: Canvas, width: Int, height: Int, drawContent: () -> Unit) {
        val right = width.toFloat()
        val bottom = height.toFloat()
        val layer = canvas.saveLayer(0f, 0f, right, bottom, null)
        drawContent()
        canvas.drawRect(0f, 0f, right, bottom, paint)
        canvas.restoreToCount(layer)
    }
}
