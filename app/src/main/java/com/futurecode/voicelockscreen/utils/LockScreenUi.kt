package com.futurecode.voicelockscreen.utils

import android.text.format.DateFormat
import android.widget.Toast
import androidx.annotation.StringRes
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.databinding.ViewLockScreenBinding
import com.futurecode.voicelockscreen.security.SecureTimeStore
import com.futurecode.voicelockscreen.security.AppLockState
import java.text.SimpleDateFormat
import java.util.Date

enum class LockMethod(@StringRes val hint: Int) {
    TIME(R.string.time_lock_unlock),
    PIN(R.string.pin_unlock),
    PATTERN(R.string.draw_pattern_to_unlock),
    VOICE(R.string.tap_microphone),
    FINGERPRINT(R.string.touch_fingerprint_sensor)
}

object LockScreenUi {
    fun bind(
        binding: ViewLockScreenBinding,
        quote: String? = null,
        showClockAndQuote: Boolean? = null,
        onHelp: (() -> Unit)? = null,
        onUnlock: ((LockMethod) -> Unit)? = null
    ) {
        val context = binding.root.context
        val now = Date()
        val locale = context.resources.configuration.locales[0]
        binding.tvMainTime.text = DateFormat.getTimeFormat(context).format(now)
        val datePattern = DateFormat.getBestDateTimePattern(locale, "EEEMMMd")
        binding.tvDate.text = SimpleDateFormat(datePattern, locale).format(now)
        binding.tvQuote.text = quote ?: VoiceLockFeatureStore.lockQuote(context)
        binding.tvGreeting.setText(context.getTimeBasedGreetingRes())
        val show = showClockAndQuote ?: VoiceLockFeatureStore.showClockAndQuote(context)
        binding.timeCard.isVisible = show
        binding.quoteCard.isVisible = show
        binding.tvGreeting.isVisible = show

        if (onUnlock != null) {
            val methods = methodButtons(binding)
            methods.forEach { (method, button) ->
                button.isVisible = AppLockState.isUnlockMethodEnabled(context, method)
                button.setOnClickListener {
                    if (AppLockState.isUnlockMethodEnabled(context, method)) onUnlock(method)
                }
                button.isFocusable = button.isVisible
                button.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            }
            binding.lockShortcuts.isVisible = methods.any { (method, button) ->
                method != LockMethod.VOICE && button.isVisible
            }
            binding.lockHelp.setOnClickListener {
                if (onHelp != null) onHelp()
                else Toast.makeText(context, R.string.lock_screen_help_message, Toast.LENGTH_LONG).show()
            }
            val minTop = context.resources.getDimensionPixelSize(R.dimen.spacing_xxxl)
            val minBottom = context.resources.getDimensionPixelSize(R.dimen.spacing_xxl)
            ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
                val safe = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
                )
                binding.lockContent.updatePadding(
                    left = safe.left, top = maxOf(minTop, safe.top),
                    right = safe.right, bottom = maxOf(minBottom, safe.bottom)
                )
                insets
            }
            ViewCompat.requestApplyInsets(binding.root)
        } else {
            // Wallpaper previews are visual only. Keep the controls visible and the viewport scrollable.
            binding.methodTime.isVisible = SecureTimeStore.hasPin(context)
            listOf(binding.lockHelp, binding.methodPin, binding.methodPattern, binding.methodFingerprint, binding.methodTime, binding.micRings)
                .forEach { it.isClickable = false; it.isFocusable = false }
        }
    }

    fun select(binding: ViewLockScreenBinding, method: LockMethod) {
        val methods = methodButtons(binding)
        val active = method.takeIf { methods.getValue(it).isVisible }
            ?: methods.entries.firstOrNull { it.value.isVisible }?.key
        methods.forEach { (option, button) ->
            if (option != LockMethod.VOICE) button.isSelected = option == active
        }
        binding.tvSpeakHint.isVisible = active != null
        active?.let { binding.tvSpeakHint.setText(it.hint) }
    }

    private fun methodButtons(binding: ViewLockScreenBinding): Map<LockMethod, View> = linkedMapOf(
        LockMethod.VOICE to binding.micRings,
        LockMethod.PIN to binding.methodPin,
        LockMethod.PATTERN to binding.methodPattern,
        LockMethod.FINGERPRINT to binding.methodFingerprint,
        LockMethod.TIME to binding.methodTime
    )
}
