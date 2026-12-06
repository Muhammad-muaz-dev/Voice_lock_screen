package com.futurecode.voicelockscreen.ui.afterlogin

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.isVisible
import androidx.navigation.fragment.findNavController
import com.futurecode.voicelockscreen.BuildConfig
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.base.BaseFragment
import com.futurecode.voicelockscreen.databinding.FragmentSettingBinding
import com.futurecode.voicelockscreen.databinding.ItemSettingsRowBinding
import com.futurecode.voicelockscreen.db.PrefManager
import com.futurecode.voicelockscreen.ui.prelogin.LanguageFragment
import com.futurecode.voicelockscreen.security.AppLockState
import com.futurecode.voicelockscreen.security.SecureVoiceStore
import com.futurecode.voicelockscreen.service.LockService
import com.futurecode.voicelockscreen.utils.ThemeWallpaperStore
import com.futurecode.voicelockscreen.utils.VoiceLanguagePicker
import com.futurecode.voicelockscreen.utils.VoiceLockFeatureStore
import com.futurecode.voicelockscreen.utils.VoiceLockSwitchStore
import java.util.Locale

class SettingFragment : BaseFragment<FragmentSettingBinding>(FragmentSettingBinding::inflate) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        VoiceLockUi.lightStatusBar(this)
        binding.ivBack.setOnClickListener { findNavController().popBackStack() }
        binding.settingsPremium.isVisible = !prefManager.isPro
        binding.settingsPremium.setOnClickListener { findNavController().navigate(R.id.premiumFragment) }
        binding.settingsVersion.text = getString(R.string.settings_version, BuildConfig.VERSION_NAME)
        setupRows()
    }

    override fun onResume() {
        super.onResume()
        renderLockVoiceAction()
        renderSettingsValues()
    }

    private fun setupRows() {
        bindRow(binding.rowLockVoice, R.drawable.ic_settings_disable_lock, R.string.home_voice_title) {
            onLockVoiceTapped()
        }
        binding.rowLockVoice.ivChevron.visibility = View.INVISIBLE

        bindRow(binding.rowVoiceLanguage, R.drawable.ic_settings_mic, R.string.settings_voice_language) {
            VoiceLanguagePicker.show(requireContext(), ::renderSettingsValues)
        }
        bindRow(binding.rowSecurityQuestion, R.drawable.ic_security_question, R.string.settings_manage_security_questions) {
            findNavController().navigate(
                R.id.securityQuestionFragment,
                Bundle().apply { putBoolean(SecurityQuestionFragment.ARG_EDITING, true) }
            )
        }
        bindRow(binding.rowLanguage, R.drawable.ic_settings_translate, R.string.settings_app_language) {
            findNavController().navigate(
                R.id.languageFragment,
                Bundle().apply { putBoolean(LanguageFragment.ARG_RETURN_TO_SETTINGS, true) }
            )
        }
        bindRow(binding.rowTheme, R.drawable.ic_settings_palette, R.string.settings_change_theme) {
            findNavController().navigate(R.id.themesFragment)
        }
        bindRow(binding.rowRate, R.drawable.ic_settings_star, R.string.settings_rate_us) {
            VoiceLockUi.showRate(requireContext(), onNotReally = { sendFeedback() }, onLoveIt = { openStore() })
        }
        bindRow(binding.rowShare, R.drawable.ic_settings_share, R.string.settings_share_app) { shareApp() }
        bindRow(binding.rowPrivacy, R.drawable.ic_settings_privacy, R.string.settings_privacy_policy) { openPrivacyPolicy() }
        listOf(binding.rowShare, binding.rowRate, binding.rowPrivacy).forEach {
            it.ivChevron.setImageResource(R.drawable.ic_settings_external)
        }
    }

    private fun renderSettingsValues() {
        val screen = bindingOrNull ?: return
        val context = requireContext()
        val displayLocale = resources.configuration.locales[0]
        val appLanguage = AppCompatDelegate.getApplicationLocales()[0] ?: displayLocale
        val usingDefaultWallpaper = VoiceLockFeatureStore.customThemeUri(context) == null &&
            ThemeWallpaperStore.getSelectedWallpaperRes(context) == R.drawable.bg_lock_screen_default
        screen.rowVoiceLanguage.showValue(
            Locale.forLanguageTag(VoiceLanguagePicker.selected(context)).getDisplayLanguage(displayLocale)
                .replaceFirstChar { it.titlecase(displayLocale) }
        )
        screen.rowLanguage.showValue(
            appLanguage.getDisplayLanguage(displayLocale)
                .replaceFirstChar { it.titlecase(displayLocale) }
        )
        screen.rowTheme.showValue(
            getString(if (usingDefaultWallpaper) R.string.language_system_default else R.string.theme_applied)
        )
    }

    private fun ItemSettingsRowBinding.showValue(value: String) {
        tvValue.text = value
        tvValue.isVisible = value.isNotBlank()
    }

    private fun bindRow(row: ItemSettingsRowBinding, @DrawableRes icon: Int, @StringRes title: Int, action: () -> Unit) {
        row.ivIcon.setImageResource(icon)
        row.tvTitle.setText(title)
        row.root.setOnClickListener { action() }
    }

    // region Lock screen by voice

    private fun renderLockVoiceAction() {
        val row = bindingOrNull?.rowLockVoice ?: return
        val enabled = VoiceLockSwitchStore.isUnlockEffective(requireContext())
        row.tvTitle.setText(
            if (enabled) R.string.settings_disable_voice_lock else R.string.enable_voice_lock_title
        )
    }

    private fun onLockVoiceTapped() {
        val context = requireContext()
        val enable = !VoiceLockSwitchStore.isUnlockEffective(context)
        VoiceLockSwitchStore.setUnlockEnabled(context, enable)
        when {
            !enable -> if (!AppLockState.hasAnyLockEnabled(context)) LockService.stop(context)
            !SecureVoiceStore.hasPhrase(context) -> findNavController().navigate(R.id.voiceSetupFragment)
            !VoiceLockSwitchStore.hasRequiredPermissions(context) -> findNavController().navigate(
                R.id.permissionFragment,
                Bundle().apply { putString(PermissionFragment.ARG_TARGET, PermissionFragment.TARGET_HOME) }
            )
            else -> LockService.startIfNeeded(context)
        }
        renderLockVoiceAction()
    }

    // endregion

    // region Actions

    private fun shareApp() {
        val message = PrefManager.get(requireContext()).shareMessage.ifBlank {
            getString(R.string.share_app_message, getString(R.string.app_name), playStoreUrl())
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        runCatching { startActivity(Intent.createChooser(shareIntent, getString(R.string.share_app))) }
    }

    private fun sendFeedback() {
        val contact = PrefManager.get(requireContext()).contactUs.trim()
        val intent = if (contact.startsWith("http://") || contact.startsWith("https://")) {
            Intent(Intent.ACTION_VIEW, Uri.parse(contact))
        } else {
            Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:${contact.takeIf { it.contains("@") }.orEmpty()}")
                putExtra(Intent.EXTRA_SUBJECT, getString(R.string.feedback_email_subject, getString(R.string.app_name)))
            }
        }
        openIntent(intent, getString(R.string.no_app_found))
    }

    private fun openPrivacyPolicy() {
        val privacyUrl = PrefManager.get(requireContext()).privacyPolicy.trim()
        if (privacyUrl.isBlank()) {
            Toast.makeText(requireContext(), R.string.privacy_policy_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        openIntent(Intent(Intent.ACTION_VIEW, Uri.parse(privacyUrl)), getString(R.string.no_app_found))
    }

    private fun openStore() = openIntent(Intent(Intent.ACTION_VIEW, Uri.parse(playStoreUrl())), getString(R.string.no_app_found))

    private fun openIntent(intent: Intent, errorMessage: String) {
        val context = context ?: return
        runCatching { startActivity(intent) }
            .onFailure { Toast.makeText(context, errorMessage, Toast.LENGTH_SHORT).show() }
    }

    private fun playStoreUrl() = "https://play.google.com/store/apps/details?id=${requireContext().packageName}"

    // endregion
}
