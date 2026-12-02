package com.futurecode.voicelockscreen.ui.intruder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.futurecode.voicelockscreen.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.io.File

internal class IntruderSettings(private val context: Context) {
    private val prefs = context.getSharedPreferences("intruder_selfie", Context.MODE_PRIVATE)
    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(value) { prefs.edit().putBoolean("enabled", value).apply() }
    var onboarded: Boolean
        get() = prefs.getBoolean("onboarded", false)
        set(value) { prefs.edit().putBoolean("onboarded", value).apply() }
    var threshold: Int
        get() = prefs.getInt("threshold", 1).coerceIn(1, 6)
        set(value) { prefs.edit().putInt("threshold", value.coerceIn(1, 6)).apply() }
    var shutterSound: Boolean
        get() = prefs.getBoolean("shutter", true)
        set(value) { prefs.edit().putBoolean("shutter", value).apply() }
    var voiceAlert: Boolean
        get() = prefs.getBoolean("voice", false)
        set(value) { prefs.edit().putBoolean("voice", value).apply() }
    var soundAlert: Boolean
        get() = prefs.getBoolean("sound", false)
        set(value) { prefs.edit().putBoolean("sound", value).apply() }
    var voiceOption: Int
        get() = prefs.getInt("voice_option", 0)
        set(value) { prefs.edit().putInt("voice_option", value).apply() }
    var soundOption: Int
        get() = prefs.getInt("sound_option", 0)
        set(value) { prefs.edit().putInt("sound_option", value).apply() }

    /** True once the camera prompt has been launched from the Intruder home screen. */
    var cameraAsked: Boolean
        get() = prefs.getBoolean("camera_asked", false)
        set(value) { prefs.edit().putBoolean("camera_asked", value).apply() }

    fun hasCameraPermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    fun hasNotificationPermission() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
}

internal data class IntruderPhoto(val file: File, val time: Long, val attempt: Int, val method: String) {
    companion object {
        fun all(context: Context): List<IntruderPhoto> =
            File(context.filesDir, "intruder_selfies").listFiles().orEmpty().asSequence()
                .filter { it.extension == "jpg" }.mapNotNull { file ->
                    val parts = file.nameWithoutExtension.split('_')
                    val time = parts.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
                    val attempt = parts.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
                    val method = parts.getOrNull(2) ?: return@mapNotNull null
                    IntruderPhoto(file, time, attempt, method)
                }.sortedByDescending { it.time }.toList()
    }
}

internal class IntruderSession {
    private var attempts = 0
    private var captured = false
    private var pending = false

    fun recordFailure(context: Context, scope: CoroutineScope, method: String) {
        val app = context.applicationContext
        val settings = IntruderSettings(app)
        if (!settings.enabled || !settings.hasCameraPermission() || captured) return
        val attempt = ++attempts
        if (attempt < settings.threshold || pending) return
        pending = true
        scope.launch {
            val acquired = cameraLock.tryLock()
            try {
                if (!acquired) return@launch
                captured = settings.enabled && IntruderCaptureUseCase(app).capture(attempt, method)
                if (captured) {
                    IntruderAlertPlayer(app, settings).onCaptured()
                    runCatching { notifyCapture(app) }
                }
            } finally {
                pending = false
                if (acquired) cameraLock.unlock()
            }
        }
    }

    private fun notifyCapture(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(
                CHANNEL, context.getString(R.string.intruder_title), NotificationManager.IMPORTANCE_LOW
            ))
        }
        manager.notify(771, NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_lock_closed)
            .setContentTitle(context.getString(R.string.intruder_title))
            .setContentText(context.getString(R.string.intruder_alert_message, context.getString(R.string.app_name)))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build())
    }

    private companion object {
        val cameraLock = Mutex()
        const val CHANNEL = "intruder_capture"
    }
}
