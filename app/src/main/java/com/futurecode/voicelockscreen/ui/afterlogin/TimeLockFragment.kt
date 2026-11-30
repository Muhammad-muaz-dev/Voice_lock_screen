package com.futurecode.voicelockscreen.ui.afterlogin

import android.os.Bundle
import android.view.View
import android.widget.NumberPicker
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.databinding.ViewTimeLockBinding
import com.futurecode.voicelockscreen.security.AppLockState
import com.futurecode.voicelockscreen.security.SecureTimeStore
import com.futurecode.voicelockscreen.service.LockService
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class TimeLockFragment : Fragment(R.layout.view_time_lock) {
    private var pendingCode: String? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = ViewTimeLockBinding.bind(view)
        binding.root.background = null
        val context = requireContext()
        binding.timeBack.setOnClickListener { findNavController().navigateUp() }
        if (SecureTimeStore.hasPin(context)) {
            binding.timeTitle.setText(R.string.time_lock_change)
            bindTimeUnlock(view, viewLifecycleOwner.lifecycleScope) {
                MaterialAlertDialogBuilder(context)
                    .setTitle(R.string.time_lock_manage)
                    .setItems(arrayOf(getString(R.string.time_lock_change), getString(R.string.time_lock_disable))) { _, choice ->
                        if (choice == 0) bindEnrollment(binding)
                        else {
                            SecureTimeStore.clear(context)
                            if (!AppLockState.hasAnyLockEnabled(context)) LockService.stop(context)
                            findNavController().navigateUp()
                        }
                    }.show()
            }
        } else {
            bindEnrollment(binding)
        }
    }

    private fun bindEnrollment(binding: ViewTimeLockBinding) {
        pendingCode = null
        binding.timeTitle.setText(R.string.time_lock_setup)
        bindDial(binding, R.string.time_lock_hint_setup) { code ->
            val pending = pendingCode
            when {
                code == "0000" -> binding.timeHint.setText(R.string.time_lock_choose_non_default)
                pending == null -> {
                    pendingCode = code
                    binding.timeDial.setTime(0, 0)
                    binding.timeTitle.setText(R.string.time_lock_confirm)
                }
                code != pending -> binding.timeHint.setText(R.string.time_lock_mismatch)
                else -> saveTime(binding, code)
            }
        }
    }

    private fun saveTime(binding: ViewTimeLockBinding, code: String) {
        binding.root.background = null
        val context = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            binding.timeDial.isEnabled = false
            val saved = withContext(Dispatchers.IO) {
                runCatching { SecureTimeStore.savePin(context, code) }.isSuccess
            }
            if (saved) {
                LockService.startIfNeeded(context)
                findNavController().navigateUp()
            } else {
                binding.timeDial.isEnabled = true
                binding.timeHint.setText(R.string.time_lock_storage_error)
            }
        }
    }
}

internal fun bindTimeUnlock(
    view: View,
    scope: CoroutineScope,
    showBack: Boolean = true,
    onFailure: (() -> Unit)? = null,
    onUnlocked: () -> Unit
) {
    val binding = ViewTimeLockBinding.bind(view)
    val context = view.context.applicationContext
    binding.timeBack.isVisible = showBack
    binding.timeTitle.setText(R.string.time_lock_unlock)
    bindDial(binding, R.string.time_lock_hint_unlock) { code ->
        scope.launch {
            binding.timeDial.isEnabled = false
            val (valid, rejected) = withContext(Dispatchers.IO) {
                if (SecureTimeStore.getLockoutRemainingTime(context) > 0L) return@withContext false to false
                runCatching { SecureTimeStore.verifyPin(context, code) }
                    .fold(onSuccess = { it to !it }, onFailure = { false to false })
            }
            binding.timeDial.isEnabled = true
            if (!view.isAttachedToWindow) return@launch
            if (valid) onUnlocked()
            else {
                if (rejected) onFailure?.invoke()
                binding.timeDial.setTime(0, 0)
                binding.timeHint.setText(if (SecureTimeStore.getLockoutRemainingTime(context) > 0)
                    R.string.lockout_active else R.string.time_lock_wrong)
            }
        }
    }
}

private fun bindDial(binding: ViewTimeLockBinding, @StringRes hint: Int, submit: (String) -> Unit) {
    val digits = ContextCompat.getColor(binding.root.context, R.color.primary)
    val colon = ColorUtils.setAlphaComponent(digits, 0x73)
    binding.timeDial.onTimeChanged = { hour, minute ->
        binding.timeReadout.text = timeReadout(hour, minute, colon)
        binding.timeHint.setText(hint)
    }
    binding.timeDial.setTime(0, 0)
    binding.timeDial.setOnClickListener { submit(binding.timeDial.code) }
}

/** "HH:MM" with a lighter colon; digits keep the TextView's primary colour. */
private fun timeReadout(hour: Int, minute: Int, colonColor: Int): CharSequence {
    val text = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
    val index = text.indexOf(':')
    if (index < 0) return text
    return SpannableString(text).apply {
        setSpan(ForegroundColorSpan(colonColor), index, index + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
}