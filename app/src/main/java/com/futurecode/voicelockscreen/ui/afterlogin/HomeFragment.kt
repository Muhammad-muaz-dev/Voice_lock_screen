package com.futurecode.voicelockscreen.ui.afterlogin

import android.content.pm.PackageManager
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Shader
import android.Manifest
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.IdRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import androidx.core.view.updatePadding
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.navigation.fragment.findNavController
import com.futurecode.voicelockscreen.base.BaseFragment
import com.futurecode.voicelockscreen.databinding.FragmentHomeBinding
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.ads.AdPlacement
import com.futurecode.voicelockscreen.ads.AdsConfig
import com.futurecode.voicelockscreen.security.SecureVoiceStore
import com.futurecode.voicelockscreen.service.LockService
import com.futurecode.voicelockscreen.utils.DarkDialogs
import com.futurecode.voicelockscreen.utils.VoiceLockFeatureStore
import com.futurecode.voicelockscreen.utils.VoiceLockSwitchStore

class HomeFragment : BaseFragment<FragmentHomeBinding>(FragmentHomeBinding::inflate) {

    private companion object {
        const val VOICE_SETUP_RETRY = "home_voice_setup_retry"
    }

    private var voiceRippleAnimator: AnimatorSet? = null

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        VoiceLockFeatureStore.setNotifAsked(requireContext())
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupNotificationResultListener()
        setupBackNavigation()
        setupHeaderActions()
        setupHomeInsets()
        setupCardShadows()
        setupHeadlineGradient()
        setupVoiceActions()
        setupFeatureActions()
        if (AdsConfig.homeNative) {
            AdPlacement.loadAndShowNative(viewLifecycleOwner, binding.homeNativeAdContainer)
        }
    }

    private fun setupCardShadows() = with(binding) {
        val outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                ViewOutlineProvider.BACKGROUND.getOutline(view, outline)
                outline.alpha = 0.85f
            }
        }
        listOf(voiceToggleRow, cardCamera, pinLock, fingerLock, timeLock, intruderSelfie, patternLock, themesBanner)
            .forEach { it.outlineProvider = outlineProvider }
    }

    override fun onResume() {
        super.onResume()
        binding.intruderSelfieLabel.isSelected = true
        startVoiceRipples()
        renderVoiceLockState()

        binding.root.post {
            if (bindingOrNull == null) return@post
            if (viewLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                maybeAskNotifications()
            }
        }
    }

    override fun onPause() {
        binding.intruderSelfieLabel.isSelected = false
        voiceRippleAnimator?.cancel()
        voiceRippleAnimator = null
        voiceRipples().forEach { it.alpha = 0f }
        super.onPause()
    }

    private fun voiceRipples() = listOf(binding.voiceRipple1, binding.voiceRipple2, binding.voiceRipple3)

    private fun startVoiceRipples() {
        if (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) return
        val cycleDuration = 2400L
        val ripples = voiceRipples()
        voiceRippleAnimator = AnimatorSet().apply {
            playTogether(ripples.mapIndexed { index, ripple ->
                ObjectAnimator.ofPropertyValuesHolder(
                    ripple,
                    PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.5f),
                    PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.5f),
                    PropertyValuesHolder.ofFloat(View.ALPHA, 0.8f, 0f)
                ).apply {
                    duration = cycleDuration
                    startDelay = index * cycleDuration / ripples.size
                    interpolator = DecelerateInterpolator()
                    repeatCount = ValueAnimator.INFINITE
                }
            })
            start()
        }
    }


    private fun setupHomeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { root, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            root.updatePadding(left = bars.left, top = bars.top, right = bars.right, bottom = bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(binding.root)
    }

    private fun setupHeadlineGradient() {
        val headline = binding.voiceHeadline
        headline.doOnLayout {
            val textLayout = headline.layout ?: return@doOnLayout
            val left = (0 until textLayout.lineCount).minOf { textLayout.getLineLeft(it) }
            val right = (0 until textLayout.lineCount).maxOf { textLayout.getLineRight(it) }
            val context = headline.context
            val ink = context.getColor(R.color.home_ink)
            headline.paint.shader = LinearGradient(
                left, 0f, right, 0f,
                intArrayOf(ink, ink, context.getColor(R.color.home_title_start), context.getColor(R.color.home_title_end)),
                floatArrayOf(0f, 0.32f, 0.35f, 1f),
                Shader.TileMode.CLAMP
            )
            headline.invalidate()
        }
    }

    private fun setupNotificationResultListener() {
        parentFragmentManager.setFragmentResultListener(
            NotificationPermissionDialog.RESULT_KEY,
            viewLifecycleOwner
        ) { _, result ->
            VoiceLockFeatureStore.setNotifAsked(requireContext())
            val allow = result.getBoolean(NotificationPermissionDialog.RESULT_ALLOW)
            if (allow && isNotificationPermissionMissing()) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun setupBackNavigation() {
        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    DarkDialogs.show(
                        requireContext(),
                        getString(R.string.exit_app_title),
                        getString(R.string.exit_app_body),
                        getString(R.string.stay),
                        getString(R.string.exit),
                        onPositive = { requireActivity().finish() }
                    )
                }
            }
        )
    }

    private fun setupHeaderActions() {
        bindNavigation(binding.ivSettings, R.id.action_homeFragment_to_settingFragment)
        bindNavigation(binding.ivPremium, R.id.action_homeFragment_to_premiumFragment)
    }

    private fun setupVoiceActions() {
        binding.voiceOrb.setOnClickListener { openVoiceSetup() }
        binding.voiceToggleRow.setOnClickListener { binding.voiceToggle.performClick() }
        binding.voiceToggle.setOnCheckedChangeListener { _, checked -> requestVoiceLockEnabled(checked) }
        childFragmentManager.setFragmentResultListener(VOICE_SETUP_RETRY, viewLifecycleOwner) { _, _ ->
            openVoiceSetup()
        }
        childFragmentManager.setFragmentResultListener(VoiceOfflineDialog.RESULT, viewLifecycleOwner) { _, _ ->
            requestVoiceLockEnabled(true)
        }
    }

    private fun openVoiceSetup() {
        if (VoiceOfflineDialog.check(requireContext(), childFragmentManager, VOICE_SETUP_RETRY)) {
            findNavController().navigate(R.id.voiceSetupFragment)
        }
    }

    private fun requestVoiceLockEnabled(enabled: Boolean) {
        val active = VoiceLockSwitchStore.isUnlockEffective(requireContext())
        if (enabled == active) return
        if (!enabled) {
            handleUnlockSwitchChanged(false)
            return
        }
        renderVoiceLockState()
        if (VoiceOfflineDialog.check(requireContext(), childFragmentManager)) {
            handleUnlockSwitchChanged(true)
        }
    }

    private fun setupFeatureActions() {
        bindNavigation(binding.cardCamera, R.id.action_homeFragment_to_cameraVoiceFragment)

        binding.pinLock.setOnClickListener {
            openFeatureWithPermission(
                PermissionFragment.TARGET_PIN,
                R.id.action_homeFragment_to_pinLockFragment
            )
        }
        binding.patternLock.setOnClickListener {
            openFeatureWithPermission(
                PermissionFragment.TARGET_PATTERN,
                R.id.action_homeFragment_to_patternLockFragment
            )
        }
        binding.fingerLock.setOnClickListener {
            openFeatureWithPermission(
                PermissionFragment.TARGET_FINGERPRINT,
                R.id.action_homeFragment_to_fingerprintLockFragment
            )
        }

        bindNavigation(binding.themesBanner, R.id.action_homeFragment_to_themesFragment)
        binding.timeLock.setOnClickListener { openFeatureWithPermission(PermissionFragment.TARGET_TIME, R.id.timeLockFragment) }
        binding.intruderSelfie.setOnClickListener {
            // Always open the Intruder home screen; it explains and requests permissions itself.
            findNavController().navigate(R.id.intruderSelfieListFragment)
        }
    }

    private fun showUnavailable(@StringRes feature: Int) {
        Toast.makeText(
            requireContext(),
            getString(R.string.home_feature_unavailable, getString(feature)),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun bindNavigation(view: View, @IdRes destination: Int) {
        view.setOnClickListener {
            findNavController().navigate(destination)
        }
    }

    private fun handleUnlockSwitchChanged(enabled: Boolean) {
        VoiceLockSwitchStore.setUnlockEnabled(requireContext(), enabled)

        if (enabled && !SecureVoiceStore.hasPhrase(requireContext())) {
            findNavController().navigate(R.id.voiceSetupFragment)
            return
        }
        if (!enabled) {
            if (!com.futurecode.voicelockscreen.security.AppLockState.hasAnyLockEnabled(requireContext())) LockService.stop(requireContext())
            renderVoiceLockState()
            return
        }
        if (!hasRequiredPermissions()) {
            openPermissionScreen(PermissionFragment.TARGET_HOME)
            renderVoiceLockState()
            return
        }

        maybeAskNotifications()
        LockService.startIfNeeded(requireContext())
        renderVoiceLockState()
    }

    private fun renderVoiceLockState() {
        val context = requireContext()
        val active = VoiceLockSwitchStore.isUnlockEffective(context)
        binding.voiceToggle.isChecked = active
        binding.voiceShield.isActivated = active
        binding.voiceStatus.setText(
            if (active) R.string.home_voice_active else R.string.home_voice_reference_off
        )
    }

    private fun openFeatureWithPermission(target: String, @IdRes destination: Int) {
        if (VoiceLockSwitchStore.hasLockPermissions(requireContext())) {
            findNavController().navigate(destination)
        } else {
            openPermissionScreen(target)
        }
    }

    private fun openPermissionScreen(target: String) {
        val arguments = Bundle().apply {
            putString(PermissionFragment.ARG_TARGET, target)
        }
        findNavController().navigate(R.id.action_homeFragment_to_permissionFragment, arguments)
    }

    private fun hasRequiredPermissions() =
        VoiceLockSwitchStore.hasRequiredPermissions(requireContext())

    private fun isNotificationPermissionMissing(): Boolean {
        return Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
    }

    private fun maybeAskNotifications() {
        if (!isNotificationPermissionMissing()) return
        if (VoiceLockFeatureStore.notesAsked(requireContext())) return
        if (parentFragmentManager.isStateSaved) return
        if (parentFragmentManager.findFragmentByTag(NotificationPermissionDialog.TAG) != null) return
        if (findNavController().currentDestination?.id != R.id.homeFragment) return

        NotificationPermissionDialog().show(parentFragmentManager, NotificationPermissionDialog.TAG)
    }

}
