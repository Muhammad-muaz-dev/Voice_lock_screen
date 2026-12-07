package com.futurecode.voicelockscreen.ui.afterlogin

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.navigation.fragment.findNavController
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.ads.AdPlacement
import com.futurecode.voicelockscreen.base.BaseFragment
import com.futurecode.voicelockscreen.databinding.FragmentFingerprintLockBinding
import com.futurecode.voicelockscreen.security.AppLockState
import com.futurecode.voicelockscreen.service.LockService

class FingerprintLockFragment : BaseFragment<FragmentFingerprintLockBinding>(FragmentFingerprintLockBinding::inflate) {

    private enum class Action { ENABLE, CHANGE, DISABLE }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.ivBack.setOnClickListener {
            findNavController().popBackStack()
        }

        renderFingerprintEnabled()
        AdPlacement.loadAndShowNative(viewLifecycleOwner, binding.fingerprintNativeAdContainer)
        if (isFingerprintEnabled() && arguments?.containsKey(ManageBackupLockDialog.ARG_DISABLE) == true) {
            val action = if (requireArguments().getBoolean(ManageBackupLockDialog.ARG_DISABLE)) {
                Action.DISABLE
            } else {
                Action.CHANGE
            }
            checkSupportAndAuthenticate(action)
        }
    }

    private fun renderFingerprintEnabled() {
        val enabled = isFingerprintEnabled()
        binding.switchFingerprint.apply {
            setOnCheckedChangeListener(null)
            isChecked = enabled
            setOnCheckedChangeListener { _, checked -> onFingerprintToggled(checked) }
        }
        binding.tvFingerprintStatus.isVisible = false
    }

    private fun onFingerprintToggled(checked: Boolean) {
        renderFingerprintEnabled()
        checkSupportAndAuthenticate(if (checked) Action.ENABLE else Action.DISABLE)
    }

    private fun checkSupportAndAuthenticate(action: Action) {
        when (BiometricManager.from(requireContext()).canAuthenticate(AUTHENTICATORS)) {
            BiometricManager.BIOMETRIC_SUCCESS -> startBiometricPrompt(action)
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> showStatus(R.string.fingerprint_not_supported)
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> showStatus(R.string.fingerprint_hardware_unavailable)
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> showStatus(R.string.fingerprint_none_enrolled)
            else -> showStatus(R.string.fingerprint_not_supported)
        }
    }

    private fun startBiometricPrompt(action: Action) {
        val title = if (action == Action.ENABLE) {
            R.string.fingerprint_prompt_title
        } else {
            R.string.verify_fingerprint_title
        }
        if (action != Action.ENABLE) binding.tvTitle.setText(title)
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(requireContext()),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val screen = bindingOrNull ?: return
                    screen.tvTitle.setText(R.string.fingerprint_lock)
                    applyVerifiedAction(action)
                }

                override fun onAuthenticationFailed() {
                    showStatus(R.string.fingerprint_failed)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    bindingOrNull?.tvTitle?.setText(R.string.fingerprint_lock)
                    renderStatus(errString, isError = true)
                }
            }
        )

        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(title))
                .setSubtitle(getString(R.string.fingerprint_prompt_subtitle))
                .setNegativeButtonText(getString(android.R.string.cancel))
                .setAllowedAuthenticators(AUTHENTICATORS)
                .build()
        )
    }

    private fun applyVerifiedAction(action: Action) {
        val context = requireContext()
        when (action) {
            Action.ENABLE -> {
                saveFingerprintEnabled(true)
                renderFingerprintEnabled()
                LockService.enableAndStart(context)
                showSetupSuccess(R.string.fingerprint_enabled) { findNavController().popBackStack() }
            }
            Action.CHANGE -> runCatching { startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
                .onFailure { showStatus(R.string.system_lock_settings_unavailable) }
            Action.DISABLE -> {
                saveFingerprintEnabled(false)
                renderFingerprintEnabled()
                if (!AppLockState.hasAnyLockEnabled(context)) LockService.stop(context)
                if (arguments?.getBoolean(ManageBackupLockDialog.ARG_DISABLE) == true) {
                    findNavController().popBackStack()
                }
            }
        }
    }

    private fun showStatus(messageRes: Int) {
        renderStatus(getString(messageRes), isError = messageRes != R.string.fingerprint_enabled)
    }

    private fun renderStatus(message: CharSequence, isError: Boolean) {
        val status = bindingOrNull?.tvFingerprintStatus ?: return
        status.text = message
        status.setTextColor(ContextCompat.getColor(status.context, if (isError) R.color.error else R.color.successStrong))
        status.isVisible = true
    }

    private fun saveFingerprintEnabled(enabled: Boolean) {
        requireContext()
            .getSharedPreferences(FINGERPRINT_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_FINGERPRINT_ENABLED, enabled)
            .apply()
    }

    private fun isFingerprintEnabled(): Boolean {
        return requireContext()
            .getSharedPreferences(FINGERPRINT_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_FINGERPRINT_ENABLED, false)
    }

    companion object {
        const val FINGERPRINT_PREFS = "fingerprint_lock_prefs"
        const val KEY_FINGERPRINT_ENABLED = "fingerprint_enabled"
        private const val AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_WEAK
    }
}
