package com.futurecode.voicelockscreen.ui.afterlogin

import android.graphics.Color
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentDialog
import androidx.activity.addCallback
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.activity.HomeActivity
import com.futurecode.voicelockscreen.ads.AdPlacement
import com.futurecode.voicelockscreen.ads.AdsConfig
import com.futurecode.voicelockscreen.databinding.ViewSuccessPageBinding
import com.futurecode.voicelockscreen.service.LockService
import com.futurecode.voicelockscreen.utils.SystemBars

internal fun Fragment.showSetupSuccess(
    @StringRes title: Int,
    @StringRes description: Int? = null,
    @StringRes action: Int = R.string.pin_done,
    @StringRes toolbarTitle: Int? = null,
    onBack: (() -> Unit)? = null,
    onPro: (() -> Unit)? = null,
    onComplete: () -> Unit
) {
    val sourceView = view ?: return
    if (sourceView.getTag(R.id.successMark) != null) return

    val owner = viewLifecycleOwner
    val nav = findNavController()
    val entry = nav.currentBackStackEntry
    val page = ViewSuccessPageBinding.inflate(layoutInflater)
    val dialog = ComponentDialog(requireContext(), R.style.Theme_VoiceLockScreen)
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
    dialog.setContentView(page.root)
    dialog.window?.configureSuccessWindow(page.root)
    dialog.setCanceledOnTouchOutside(false)
    sourceView.setTag(R.id.successMark, dialog)
    var finishing = false

    val cleanup = object : DefaultLifecycleObserver {
        override fun onDestroy(owner: LifecycleOwner) {
            if (!finishing) dialog.dismiss()
        }
    }
    owner.lifecycle.addObserver(cleanup)
    dialog.setOnDismissListener {
        sourceView.setTag(R.id.successMark, null)
        owner.lifecycle.removeObserver(cleanup)
    }

    fun finish(next: () -> Unit) {
        if (finishing || sourceView.getTag(R.id.successMark) !== dialog) return
        val host = activity
        val hostView = host?.window?.decorView
        if (nav.currentBackStackEntry !== entry || hostView?.isAttachedToWindow != true) {
            dialog.dismiss()
            return
        }
        finishing = true
        val dismissOnDetach = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = Unit
            override fun onViewDetachedFromWindow(view: View) {
                view.removeOnAttachStateChangeListener(this)
                dialog.dismiss()
            }
        }
        hostView.addOnAttachStateChangeListener(dismissOnDetach)
        // Keep the success page covering the host until the destination's first frame.
        hostView.doOnPreDraw {
            hostView.post {
                hostView.removeOnAttachStateChangeListener(dismissOnDetach)
                dialog.dismiss()
            }
        }
        if (host is HomeActivity) host.finishSetupNavigation(next) else next()
        hostView.invalidate()
    }

    page.successToolbarTitle.text = toolbarTitle?.let { getString(it) } ?: entry?.destination?.label
    val backAction = onBack ?: onComplete
    page.successBack.setOnClickListener { finish(backAction) }
    dialog.onBackPressedDispatcher.addCallback { finish(backAction) }
    page.successPro.isVisible = onPro != null && AdsConfig.adsAllowed
    page.successPro.setOnClickListener { onPro?.let { finish(it) } }

    with(page.successScreen) {
        successTitle.setText(title)
        successDescription.isVisible = description != null
        description?.let { successDescription.setText(it) }
        successAction.setText(action)
        successAction.setOnClickListener { finish(onComplete) }
    }

    dialog.show()
    dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    SystemBars.hide(dialog)
    ViewCompat.requestApplyInsets(page.root)
    AdPlacement.loadAndShowNative(
        dialog,
        page.successNativeAd,
        R.layout.layout_native_ad_success,
        R.layout.layout_native_ad_shimmer_success
    )
}

@Suppress("DEPRECATION")
private fun Window.configureSuccessWindow(root: View) {
    clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
    setWindowAnimations(0)
    WindowCompat.setDecorFitsSystemWindows(this, false)
    statusBarColor = Color.TRANSPARENT
    navigationBarColor = Color.TRANSPARENT
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        isStatusBarContrastEnforced = false
        isNavigationBarContrastEnforced = false
    }
    WindowCompat.getInsetsController(this, root).apply {
        isAppearanceLightStatusBars = true
        isAppearanceLightNavigationBars = true
    }
    ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
        val safeArea = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        view.updatePadding(
            left = safeArea.left,
            top = safeArea.top,
            right = safeArea.right,
            bottom = safeArea.bottom
        )
        insets
    }
}

internal fun Fragment.completeVoiceSetup() {
    LockService.enableAndStart(requireContext())
    val nav = findNavController()
    val returnToHome = navOptions { popUpTo(R.id.homeFragment) }
    showSetupSuccess(
        title = R.string.vn_text_congratulations,
        description = R.string.setup_success_voice_description,
        action = R.string.setup_success_check_preview,
        toolbarTitle = R.string.voice_setup,
        onBack = { nav.popBackStack(R.id.homeFragment, false) },
        onPro = { nav.navigate(R.id.premiumFragment, null, returnToHome) }
    ) {
        nav.navigate(R.id.screenPreviewFragment, null, returnToHome)
    }
}
