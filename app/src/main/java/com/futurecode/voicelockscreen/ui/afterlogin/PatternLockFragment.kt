package com.futurecode.voicelockscreen.ui.afterlogin

import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.navigation.fragment.findNavController
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.base.BaseFragment
import com.futurecode.voicelockscreen.databinding.FragmentPatternLockBinding
import com.futurecode.voicelockscreen.security.SecurePatternStore
import com.futurecode.voicelockscreen.security.AppLockState
import com.futurecode.voicelockscreen.service.LockService

class PatternLockFragment : BaseFragment<FragmentPatternLockBinding>(FragmentPatternLockBinding::inflate) {

    private var firstPattern: String? = null
    private var currentPatternVerified = false

    private fun needsVerification(): Boolean =
        !currentPatternVerified && SecurePatternStore.hasPattern(requireContext())

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (arguments?.getBoolean(ManageBackupLockDialog.ARG_DISABLE) == true && !needsVerification()) {
            findNavController().popBackStack()
            return
        }
        binding.ivBack.setOnClickListener { findNavController().popBackStack() }
        binding.btnStartOver.setOnClickListener {
            firstPattern = null
            binding.patternView.clearPattern()
            renderPrompt()
        }
        binding.patternView.useSetupAppearance()
        binding.patternView.onPatternComplete = ::handlePattern
        renderPrompt()
    }

    private fun handlePattern(sequence: String) {
        binding.patternView.clearPattern()
        if (needsVerification()) {
            val context = requireContext()
            if (!SecurePatternStore.verifyPattern(context, sequence)) {
                renderPrompt(
                    if (SecurePatternStore.getLockoutRemainingTime(context) > 0) {
                        R.string.lockout_too_many_attempts
                    } else {
                        R.string.pattern_wrong
                    }
                )
            } else if (arguments?.getBoolean(ManageBackupLockDialog.ARG_DISABLE) == true) {
                SecurePatternStore.clear(context)
                if (!AppLockState.hasAnyLockEnabled(context)) LockService.stop(context)
                findNavController().popBackStack()
            } else {
                currentPatternVerified = true
                renderPrompt()
            }
            return
        }
        if (sequence.count { it == '-' } < 3) {
            renderPrompt(R.string.pattern_too_short)
            return
        }

        val original = firstPattern
        when {
            original == null -> {
                firstPattern = sequence
                renderPrompt()
            }
            sequence != original -> renderPrompt(R.string.pattern_setup_retry)
            else -> {
                SecurePatternStore.savePattern(requireContext(), sequence)
                LockService.enableAndStart(requireContext())
                showSetupSuccess(R.string.pattern_saved) { findNavController().popBackStack() }
            }
        }
    }

    private fun renderPrompt(error: Int? = null) {
        val confirming = firstPattern != null
        val verifying = needsVerification()
        binding.tvTitle.setText(if (verifying) R.string.verify_pattern_title else R.string.pattern_setup_title)
        binding.tvPatternHint.isVisible = !verifying
        binding.btnStartOver.isVisible = confirming && !verifying
        binding.tvCreatePattern.setText(
            error ?: when {
                verifying -> R.string.verify_existing_pattern
                confirming -> R.string.pattern_setup_confirm
                else -> R.string.pattern_setup_draw
            }
        )
        binding.tvCreatePattern.setTextColor(
            ContextCompat.getColor(requireContext(), if (error == null) R.color.textPrimary else R.color.error)
        )
    }
}
