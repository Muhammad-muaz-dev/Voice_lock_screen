package com.futurecode.voicelockscreen.ui.afterlogin

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.view.animation.LinearInterpolator
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import com.futurecode.voicelockscreen.databinding.ViewVoiceRecordMicBinding

internal fun ViewVoiceRecordMicBinding.renderListening(listening: Boolean) {
    ivRecord.isInvisible = listening
    ivRecording.isVisible = listening
    animRecording.isVisible = listening
    progressBar.isVisible = listening
    if (listening) {
        if (!animRecording.isAnimating) animRecording.playAnimation()
    } else {
        animRecording.cancelAnimation()
    }
}

internal fun ViewVoiceRecordMicBinding.startRecordingProgress(onTimeout: () -> Unit): ValueAnimator {
    progressBar.progress = 0
    return ValueAnimator.ofInt(0, 100).apply {
        duration = 5_000L
        interpolator = LinearInterpolator()
        addUpdateListener { progressBar.progress = it.animatedValue as Int }
        addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (progressBar.progress == progressBar.max) onTimeout()
            }
        })
        start()
    }
}
