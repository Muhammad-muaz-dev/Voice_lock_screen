package com.futurecode.voicelockscreen.ui.afterlogin

import android.Manifest
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.IdRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.view.updatePadding
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.futurecode.voicelockscreen.base.BaseFragment
import com.futurecode.voicelockscreen.databinding.FragmentHomeBinding
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.ads.AdPlacement
import com.futurecode.voicelockscreen.ads.AdsConfig
import com.futurecode.voicelockscreen.security.AppLockState
import com.futurecode.voicelockscreen.security.SecureVoiceStore
import com.futurecode.voicelockscreen.service.CameraVoiceService
import com.futurecode.voicelockscreen.service.LockService
import com.futurecode.voicelockscreen.utils.DarkDialogs
import com.futurecode.voicelockscreen.utils.CameraSpeech
import com.futurecode.voicelockscreen.utils.LockPermissionHelper
import com.futurecode.voicelockscreen.utils.LockMethod
import com.futurecode.voicelockscreen.utils.VoiceLockFeatureStore
import com.futurecode.voicelockscreen.utils.VoiceLockSwitchStore
import com.futurecode.voicelockscreen.ui.intruder.IntruderSettings
import com.futurecode.voicelockscreen.ui.intruder.IntruderPermissionDialog
import kotlinx.coroutines.launch

class HomeFragment : BaseFragment<FragmentHomeBinding>(FragmentHomeBinding::inflate) {

    private companion object {
        const val VOICE_SETUP_RETRY = "home_voice_setup_retry"
    }

    private var voiceRippleAnimator: AnimatorSet? = null
    private val intruderSettings get() = IntruderSettings(requireContext())

    private val intruderPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { enableIntruderSelfieIfPermitted() }

    private val intruderAppSettings = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { enableIntruderSelfieIfPermitted() }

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
        setupVoiceActions()
        setupFeatureActions()
        if (AdsConfig.homeNative) {
            AdPlacement.loadAndShowNative(
                viewLifecycleOwner,
                binding.homeNativeAdContainer,
                nativeLayout = R.layout.layout_native_ad_home,
                shimmerLayout = R.layout.layout_native_ad_shimmer_home
            )
        }
    }

    override fun onResume() {
        super.onResume()
        renderVoiceLockState()
        renderBackupMethodEnabledState()
        renderSmartFeatureState()

        binding.root.post {
            if (bindingOrNull == null) return@post
            if (viewLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                maybeAskNotifications()
            }
        }
    }

    override fun onPause() {
        stopVoiceRipples()
        super.onPause()
    }

    private fun stopVoiceRipples() {
        voiceRippleAnimator?.cancel()
        voiceRippleAnimator = null
        bindingOrNull?.let { currentBinding ->
            listOf(currentBinding.voiceRipple1, currentBinding.voiceRipple2, currentBinding.voiceRipple3)
                .forEach {
                    it.alpha = 0f
                    it.scaleX = 1f
                    it.scaleY = 1f
                }
        }
    }

    private fun updateVoiceRippleState(active: Boolean) {
        val ripples = listOf(binding.voiceRipple1, binding.voiceRipple2, binding.voiceRipple3)
        if (!active || (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled())) {
            stopVoiceRipples()
            return
        }
        if (voiceRippleAnimator?.isStarted == true) return

        ripples.forEach {
            it.alpha = 0f
            it.scaleX = 1f
            it.scaleY = 1f
        }
        voiceRippleAnimator = AnimatorSet().apply {
            playTogether(ripples.mapIndexed { index, ripple ->
                ObjectAnimator.ofPropertyValuesHolder(
                    ripple,
                    PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.28f),
                    PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.28f),
                    PropertyValuesHolder.ofFloat(View.ALPHA, 0.55f, 0f)
                ).apply {
                    duration = 2600L
                    startDelay = index * 866L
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
        childFragmentManager.setFragmentResultListener(EnableVoiceLockDialog.RESULT, viewLifecycleOwner) { _, _ ->
            openVoiceSetup()
        }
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
        binding.cardCamera.setOnClickListener { toggleCameraVoice() }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                CameraVoiceService.runningStatus.collect { renderSmartFeatureState() }
            }
        }

        bindManagedBackupMethod(
            binding.pinLock, LockMethod.PIN, R.string.home_pin, R.drawable.ic_home_proto_pin,
            PermissionFragment.TARGET_PIN, R.id.action_homeFragment_to_pinLockFragment
        )
        bindManagedBackupMethod(
            binding.patternLock, LockMethod.PATTERN, R.string.home_pattern, R.drawable.ic_home_proto_pattern,
            PermissionFragment.TARGET_PATTERN, R.id.action_homeFragment_to_patternLockFragment
        )
        bindManagedBackupMethod(
            binding.fingerLock, LockMethod.FINGERPRINT, R.string.home_fingerprint, R.drawable.ic_home_proto_fingerprint,
            PermissionFragment.TARGET_FINGERPRINT, R.id.action_homeFragment_to_fingerprintLockFragment
        )

        bindNavigation(binding.themesBanner, R.id.action_homeFragment_to_themesFragment)
        bindBackupMethod(binding.timeLock) {
            openFeatureWithPermission(PermissionFragment.TARGET_TIME, R.id.timeLockFragment)
        }
        setupIntruderSelfieActions()
        renderBackupMethodEnabledState()
    }

    private fun setupIntruderSelfieActions() {
        binding.intruderSelfie.setOnClickListener { toggleIntruderSelfie() }
        bindNavigation(binding.intruderSelfieGallery, R.id.intruderSelfieListFragment)
        childFragmentManager.setFragmentResultListener(
            IntruderPermissionDialog.RESULT_KEY,
            viewLifecycleOwner
        ) { _, result ->
            if (!result.getBoolean(IntruderPermissionDialog.RESULT_ALLOW)) return@setFragmentResultListener
            if (result.getBoolean(IntruderPermissionDialog.RESULT_SETTINGS)) {
                val appUri = Uri.fromParts("package", requireContext().packageName, null)
                intruderAppSettings.launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri))
            } else {
                requestIntruderSelfiePermissions()
            }
        }
    }

    private fun toggleIntruderSelfie() {
        val settings = intruderSettings
        if (settings.hasCameraPermission()) {
            settings.enabled = !settings.enabled
            if (settings.enabled) settings.onboarded = true
            renderSmartFeatureState()
            return
        }

        settings.enabled = false
        if (childFragmentManager.isStateSaved ||
            childFragmentManager.findFragmentByTag(IntruderPermissionDialog.TAG) != null
        ) return
        val openSettings = settings.cameraAsked &&
            !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
        IntruderPermissionDialog.newInstance(openSettings)
            .show(childFragmentManager, IntruderPermissionDialog.TAG)
    }

    private fun requestIntruderSelfiePermissions() {
        val settings = intruderSettings
        settings.cameraAsked = true
        val permissions = buildList {
            add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= 33 && !settings.hasNotificationPermission()) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        intruderPermissions.launch(permissions.toTypedArray())
    }

    private fun enableIntruderSelfieIfPermitted() {
        val settings = intruderSettings
        if (settings.hasCameraPermission()) {
            settings.onboarded = true
            settings.enabled = true
        }
        if (bindingOrNull != null) renderSmartFeatureState()
    }

    private fun toggleCameraVoice() {
        val context = requireContext()
        val hasCameraPermissions = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED &&
            LockPermissionHelper.hasOverlayPermission(context)

        when {
            VoiceLockFeatureStore.isCameraEnabled(context) && CameraVoiceService.isRunning -> {
                VoiceLockFeatureStore.setCameraEnabled(context, false)
                CameraVoiceService.stop(context)
            }
            !VoiceLockFeatureStore.isCameraVoiceReady(context) || !hasCameraPermissions ->
                findNavController().navigate(R.id.action_homeFragment_to_cameraVoiceFragment)
            !CameraSpeech.hasInternet(context) ->
                Toast.makeText(context, R.string.camera_voice_internet_required, Toast.LENGTH_SHORT).show()
            else -> {
                VoiceLockFeatureStore.setCameraEnabled(context, true)
                if (!CameraVoiceService.start(context)) {
                    VoiceLockFeatureStore.setCameraEnabled(context, false)
                    Toast.makeText(context, R.string.camera_voice_unavailable, Toast.LENGTH_SHORT).show()
                }
            }
        }
        renderSmartFeatureState()
    }

    private fun bindBackupMethod(view: View, open: () -> Unit) {
        view.setOnClickListener {
            if (SecureVoiceStore.hasPhrase(requireContext())) open()
            else showBackupDialog(EnableVoiceLockDialog.RESULT) { EnableVoiceLockDialog() }
        }
    }

    private fun bindManagedBackupMethod(
        view: View,
        method: LockMethod,
        title: Int,
        icon: Int,
        permissionTarget: String,
        @IdRes destination: Int
    ) {
        val request = "manage_backup_lock_${method.name}"
        childFragmentManager.setFragmentResultListener(request, viewLifecycleOwner) { _, args ->
            findNavController().navigate(destination, args)
        }
        view.setOnClickListener {
            when {
                AppLockState.isUnlockMethodEnabled(requireContext(), method) ->
                    showBackupDialog(request) { ManageBackupLockDialog.newInstance(request, title, icon) }
                SecureVoiceStore.hasPhrase(requireContext()) ->
                    openFeatureWithPermission(permissionTarget, destination)
                else -> showBackupDialog(EnableVoiceLockDialog.RESULT) { EnableVoiceLockDialog() }
            }
        }
    }

    private fun showBackupDialog(tag: String, create: () -> androidx.fragment.app.DialogFragment) {
        val manager = childFragmentManager
        if (!manager.isStateSaved && manager.findFragmentByTag(tag) == null) {
            create().showNow(manager, tag)
        }
    }

    private fun renderBackupMethodEnabledState() = with(binding) {
        val context = requireContext()
        val methods = listOf(
            Triple(pinLock, pinMethodIndicator, LockMethod.PIN to R.string.home_pin),
            Triple(patternLock, patternMethodIndicator, LockMethod.PATTERN to R.string.home_pattern),
            Triple(fingerLock, fingerprintMethodIndicator, LockMethod.FINGERPRINT to R.string.home_fingerprint)
        )
        methods.forEach { (card, indicator, methodDetails) ->
            val (method, titleRes) = methodDetails
            val enabled = AppLockState.isUnlockMethodEnabled(context, method)
            indicator.visibility = if (enabled) View.VISIBLE else View.GONE
            indicator.text = if (enabled) "✓" else ""
            card.contentDescription = getString(
                R.string.home_method_accessibility,
                getString(titleRes),
                getString(if (enabled) R.string.home_method_enabled else R.string.home_method_disabled)
            )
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
        updateVoiceRippleState(active)
        binding.voiceToggle.isChecked = active
        binding.voiceStatus.setText(if (active) R.string.home_voice_enabled else R.string.home_voice_disabled)
        binding.voiceStatus.setTextColor(
            ContextCompat.getColor(context, if (active) R.color.success else R.color.textDisabled)
        )
        ViewCompat.setBackgroundTintList(
            binding.voiceStatusDot,
            ColorStateList.valueOf(
                ContextCompat.getColor(context, if (active) R.color.success else R.color.textDisabled)
            )
        )
        binding.voiceToggle.contentDescription = getString(
            R.string.home_voice_switch_accessibility,
            getString(if (active) R.string.home_voice_enabled else R.string.home_voice_disabled)
        )
    }

    private fun renderSmartFeatureState() {
        val context = requireContext()
        val intruder = intruderSettings
        val intruderEnabled = intruder.enabled && intruder.hasCameraPermission()
        val timeLockEnabled = AppLockState.isUnlockMethodEnabled(context, LockMethod.TIME)
        val cameraEnabled = VoiceLockFeatureStore.isCameraEnabled(context) && CameraVoiceService.isRunning

        binding.intruderSelfieToggle.isChecked = intruderEnabled
        binding.timeLockToggle.isChecked = timeLockEnabled
        binding.cameraVoiceToggle.isChecked = cameraEnabled

        updateFeatureDescription(
            binding.intruderSelfie,
            R.string.home_intruder_selfie,
            R.string.home_intruder_selfie_description,
            intruderEnabled
        )
        updateFeatureDescription(
            binding.timeLock,
            R.string.home_time_lock,
            R.string.home_time_lock_description,
            timeLockEnabled
        )
        updateFeatureDescription(
            binding.cardCamera,
            R.string.home_voice_camera,
            R.string.home_voice_camera_description,
            cameraEnabled
        )
    }

    private fun updateFeatureDescription(
        view: View,
        @StringRes title: Int,
        @StringRes description: Int,
        enabled: Boolean
    ) {
        view.contentDescription = getString(
            R.string.home_feature_accessibility,
            getString(title),
            getString(description),
            getString(if (enabled) R.string.home_feature_on else R.string.home_feature_off)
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
