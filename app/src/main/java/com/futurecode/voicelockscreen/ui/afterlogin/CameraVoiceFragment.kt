package com.futurecode.voicelockscreen.ui.afterlogin

import android.Manifest
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.View
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.core.text.HtmlCompat
import androidx.core.view.isVisible
import androidx.navigation.fragment.findNavController
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.ads.AdPlacement
import com.futurecode.voicelockscreen.activity.OverlayGuideActivity
import com.futurecode.voicelockscreen.base.BaseFragment
import com.futurecode.voicelockscreen.databinding.FragmentCameraVoiceBinding
import com.futurecode.voicelockscreen.databinding.ItemCameraCommandBinding
import com.futurecode.voicelockscreen.utils.CameraSpeech
import com.futurecode.voicelockscreen.utils.LockPermissionHelper
import com.futurecode.voicelockscreen.utils.SpeechSession
import com.futurecode.voicelockscreen.utils.VoiceLockFeatureStore
import java.util.Locale

/**
 * Open Camera by Voice: permissions -> confirm voice (2 recordings) -> how it works
 * -> all set. Home controls whether the feature is enabled.
 */
class CameraVoiceFragment :
    BaseFragment<FragmentCameraVoiceBinding>(FragmentCameraVoiceBinding::inflate) {

    private enum class Step { PERMISSIONS, RECORD, HOW_IT_WORKS }

    private var step = Step.PERMISSIONS
    private var releasePermissionAd: (() -> Unit)? = null
    private var releaseRecordingAd: (() -> Unit)? = null
    private var recordings = 0
    private var listening = false
    private var progressAnimator: ValueAnimator? = null

    private var speechSession: SpeechSession? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val guideHandler = Handler(Looper.getMainLooper())

    private val singlePermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) toast(R.string.camera_permission_denied)
        refreshPermissionSwitches()
    }

    private val recordPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) startListening() else toast(R.string.camera_permission_denied)
    }

    // region Lifecycle

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        restoreState(savedInstanceState)
        if (step == Step.RECORD) loadRecordingAd()
        if (step == Step.PERMISSIONS) {
            releasePermissionAd = AdPlacement.loadAndShowNative(
                viewLifecycleOwner,
                binding.permissionNativeAd,
                R.layout.layout_native_ad_small,
                R.layout.layout_native_ad_shimmer_small
            )
        }
        setupHeader()
        setupPermissions()
        setupRecording()
        setupHowItWorks()
        setupBottomActions()
        setupBackHandling()
        render()
    }

    override fun onResume() {
        super.onResume()
        if (step == Step.PERMISSIONS) refreshPermissionSwitches()
    }

    override fun onDestroyView() {
        releasePermissionAd = null
        releaseRecordingAd = null
        listening = false
        progressAnimator?.cancel()
        progressAnimator = null
        speechSession?.release()
        speechSession = null
        tts?.shutdown()
        tts = null
        ttsReady = false
        super.onDestroyView()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_STEP, step.name)
        outState.putInt(KEY_RECORDINGS, recordings)
    }

    private fun restoreState(savedInstanceState: Bundle?) {
        if (savedInstanceState != null) {
            step = Step.entries.firstOrNull { it.name == savedInstanceState.getString(KEY_STEP) } ?: Step.HOW_IT_WORKS
            recordings = savedInstanceState.getInt(KEY_RECORDINGS)
            if (step == Step.RECORD && recordings >= REQUIRED_RECORDINGS) step = Step.HOW_IT_WORKS
            return
        }
        val context = requireContext()
        step = when {
            !hasAllPermissions() -> Step.PERMISSIONS
            VoiceLockFeatureStore.isCameraVoiceReady(context) -> Step.HOW_IT_WORKS
            else -> Step.RECORD
        }
    }

    // endregion

    // region Setup

    private fun setupHeader() {
        binding.btnBack.setOnClickListener { navigateBack() }
    }

    private fun setupPermissions() {
        binding.cameraPermissionRow.setOnClickListener { requestCameraPermission() }
        binding.switchCamera.setOnClickListener { requestCameraPermission() }
        binding.microphonePermissionRow.setOnClickListener { requestMicrophonePermission() }
        binding.switchMicrophone.setOnClickListener { requestMicrophonePermission() }
        binding.displayPermissionRow.setOnClickListener { requestOverlayPermission() }
        binding.switchDisplay.setOnClickListener { requestOverlayPermission() }
    }

    private fun setupRecording() {
        binding.tvRecordPrompt.text = boldText(R.string.camera_record_say, highlight = false)
        binding.recordMic.ivRecord.setOnClickListener { onRecordTapped() }
        binding.recordMic.ivRecording.setOnClickListener { onRecordTapped() }
    }

    private fun setupHowItWorks() {
        binding.tvWakeDescription.text = boldText(R.string.camera_wake_description, highlight = true)
        binding.btnHearWake.setOnClickListener { speak(R.string.camera_phrase_open) }
        bindCommand(binding.rowCapture, R.string.camera_command_capture, R.string.camera_phrase_capture)
        bindCommand(binding.rowOpenPhoto, R.string.camera_command_open_photo, R.string.camera_phrase_open_photo)
        bindCommand(binding.rowOpenVideo, R.string.camera_command_open_video, R.string.camera_phrase_open_video)
        bindCommand(binding.rowRecordVideo, R.string.camera_command_record, R.string.camera_phrase_record)
        bindCommand(binding.rowEndVideo, R.string.camera_command_end_record, R.string.camera_phrase_end_record)
    }

    private fun bindCommand(row: ItemCameraCommandBinding, @StringRes label: Int, @StringRes phrase: Int) {
        row.tvCommand.text = boldText(label, highlight = false)
        row.btnHearCommand.setOnClickListener { speak(phrase) }
    }

    private fun setupBottomActions() {
        binding.btnPrimary.setOnClickListener { onPrimaryTapped() }
    }

    private fun setupBackHandling() {
        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = navigateBack()
            }
        )
    }

    // endregion

    // region Events

    private fun onPrimaryTapped() {
        when (step) {
            Step.PERMISSIONS -> continueFromPermissions()
            Step.HOW_IT_WORKS -> finishSetup()
            else -> Unit
        }
    }

    private fun continueFromPermissions() {
        val context = requireContext()
        when {
            !hasPermission(Manifest.permission.CAMERA) -> requestCameraPermission()
            !hasPermission(Manifest.permission.RECORD_AUDIO) -> requestMicrophonePermission()
            !LockPermissionHelper.hasOverlayPermission(context) -> requestOverlayPermission()
            VoiceLockFeatureStore.isCameraVoiceReady(context) -> goTo(Step.HOW_IT_WORKS)
            else -> goTo(Step.RECORD)
        }
    }

    private fun onRecordTapped() {
        if (recordings >= REQUIRED_RECORDINGS) return
        if (listening) {
            speechSession?.stopListening()
            return
        }
        val needed = arrayOf(Manifest.permission.RECORD_AUDIO)
        if (needed.all(::hasPermission)) startListening() else recordPermissions.launch(needed)
    }

    private fun finishSetup() {
        VoiceLockFeatureStore.setCameraVoiceReady(requireContext(), true)
        showSetupSuccess(R.string.camera_all_set_title) { navigateBack() }
    }

    private fun navigateBack() {
        findNavController().popBackStack()
    }
    // endregion

    // region Permissions

    private fun hasPermission(permission: String) =
        ContextCompat.checkSelfPermission(requireContext(), permission) == PackageManager.PERMISSION_GRANTED

    private fun hasAllPermissions() =
        hasPermission(Manifest.permission.CAMERA) &&
            hasPermission(Manifest.permission.RECORD_AUDIO) &&
            LockPermissionHelper.hasOverlayPermission(requireContext())

    private fun requestCameraPermission() {
        if (hasPermission(Manifest.permission.CAMERA)) refreshPermissionSwitches()
        else singlePermission.launch(Manifest.permission.CAMERA)
    }

    private fun requestMicrophonePermission() {
        if (hasPermission(Manifest.permission.RECORD_AUDIO)) refreshPermissionSwitches()
        else singlePermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun requestOverlayPermission() {
        val context = requireContext()
        if (LockPermissionHelper.hasOverlayPermission(context)) {
            refreshPermissionSwitches()
            return
        }
        val activity = requireActivity()
        val opened = runCatching { activity.startActivity(LockPermissionHelper.overlaySettingsIntent(context)) }
        if (opened.isFailure) {
            refreshPermissionSwitches()
            return
        }
        // Settings forwards through a trampoline activity; launch the guide once that has
        // settled so it lands on top of the real settings page in the same task.
        guideHandler.postDelayed({
            if (!activity.isFinishing && !activity.isDestroyed) {
                activity.startActivity(Intent(activity, OverlayGuideActivity::class.java))
            }
        }, OVERLAY_GUIDE_DELAY_MS)
    }

    private fun refreshPermissionSwitches() {
        val b = bindingOrNull ?: return
        b.switchCamera.isChecked = hasPermission(Manifest.permission.CAMERA)
        b.switchMicrophone.isChecked = hasPermission(Manifest.permission.RECORD_AUDIO)
        b.switchDisplay.isChecked = LockPermissionHelper.hasOverlayPermission(requireContext())
    }

    // endregion

    // region Voice recording

    private fun startListening() {
        if (listening) return
        val context = requireContext()
        if (!CameraSpeech.hasInternet(context)) {
            toast(R.string.camera_voice_internet_required)
            return
        }
        if (!SpeechSession.isAvailable(context)) {
            toast(R.string.speech_not_available)
            return
        }
        listening = true
        renderListening(true)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, CameraSpeech.COMMAND_LANGUAGE)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
        }
        val session = speechSession ?: SpeechSession(context).also { speechSession = it }
        session.start(intent, recognitionListener)
        if (listening) {
            progressAnimator = binding.recordMic.startRecordingProgress {
                if (listening) speechSession?.stopListening()
            }
        }
    }

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onPartialResults(partialResults: Bundle?) = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        override fun onError(error: Int) {
            onRecognitionFinished(spoken = null)
        }

        override fun onResults(results: Bundle?) {
            val spoken = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull { VoiceSetupFragment.normalizePhrase(it) == CAMERA_PHRASE }
            onRecognitionFinished(spoken)
        }
    }

    private fun onRecognitionFinished(spoken: String?) {
        listening = false
        progressAnimator?.cancel()
        progressAnimator = null
        if (bindingOrNull == null || step != Step.RECORD) return
        renderListening(false)
        if (!CameraSpeech.hasInternet(requireContext())) {
            toast(R.string.camera_voice_internet_required)
            return
        }
        if (spoken == null) {
            showRecordingError()
            return
        }
        recordings += 1
        VoiceLockFeatureStore.saveCameraPhrase(requireContext(), spoken)
        renderRecording()
        if (recordings >= REQUIRED_RECORDINGS) {
            binding.recordingSteps.postDelayed({
                if (bindingOrNull != null && step == Step.RECORD) goTo(Step.HOW_IT_WORKS)
            }, RECORD_DONE_MS)
        }
    }

    // endregion

    // region Rendering

    private fun goTo(next: Step) {
        if (step == Step.PERMISSIONS && next != Step.PERMISSIONS) {
            releasePermissionAd?.invoke()
            releasePermissionAd = null
        }
        if (step == Step.RECORD && next != Step.RECORD) {
            releaseRecordingAd?.invoke()
            releaseRecordingAd = null
        }
        step = next
        if (step == Step.RECORD) loadRecordingAd()
        render()
        binding.contentScroll.scrollTo(0, 0)
    }

    private fun render() {
        binding.clPermissions.isVisible = step == Step.PERMISSIONS
        binding.clRecording.isVisible = step == Step.RECORD
        binding.clHowItWorks.isVisible = step == Step.HOW_IT_WORKS
        binding.recordPanel.isVisible = step == Step.RECORD
        binding.btnPrimary.isVisible = step in setOf(Step.PERMISSIONS, Step.HOW_IT_WORKS)

        when (step) {
            Step.PERMISSIONS -> renderPermissions()
            Step.RECORD -> renderRecording()
            Step.HOW_IT_WORKS -> renderHowItWorks()
        }
    }

    private fun renderPermissions() {
        setTitle(R.string.permissions_required, centered = false)
        binding.btnPrimary.setText(R.string.continue_text)
        refreshPermissionSwitches()
    }

    private fun loadRecordingAd() {
        releaseRecordingAd = AdPlacement.loadAndShowNative(
            viewLifecycleOwner,
            binding.recordingNativeAd,
            R.layout.layout_native_ad_onboarding,
            R.layout.layout_native_ad_shimmer_onboarding
        )
    }

    private fun renderRecording() {
        setTitle(R.string.confirm_your_voice, centered = false)
        val stage = recordings.coerceIn(0, REQUIRED_RECORDINGS - 1)
        val (title, description) = when (stage) {
            0 -> R.string.camera_recording_initial to R.string.camera_recording_initial_desc
            else -> R.string.camera_recording_second to R.string.camera_recording_second_desc
        }
        binding.tvRecordingTitle.setText(title)
        binding.tvRecordingDescription.setText(description)
        binding.tvRecordingDescription.setTextColor(ContextCompat.getColor(requireContext(), R.color.textSecondary))
        val context = requireContext()
        val numbers = java.text.NumberFormat.getIntegerInstance(resources.configuration.locales[0])
        listOf(binding.recordStep1, binding.recordStep2).forEachIndexed { index, indicator ->
            val number = index + 1
            val completed = recordings >= number
            indicator.text = numbers.format(number)
            indicator.setBackgroundResource(
                if (completed) R.drawable.bg_voice_step_active else R.drawable.bg_voice_step_inactive
            )
            indicator.setTextColor(ContextCompat.getColor(context, if (completed) R.color.white else R.color.primary))
            indicator.contentDescription = getString(
                if (completed) R.string.camera_recording_step_complete else R.string.camera_recording_step_pending,
                number
            )
        }
        binding.recordMic.ivRecord.isEnabled = recordings < REQUIRED_RECORDINGS
        renderListening(listening)
    }

    /** Error replaces the stage description so the record panel never shifts. */
    private fun showRecordingError() {
        binding.tvRecordingDescription.setText(R.string.we_couldnt_hear)
        binding.tvRecordingDescription.setTextColor(ContextCompat.getColor(requireContext(), R.color.error))
    }

    private fun renderListening(active: Boolean) {
        binding.recordMic.renderListening(active)
        if (active) renderRecordingDescriptionOnly()
        binding.tvRecordHint.setText(if (active) R.string.recording_listening else R.string.tap_to_record)
    }

    private fun renderRecordingDescriptionOnly() {
        val description = if (recordings == 0) {
            R.string.camera_recording_initial_desc
        } else {
            R.string.camera_recording_second_desc
        }
        binding.tvRecordingDescription.setText(description)
        binding.tvRecordingDescription.setTextColor(ContextCompat.getColor(requireContext(), R.color.textSecondary))
    }

    private fun renderHowItWorks() {
        setTitle(R.string.camera_how_it_works, centered = true)
        binding.btnPrimary.setText(R.string.continue_text)
    }

    private fun setTitle(@StringRes title: Int?, centered: Boolean) {
        binding.tvTitle.isVisible = title != null
        if (title == null) return
        binding.tvTitle.setText(title)
        val params = binding.tvTitle.layoutParams as ConstraintLayout.LayoutParams
        if (centered) {
            // Centre on the screen: mirror the back button's footprint on the end side.
            val inset = resources.getDimensionPixelSize(R.dimen.spacing_lg) + binding.btnBack.layoutParams.width
            params.startToEnd = ConstraintLayout.LayoutParams.UNSET
            params.startToStart = ConstraintLayout.LayoutParams.PARENT_ID
            params.marginStart = inset
            params.marginEnd = inset
        } else {
            params.startToStart = ConstraintLayout.LayoutParams.UNSET
            params.startToEnd = binding.btnBack.id
            params.marginStart = resources.getDimensionPixelSize(R.dimen.spacing_md)
            params.marginEnd = resources.getDimensionPixelSize(R.dimen.spacing_lg)
        }
        binding.tvTitle.layoutParams = params
        binding.tvTitle.gravity = if (centered) android.view.Gravity.CENTER else android.view.Gravity.START
    }

    // endregion

    // region Helpers

    /** Renders `<b>` markup; highlighted bold runs also use the brand colour. */
    private fun boldText(@StringRes res: Int, highlight: Boolean): CharSequence {
        val html = HtmlCompat.fromHtml(getString(res), HtmlCompat.FROM_HTML_MODE_LEGACY)
        val spannable = SpannableString(html)
        val primary = ContextCompat.getColor(requireContext(), R.color.primary)
        val ink = ContextCompat.getColor(requireContext(), R.color.primary_text)
        spannable.getSpans(0, spannable.length, StyleSpan::class.java)
            .filter { it.style == Typeface.BOLD }
            .forEach { span ->
                spannable.setSpan(
                    ForegroundColorSpan(if (highlight) primary else ink),
                    spannable.getSpanStart(span),
                    spannable.getSpanEnd(span),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        return spannable
    }

    private fun speak(@StringRes phrase: Int) {
        val text = getString(phrase)
        val engine = tts
        if (engine != null && ttsReady) {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, TTS_UTTERANCE)
            return
        }
        if (engine != null) return
        tts = TextToSpeech(requireContext().applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                tts?.language = Locale.US
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, TTS_UTTERANCE)
            }
        }
    }

    private fun toast(@StringRes message: Int) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    // endregion

    companion object {
        private const val KEY_STEP = "step"
        private const val KEY_RECORDINGS = "recordings"
        private const val CAMERA_PHRASE = "open camera"
        private const val REQUIRED_RECORDINGS = 2
        private const val TTS_UTTERANCE = "camera_phrase"

        private const val RECORD_DONE_MS = 700L
        private const val OVERLAY_GUIDE_DELAY_MS = 700L

    }
}
