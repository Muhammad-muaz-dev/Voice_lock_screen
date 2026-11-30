package com.futurecode.voicelockscreen.ui.intruder

import android.content.Context
import com.futurecode.voicelockscreen.R
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import android.widget.Toast
import kotlinx.coroutines.*

/** Plays bundled clips offline. All playback and player ownership stay on Main. */
internal class IntruderAlertPlayer(
    private val context: Context,
    private val settings: IntruderSettings
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    private var request = 0L
    private val voices = intArrayOf(R.raw.intruder_voice_1, R.raw.intruder_voice_2, R.raw.intruder_voice_3, R.raw.intruder_voice_4, R.raw.intruder_voice_5)
    private val sounds = intArrayOf(R.raw.intruder_alert_1, R.raw.intruder_alert_2, R.raw.intruder_alert_3, R.raw.intruder_alert_4, R.raw.intruder_alert_5, R.raw.intruder_alert_6)

    fun stop() { request++; job?.cancel() }
    fun previewVoice(index: Int) = play { clip(voices[index.coerceIn(voices.indices)]) }
    fun previewSound(index: Int) = play { clip(sounds[index.coerceIn(sounds.indices)]) }
    private fun play(block: suspend () -> Unit) {
        scope.launch {
            val currentRequest = ++request
            val previous = job
            previous?.cancelAndJoin()
            if (currentRequest != request) return@launch
            job = launch {
                try { block() }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (error: Exception) {
                    Log.w("IntruderAudio", "Unable to play alert", error)
                    Toast.makeText(context, R.string.intruder_audio_unavailable, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    fun onCaptured() = play {
        if (settings.shutterSound) clip(R.raw.intruder_shutter)
        if (settings.voiceAlert) clip(voices[settings.voiceOption.coerceIn(voices.indices)])
        if (settings.soundAlert) clip(sounds[settings.soundOption.coerceIn(sounds.indices)])
    }
    private suspend fun clip(resource: Int) {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val player = checkNotNull(MediaPlayer.create(context, resource, attributes, 0)) { "Unable to open alert clip" }
        try {
            val finished = CompletableDeferred<Unit>()
            player.setOnCompletionListener { finished.complete(Unit) }
            player.setOnErrorListener { _, what, extra ->
                finished.completeExceptionally(IllegalStateException("Audio playback failed: $what/$extra")); true
            }
            player.start()
            withTimeout(5_000) { finished.await() }
        } finally { player.release() }
    }
}

