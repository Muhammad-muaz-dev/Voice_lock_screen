package com.futurecode.voicelockscreen.utils

import android.content.Context
import android.net.Uri
import com.futurecode.voicelockscreen.R

object VoiceLockFeatureStore {
    private const val PREFS = "voice_lock_features"
    private const val KEY_CAMERA_PHRASE = "camera_phrase"
    private const val KEY_CAMERA_ENABLED = "camera_enabled"
    private const val KEY_CAMERA_VOICE_READY = "camera_voice_ready"
    private const val KEY_CAMERA_COACH_SHOWN = "camera_coach_shown"
    private const val KEY_QUOTE = "lock_quote"
    private const val KEY_SHOW_CLOCK_QUOTE = "show_clock_quote"
    private const val KEY_CUSTOM_URI = "custom_theme_uri"
    private const val KEY_NOTIF_ASKED = "notif_asked"

    fun cameraPhrase(context: Context) =
        prefs(context).getString(KEY_CAMERA_PHRASE, "open camera").orEmpty()

    fun saveCameraPhrase(context: Context, phrase: String) {
        prefs(context).edit().putString(KEY_CAMERA_PHRASE, phrase.lowercase().trim()).apply()
    }

    fun isCameraEnabled(context: Context) = prefs(context).getBoolean(KEY_CAMERA_ENABLED, false)

    fun setCameraEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_CAMERA_ENABLED, enabled).apply()
    }

    /** True once the user has recorded "Open Camera" three times. */
    fun isCameraVoiceReady(context: Context) = prefs(context).getBoolean(KEY_CAMERA_VOICE_READY, false)

    fun setCameraVoiceReady(context: Context, ready: Boolean) {
        prefs(context).edit().putBoolean(KEY_CAMERA_VOICE_READY, ready).apply()
    }

    fun isCameraCoachShown(context: Context) = prefs(context).getBoolean(KEY_CAMERA_COACH_SHOWN, false)

    fun setCameraCoachShown(context: Context) {
        prefs(context).edit().putBoolean(KEY_CAMERA_COACH_SHOWN, true).apply()
    }

    fun lockQuote(context: Context) =
        prefs(context).getString(KEY_QUOTE, null).orEmpty().ifBlank { quoteForTopic(context, "passion") }

    fun saveLockQuote(context: Context, quote: String) {
        prefs(context).edit().putString(KEY_QUOTE, quote).apply()
    }

    fun showClockAndQuote(context: Context) =
        prefs(context).getBoolean(KEY_SHOW_CLOCK_QUOTE, true)

    fun setShowClockAndQuote(context: Context, show: Boolean) {
        prefs(context).edit().putBoolean(KEY_SHOW_CLOCK_QUOTE, show).apply()
    }

    fun customThemeUri(context: Context): Uri? =
        prefs(context).getString(KEY_CUSTOM_URI, null)?.let(Uri::parse)

    fun saveCustomThemeUri(context: Context, uri: Uri?) {
        prefs(context).edit().putString(KEY_CUSTOM_URI, uri?.toString()).apply()
    }

    fun notesAsked(context: Context) = prefs(context).getBoolean(KEY_NOTIF_ASKED, false)

    fun setNotifAsked(context: Context) {
        prefs(context).edit().putBoolean(KEY_NOTIF_ASKED, true).apply()
    }

    fun quoteForTopic(context: Context, topic: String): String {
        val quoteRes = when (topic.lowercase()) {
            "passion" -> R.string.lock_quote_passion
            "growth" -> R.string.lock_quote_growth
            "vitality" -> R.string.lock_quote_vitality
            "aspire" -> R.string.lock_quote_aspire
            "wisdom" -> R.string.lock_quote_wisdom
            "courage" -> R.string.lock_quote_courage
            "harmony" -> R.string.lock_quote_harmony
            "gratitude" -> R.string.lock_quote_gratitude
            "dreams" -> R.string.lock_quote_dreams
            else -> R.string.lock_quote_hope
        }
        return context.getString(quoteRes)
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
