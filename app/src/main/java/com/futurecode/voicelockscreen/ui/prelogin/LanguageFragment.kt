package com.futurecode.voicelockscreen.ui.prelogin

import android.os.Bundle
import android.view.View
import androidx.navigation.fragment.findNavController
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.activity.MyApplication
import com.futurecode.voicelockscreen.adapter.LanguageAdapter
import com.futurecode.voicelockscreen.ads.AdPlacement
import com.futurecode.voicelockscreen.ads.AdViews
import com.futurecode.voicelockscreen.ads.AdsConfig
import com.futurecode.voicelockscreen.ads.AdsManager
import com.futurecode.voicelockscreen.ads.ScreenAdConfig
import com.futurecode.voicelockscreen.base.BaseFragment
import com.futurecode.voicelockscreen.databinding.FragmentLanguageBinding
import com.futurecode.voicelockscreen.model.LanguageOption

class LanguageFragment : BaseFragment<FragmentLanguageBinding>(FragmentLanguageBinding::inflate) {
    private lateinit var languageAdapter: LanguageAdapter
    private var selectedLanguageCode: String? = null
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val languages = languageOptions()
        val stored = savedInstanceState?.getString(STATE_SELECTION)
            ?: MyApplication.app.prefManager.selectedLanguage
        val supportedCodes = languages.map { it.code }.toSet()
        selectedLanguageCode = stored.substringBefore('-').let { if (it == "in") "id" else it }
            .takeIf { it in supportedCodes } ?: SYSTEM_DEFAULT_LANGUAGE_CODE

        languageAdapter = LanguageAdapter(languages, selectedLanguageCode) { language ->
            selectedLanguageCode = language.code
            languageAdapter.updateSelection(language.code)
        }
        binding.rvLanguages.adapter = languageAdapter
        binding.btnContinue.setOnClickListener { confirmLanguage() }
        showNativeAd()
    }

    /** Native at the bottom, only in the launch flow (not when opened from Settings). */
    private fun showNativeAd() {
        AdViews.clearOnDetach(binding.languageAdContainer)
        if (isFromSettings()) return
        val config = AdsConfig.languageAds
        if (!AdsConfig.adsAllowed) return
        if (config.native) {
            val nativeLayout = R.layout.layout_native_ad_onboarding
            val mediaSize = R.dimen.native_ad_language_media_size
            val nativeConfig = config.copy(nativeFormat = ScreenAdConfig.FORMAT_MEDIA)
            // The native was started during splash; this hands it over (or waits for it).
            AdViews.showNativeShimmer(binding.languageAdContainer, nativeConfig, nativeLayout, mediaSize)
            val requestToken = Any()
            binding.languageAdContainer.tag = requestToken
            AdsManager.takeLanguageNative { ad ->
                val b = bindingOrNull
                when {
                    b == null -> ad?.destroy()
                    b.languageAdContainer.tag !== requestToken -> ad?.destroy()
                    ad == null -> AdViews.clear(b.languageAdContainer)
                    else -> AdViews.showNative(b.languageAdContainer, ad, nativeConfig, nativeLayout, mediaSize)
                }
            }
        } else {
            AdPlacement.show(this, binding.languageAdContainer, config)
        }
    }

    private fun isFromSettings() = arguments?.getBoolean(ARG_RETURN_TO_SETTINGS, false) == true

    private fun confirmLanguage() {
        val languageCode = selectedLanguageCode
            ?.takeUnless { it == SYSTEM_DEFAULT_LANGUAGE_CODE }
            .orEmpty()
        if (isFromSettings()) {
            findNavController().popBackStack()
        } else {
            // Navigate before applying the locale: the locale change recreates the activity and the
            // restored back stack keeps the next screen.
            PreloginFlow.continueFrom(this, PreloginFlow.Step.LANGUAGE)
        }
        MyApplication.applyLanguage(languageCode)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_SELECTION, selectedLanguageCode)
    }

    private fun languageOptions(): List<LanguageOption> {
        fun option(code: String, label: String, country: String) =
            LanguageOption(
                code = code,
                name = if (code == SYSTEM_DEFAULT_LANGUAGE_CODE) {
                    getString(R.string.language_default_description)
                } else {
                    java.util.Locale.forLanguageTag(code).getDisplayLanguage(resources.configuration.locales[0])
                        .replaceFirstChar { it.titlecase(resources.configuration.locales[0]) }
                },
                nativeName = label,
                country = country
            )

        return listOf(
            option(SYSTEM_DEFAULT_LANGUAGE_CODE, getString(R.string.language_system_default), ""),
            option("hi", "हिन्दी", "IN"),
            option(ENGLISH_LANGUAGE_CODE, "English", "GB"),
            option("de", "Deutsch", "DE"),
            option("it", "Italiano", "IT"),
            option("ar", "العربية", "SA"),
            option("ja", "日本語", "JP"),
            option("ko", "한국어", "KR"),
            option("es", "Español", "ES"),
            option("id", "Bahasa Indonesia", "ID"),
            option("pt", "Português", "PT"),
            option("fr", "Français", "FR"),
            option("tr", "Türkçe", "TR"),
            option("ms", "Bahasa Melayu", "MY")
        )
    }

    companion object {
        const val ARG_RETURN_TO_SETTINGS = "return_to_settings"
        private const val SYSTEM_DEFAULT_LANGUAGE_CODE = "system_default"
        private const val ENGLISH_LANGUAGE_CODE = "en"
        private const val STATE_SELECTION = "language_selection"
    }
}
