package com.futurecode.voicelockscreen.ui.afterlogin

import android.graphics.Color
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentDialog
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.navigation.fragment.findNavController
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
    val entry = findNavController().currentBackStackEntry
    val page = ViewSuccessPageBinding.inflate(layoutInflater)
    val dialog = ComponentDialog(requireContext(), R.style.Theme_VoiceLockScreen)
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
    dialog.setContentView(page.root)
    dialog.window?.configureSuccessWindow(page.root)
    dialog.setCanceledOnTouchOutside(false)
    sourceView.setTag(R.id.successMark, dialog)

    val cleanup = object : DefaultLifecycleObserver {
        override fun onDestroy(owner: LifecycleOwner) {
            dialog.dismiss()
        }
    }
    owner.lifecycle.addObserver(cleanup)
    dialog.setOnDismissListener {
        sourceView.setTag(R.id.successMark, null)
        owner.lifecycle.removeObserver(cleanup)
    }

    fun finish(next: () -> Unit) {
        if (sourceView.getTag(R.id.successMark) !== dialog) return
        sourceView.setTag(R.id.successMark, null)
        dialog.dismiss()
        if (findNavController().currentBackStackEntry !== entry) return
        val host = activity as? HomeActivity
        if (host != null) host.finishSetupNavigation(next) else next()
    }

    page.successToolbarTitle.text = toolbarTitle?.let { getString(it) } ?: entry?.destination?.label
    page.successBack.setOnClickListener { dialog.cancel() }
    dialog.setOnCancelListener { finish(onBack ?: onComplete) }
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
    showSetupSuccess(
        title = R.string.vn_text_congratulations,
        description = R.string.setup_success_voice_description,
        action = R.string.setup_success_check_preview,
        toolbarTitle = R.string.voice_setup,
        onBack = { nav.popBackStack(R.id.homeFragment, false) },
        onPro = {
            nav.popBackStack(R.id.homeFragment, false)
            nav.navigate(R.id.premiumFragment)
        }
    ) {
        nav.popBackStack(R.id.homeFragment, false)
        nav.navigate(R.id.screenPreviewFragment)
    }
}
