package com.futurecode.voicelockscreen.ui.view

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import com.airbnb.lottie.LottieAnimationView

class BrandGradientLottieView(context: Context, attrs: AttributeSet?) :
    LottieAnimationView(context, attrs) {

    private val gradientMask = BrandGradientMask(context)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        gradientMask.resize(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        gradientMask.draw(canvas, width, height) { super.onDraw(canvas) }
    }
}
