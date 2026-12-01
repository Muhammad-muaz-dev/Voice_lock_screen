package com.futurecode.voicelockscreen.ui.view

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatImageView

class BrandGradientImageView(context: Context, attrs: AttributeSet?) :
    AppCompatImageView(context, attrs) {

    private val gradientMask = BrandGradientMask(context)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        gradientMask.resize(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        gradientMask.draw(canvas, width, height) { super.onDraw(canvas) }
    }
}
