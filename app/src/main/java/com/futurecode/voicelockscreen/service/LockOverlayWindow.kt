package com.futurecode.voicelockscreen.service

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ResultReceiver
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.ui.intruder.IntruderSettings
import com.futurecode.voicelockscreen.activity.LockScreenActivity
import com.futurecode.voicelockscreen.databinding.ViewLockScreenBinding
import com.futurecode.voicelockscreen.security.AppLockState
import com.futurecode.voicelockscreen.security.SecurePatternStore
import com.futurecode.voicelockscreen.security.SecurePinStore
import com.futurecode.voicelockscreen.ui.custom.PatternLockView
import com.futurecode.voicelockscreen.utils.LockMethod
import com.futurecode.voicelockscreen.utils.LockScreenUi
import com.futurecode.voicelockscreen.utils.ThemeWallpaperStore
import com.futurecode.voicelockscreen.utils.CredentialUnlockUi

class LockOverlayWindow(private val context: Context) {
    private lateinit var themedContext: ContextThemeWrapper
    private lateinit var inflater: LayoutInflater
    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var root: FrameLayout? = null
    private var binding: ViewLockScreenBinding? = null
    private var selectedMethod = LockMethod.VOICE
    private var isUnlocking = false
    private var pendingHandoff: ResultReceiver? = null
    private var handoffInProgress = false


    @Suppress("DEPRECATION")
    fun show() {
        if (!canDrawOverlays() || root != null) return

        themedContext = ContextThemeWrapper(
            ContextCompat.getContextForLanguage(context),
            R.style.Theme_VoiceLockScreen
        )
        inflater = LayoutInflater.from(themedContext)
        val overlayRoot = FrameLayout(themedContext).apply {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            }
        }
        val overlayBinding = ViewLockScreenBinding.inflate(inflater, overlayRoot, false)
        overlayRoot.addView(
            overlayBinding.root,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        root = overlayRoot
        binding = overlayBinding
        ThemeWallpaperStore.applyTo(overlayBinding.imgWallpaper, context)
        LockScreenUi.bind(overlayBinding, onHelp = {
            CredentialUnlockUi.showRecovery(themedContext, ::addFallbackView) {
                dismiss(unlocked = true)
            }
        }) { method ->
            selectedMethod = method
            LockScreenUi.select(overlayBinding, method)
            openSelectedMethod()
        }
        LockScreenUi.select(overlayBinding, selectedMethod)
        windowManager.addView(overlayRoot, layoutParams())
    }

    fun dismiss(unlocked: Boolean = false) {
        if (unlocked) AppLockState.setUnlockedThisSession(context, true)
        root?.let { runCatching { windowManager.removeView(it) } }
        root = null
        binding = null
        pendingHandoff = null
        handoffInProgress = false
        isUnlocking = false
    }

    private fun openSelectedMethod() {
        when (selectedMethod) {
            LockMethod.PIN -> if (IntruderSettings(context).enabled) openLockActivity() else showPinFallback()
            LockMethod.PATTERN -> if (IntruderSettings(context).enabled) openLockActivity() else showPatternFallback()
            LockMethod.VOICE, LockMethod.FINGERPRINT, LockMethod.TIME -> openLockActivity()
        }
    }

    private fun showPinFallback() {
        if (!SecurePinStore.hasPin(context)) {
            Toast.makeText(themedContext, R.string.pin_setup_required, Toast.LENGTH_SHORT).show()
            return
        }
        CredentialUnlockUi.bindPin(addFallbackView(R.layout.dialog_pin_unlock), SecurePinStore.getPinLength(context)) { pin ->
            if (isUnlocking) return@bindPin
            if (SecurePinStore.verifyPin(context, pin)) {
                isUnlocking = true
                dismiss(unlocked = true)
            } else {
                Toast.makeText(themedContext, R.string.pin_wrong, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showPatternFallback() {
        if (!SecurePatternStore.hasPattern(context)) {
            Toast.makeText(themedContext, R.string.pattern_setup_required, Toast.LENGTH_SHORT).show()
            return
        }

        val fallback = addFallbackView(R.layout.dialog_pattern_unlock)
        val patternView = fallback.findViewById<PatternLockView>(R.id.patternView).apply { useSetupAppearance(onWallpaper = true) }
        val status = fallback.findViewById<TextView>(R.id.tvPatternStatus)
        patternView.onPatternComplete = patternComplete@{ sequence ->
            if (isUnlocking) return@patternComplete
            if (SecurePatternStore.verifyPattern(context, sequence)) {
                isUnlocking = true
                patternView.onPatternComplete = null
                dismiss(unlocked = true)
            } else {
                status.text = themedContext.getString(R.string.pattern_wrong)
                binding?.tvSpeakHint?.text = themedContext.getString(R.string.pattern_wrong)
                Toast.makeText(themedContext, R.string.pattern_wrong, Toast.LENGTH_SHORT).show()
                patternView.clearPattern()
            }
        }
    }

    private fun addFallbackView(layoutRes: Int): View {
        val overlayRoot = root ?: error("Lock overlay is not attached")
        overlayRoot.findViewWithTag<View>(FALLBACK_TAG)?.let { overlayRoot.removeView(it) }
        val dim = FrameLayout(themedContext).apply {
            tag = FALLBACK_TAG
            CredentialUnlockUi.styleOverlay(this, checkNotNull(binding).lockContent)
            isClickable = true
            isFocusable = true
        }
        val fallback = inflater.inflate(layoutRes, dim, false)
        dim.addView(
            fallback,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        dim.addView(createFallbackBackButton())
        overlayRoot.addView(
            dim,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        CredentialUnlockUi.requestInsets(dim)
        return fallback
    }

    private fun createFallbackBackButton(): ImageView {
        return ImageView(themedContext).apply {
            setBackgroundResource(R.drawable.bg_circle_white)
            setImageResource(R.drawable.ic_back_blue)
            contentDescription = themedContext.getString(R.string.back)
            setPadding(11.dp, 11.dp, 11.dp, 11.dp)
            elevation = 8.dp.toFloat()
            setOnClickListener { removeFallbackView() }
            layoutParams = FrameLayout.LayoutParams(42.dp, 42.dp, Gravity.TOP or Gravity.START).apply {
                marginStart = 20.dp
                topMargin = 20.dp
            }
        }
    }

    private fun removeFallbackView() {
        val overlayRoot = root ?: return
        overlayRoot.findViewWithTag<View>(FALLBACK_TAG)?.let { overlayRoot.removeView(it) }
    }

    private fun openLockActivity() {
        val overlay = root ?: return
        if (handoffInProgress) return
        val handoff = object : ResultReceiver(Handler(Looper.getMainLooper())) {
            override fun onReceiveResult(resultCode: Int, resultData: Bundle?) {
                if (pendingHandoff === this) dismiss()
            }
        }
        pendingHandoff = handoff
        handoffInProgress = true
        runCatching {
            context.startActivity(
                LockScreenActivity.newIntent(
                    context,
                    fingerprint = selectedMethod == LockMethod.FINGERPRINT,
                    firstFrameReceiver = handoff,
                    initialMethod = selectedMethod
                )
            )
        }.onFailure {
            pendingHandoff = null
            handoffInProgress = false
        }
        // A blocked launch leaves the existing lock in place and lets the user retry.
        overlay.postDelayed({
            if (pendingHandoff === handoff) handoffInProgress = false
        }, HANDOFF_RETRY_DELAY_MS)
    }

    private fun layoutParams(): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                setFitInsetsTypes(0)
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun canDrawOverlays(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
    }

    private val Int.dp: Int
        get() = (this * context.resources.displayMetrics.density).toInt()


    companion object {
        private const val HANDOFF_RETRY_DELAY_MS = 3_000L
        private const val FALLBACK_TAG = "lock_fallback"
    }
}
