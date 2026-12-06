package com.futurecode.voicelockscreen.ui.intruder

import android.Manifest
import android.content.Intent
import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.ads.AdPlacement
import com.futurecode.voicelockscreen.ads.AdsConfig
import com.futurecode.voicelockscreen.databinding.BottomSheetIntruderOptionsBinding
import com.futurecode.voicelockscreen.databinding.ItemIntruderOptionBinding
import com.futurecode.voicelockscreen.databinding.FragmentIntruderOnboardingBinding
import com.futurecode.voicelockscreen.databinding.FragmentIntruderSelfieDetailBinding
import com.futurecode.voicelockscreen.databinding.FragmentIntruderSelfieListBinding
import com.futurecode.voicelockscreen.databinding.ItemIntruderSelfieBinding
import com.futurecode.voicelockscreen.databinding.FragmentIntruderSettingsBinding
import com.futurecode.voicelockscreen.databinding.ItemIntruderSettingsRowBinding
import com.futurecode.voicelockscreen.databinding.ItemIntruderDateHeaderBinding
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

class IntruderOnboardingFragment : Fragment(R.layout.fragment_intruder_onboarding) {
    private val camera = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) completeSetup() else view?.let { root ->
            FragmentIntruderOnboardingBinding.bind(root).btnSettings.isVisible = true
        }
    }
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentIntruderOnboardingBinding.bind(view)
        binding.btnBack.setOnClickListener { findNavController().popBackStack() }
        binding.btnAllow.setOnClickListener { requestCamera() }
        binding.cardCameraPermission.setOnClickListener { requestCamera() }
        binding.cardNotificationPermission.setOnClickListener {
            if (Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", requireContext().packageName, null)))
        }
    }

    private fun requestCamera() {
        if (IntruderSettings(requireContext()).hasCameraPermission()) completeSetup()
        else camera.launch(Manifest.permission.CAMERA)
    }

    private fun completeSetup() {
        IntruderSettings(requireContext()).apply {
            onboarded = true
            enabled = true
        }
        findNavController().navigate(R.id.action_intruderOnboarding_to_list)
    }
}

class IntruderSelfieListFragment : Fragment(R.layout.fragment_intruder_selfie_list) {
    private val settings get() = IntruderSettings(requireContext())
    /** The explanation sheet is offered once per visit to this screen (kept across rotation). */
    private var promptOffered = false
    /** User went to system settings from the sheet; enable the feature if they grant camera there. */
    private var enableAfterSettings = false
    private var askedBeforeRequest = false
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val context = context ?: return@registerForActivityResult
        val intruder = IntruderSettings(context)
        if (intruder.hasCameraPermission()) {
            intruder.onboarded = true
            intruder.enabled = true
        } else if (askedBeforeRequest && !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
            // "Don't ask again" / permanently denied: the system no longer shows its prompt.
            showPermissionDialog(settingsMode = true)
        }
        view?.let { renderSwitch(FragmentIntruderSelfieListBinding.bind(it)) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        promptOffered = savedInstanceState?.getBoolean(KEY_PROMPT_OFFERED) ?: false
        enableAfterSettings = savedInstanceState?.getBoolean(KEY_ENABLE_AFTER_SETTINGS) ?: false
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_PROMPT_OFFERED, promptOffered)
        outState.putBoolean(KEY_ENABLE_AFTER_SETTINGS, enableAfterSettings)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentIntruderSelfieListBinding.bind(view)
        binding.btnBack.setOnClickListener { findNavController().popBackStack() }
        binding.rvSelfies.layoutManager = GridLayoutManager(requireContext(), 2).apply {
            spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int): Int =
                    if (binding.rvSelfies.adapter?.getItemViewType(position) == PhotoAdapter.DATE) 2 else 1
            }
        }
        binding.btnCaptureAfter.contentDescription = getString(R.string.intruder_settings_title)
        binding.btnCaptureAfter.setOnClickListener { findNavController().navigate(R.id.intruderSettingsFragment) }
        childFragmentManager.setFragmentResultListener(IntruderPermissionDialog.RESULT_KEY, viewLifecycleOwner) { _, result ->
            if (!result.getBoolean(IntruderPermissionDialog.RESULT_ALLOW)) return@setFragmentResultListener
            if (result.getBoolean(IntruderPermissionDialog.RESULT_SETTINGS)) {
                enableAfterSettings = true
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", requireContext().packageName, null)))
            } else {
                requestIntruderPermissions()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val binding = FragmentIntruderSelfieListBinding.bind(requireView())
        if (enableAfterSettings && settings.hasCameraPermission()) {
            settings.onboarded = true
            settings.enabled = true
        }
        if (settings.hasCameraPermission()) enableAfterSettings = false
        renderSwitch(binding)
        loadPhotos(binding)
        if (!promptOffered && !settings.hasCameraPermission()) {
            promptOffered = true
            showPermissionDialog(isCameraPermanentlyDenied())
        }
    }

    private fun renderSwitch(binding: FragmentIntruderSelfieListBinding) {
        binding.switchIntruderSelfie.setOnCheckedChangeListener(null)
        binding.switchIntruderSelfie.isChecked = settings.enabled && settings.hasCameraPermission()
        binding.switchIntruderSelfie.setOnCheckedChangeListener { _, enabled ->
            if (enabled && !settings.hasCameraPermission()) {
                // Stay off until the user agrees in the sheet and grants camera.
                renderSwitch(binding)
                showPermissionDialog(isCameraPermanentlyDenied())
            } else {
                settings.enabled = enabled
            }
        }
    }

    private fun requestIntruderPermissions() {
        val intruder = settings
        askedBeforeRequest = intruder.cameraAsked
        intruder.cameraAsked = true
        val request = buildList {
            add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= 33 && !intruder.hasNotificationPermission()) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissions.launch(request.toTypedArray())
    }

    private fun isCameraPermanentlyDenied() = settings.cameraAsked && !settings.hasCameraPermission() &&
        !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)

    private fun showPermissionDialog(settingsMode: Boolean) {
        if (!isAdded || childFragmentManager.isStateSaved) return
        if (childFragmentManager.findFragmentByTag(IntruderPermissionDialog.TAG) != null) return
        IntruderPermissionDialog.newInstance(settingsMode).show(childFragmentManager, IntruderPermissionDialog.TAG)
    }

    private fun loadPhotos(binding: FragmentIntruderSelfieListBinding) {
        val app = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val photos = withContext(Dispatchers.IO) { IntruderPhoto.all(app) }
            binding.progressBar.isVisible = false
            binding.rvSelfies.isVisible = photos.isNotEmpty()
            binding.emptyGroup.isVisible = photos.isEmpty()
            binding.tvEmptyTitle.setText(R.string.intruder_empty_title)
            binding.tvEmptySubtitle.setText(R.string.intruder_empty_subtitle)
            val adapter = PhotoAdapter(photos, onSelectionChanged = { selected ->
                binding.btnToolbarDelete.isVisible = selected
            }) { photo ->
                findNavController().navigate(R.id.intruderSelfieDetailFragment, Bundle().apply {
                    putString(PHOTO_NAME, photo.file.name)
                })
            }
            binding.rvSelfies.adapter = adapter
            binding.btnToolbarDelete.isVisible = false
            binding.btnToolbarDelete.setOnClickListener {
                val selected = adapter.selectedPhotos()
                if (selected.isEmpty()) {
                    Toast.makeText(requireContext(), R.string.intruder_select_photos, Toast.LENGTH_SHORT).show()
                } else {
                    confirmDelete(selected) { loadPhotos(binding) }
                }
            }
        }
    }

    private companion object {
        const val KEY_PROMPT_OFFERED = "intruder_prompt_offered"
        const val KEY_ENABLE_AFTER_SETTINGS = "intruder_enable_after_settings"
    }
}

class IntruderSettingsFragment : Fragment(R.layout.fragment_intruder_settings) {
    private val settings by lazy { IntruderSettings(requireContext().applicationContext) }
    private val audio by lazy { IntruderAlertPlayer(requireContext().applicationContext, settings) }
    private var attemptPopup: androidx.appcompat.widget.ListPopupWindow? = null
    private var optionsSheet: BottomSheetDialog? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentIntruderSettingsBinding.bind(view)
        binding.back.setOnClickListener { findNavController().navigateUp() }
        bindAction(binding.attempts, R.string.intruder_attempt_limit, R.drawable.ic_intruder_settings_mask) {
            chooseThreshold(binding)
        }
        binding.attempts.chevron.rotation = 90f
        bindToggle(binding.shutter, R.string.intruder_shutter_sound, R.drawable.ic_feature_camera, settings.shutterSound) {
            settings.shutterSound = it
        }
        bindToggle(binding.voice, R.string.intruder_voice_alert, R.drawable.ic_intruder_settings_voice, settings.voiceAlert) {
            settings.voiceAlert = it
            renderChoices(binding)
        }
        bindToggle(binding.sound, R.string.intruder_sound_alert, R.drawable.ic_intruder_settings_alarm, settings.soundAlert) {
            settings.soundAlert = it
            renderChoices(binding)
        }
        bindPreview(binding.voice, R.string.intruder_preview_voice) { audio.previewVoice(settings.voiceOption) }
        bindPreview(binding.sound, R.string.intruder_preview_sound) { audio.previewSound(settings.soundOption) }
        bindAction(binding.voiceOptions, R.string.intruder_voice_options, R.drawable.ic_pl_volume) {
            chooseAlert(binding, voice = true)
        }
        bindAction(binding.soundOptions, R.string.intruder_sound_options, R.drawable.ic_intruder_settings_alarm) {
            chooseAlert(binding, voice = false)
        }
        renderChoices(binding)
        if (AdsConfig.intruderSettingsNative) {
            AdPlacement.loadAndShowNative(viewLifecycleOwner, binding.intruderSettingsNative)
        }
    }

    private fun bindAction(row: ItemIntruderSettingsRowBinding, title: Int, icon: Int, open: () -> Unit) {
        row.title.setText(title)
        row.icon.setImageResource(icon)
        row.chevron.isVisible = true
        row.chevron.contentDescription = getString(title)
        row.chevron.setOnClickListener { open() }
        row.root.setOnClickListener { open() }
    }

    private fun bindToggle(row: ItemIntruderSettingsRowBinding, title: Int, icon: Int, checked: Boolean, save: (Boolean) -> Unit) {
        row.title.setText(title)
        row.icon.setImageResource(icon)
        row.switchRow.isVisible = true
        row.switchRow.contentDescription = getString(title)
        row.switchRow.isChecked = checked
        row.switchRow.setOnCheckedChangeListener { _, enabled -> save(enabled) }
        row.root.setOnClickListener { row.switchRow.toggle() }
    }

    private fun bindPreview(row: ItemIntruderSettingsRowBinding, description: Int, play: () -> Unit) {
        row.preview.isVisible = true
        row.preview.contentDescription = getString(description)
        row.preview.setOnClickListener { play() }
    }

    private fun renderChoices(binding: FragmentIntruderSettingsBinding) {
        val phrase = resources.getStringArray(R.array.intruder_voice_phrases)[settings.voiceOption.coerceIn(0, 4)]
        val sound = getString(R.string.intruder_alert_number, settings.soundOption.coerceIn(0, 5) + 1)
        binding.attempts.subtitle.text = getString(R.string.intruder_capture_after_attempts, settings.threshold)
        binding.attempts.subtitle.isVisible = true
        binding.voice.subtitle.text = phrase
        binding.voice.subtitle.isVisible = !settings.voiceAlert
        binding.voiceOptions.root.isVisible = settings.voiceAlert
        binding.voiceOptions.subtitle.text = phrase
        binding.voiceOptions.subtitle.isVisible = true
        binding.sound.subtitle.text = sound
        binding.sound.subtitle.isVisible = !settings.soundAlert
        binding.soundOptions.root.isVisible = settings.soundAlert
        binding.soundOptions.subtitle.text = sound
        binding.soundOptions.subtitle.isVisible = true
    }

    private fun chooseThreshold(binding: FragmentIntruderSettingsBinding) {
        if (attemptPopup?.isShowing == true) return
        val options = (1..6).map { resources.getQuantityString(R.plurals.intruder_attempts, it, it) }
        val context = requireContext()
        val width = (144 * resources.displayMetrics.density).toInt()
        val popup = androidx.appcompat.widget.ListPopupWindow(context).apply {
            setAdapter(android.widget.ArrayAdapter(context, android.R.layout.simple_list_item_activated_1, options))
            anchorView = binding.attempts.chevron
            setWidth(width)
            setDropDownGravity(android.view.Gravity.END)
            isModal = true
            setOnItemClickListener { _, _, position, _ ->
                settings.threshold = position + 1
                renderChoices(binding)
                dismiss()
            }
            setOnDismissListener {
                binding.attempts.chevron.rotation = 90f
                attemptPopup = null
            }
        }
        attemptPopup = popup
        binding.attempts.chevron.rotation = 270f
        popup.show()
        popup.listView?.choiceMode = android.widget.ListView.CHOICE_MODE_SINGLE
        popup.setSelection(settings.threshold - 1)
    }

    private fun chooseAlert(binding: FragmentIntruderSettingsBinding, voice: Boolean) {
        optionsSheet?.dismiss()
        audio.stop()
        val sheet = BottomSheetDialog(requireContext())
        optionsSheet = sheet
        val content = BottomSheetIntruderOptionsBinding.inflate(layoutInflater)
        val options = if (voice) resources.getStringArray(R.array.intruder_voice_phrases).toList()
            else (1..6).map { getString(R.string.intruder_alert_number, it) }
        var selected = (if (voice) settings.voiceOption else settings.soundOption).coerceIn(options.indices)
        content.tvTitle.text = getString(R.string.intruder_alert_after_attempts, settings.threshold)
        content.btnClose.setOnClickListener { sheet.dismiss() }
        val rows = options.mapIndexed { index, text ->
            ItemIntruderOptionBinding.inflate(layoutInflater, content.optionsContainer, true).apply {
                tvOption.text = text
                root.isSelected = index == selected
                btnPreview.contentDescription = getString(R.string.intruder_preview_option, text)
                btnPreview.setOnClickListener {
                    if (voice) audio.previewVoice(index) else audio.previewSound(index)
                }
            }.root
        }
        rows.forEachIndexed { index, row ->
            row.setOnClickListener {
                selected = index
                rows.forEachIndexed { item, option -> option.isSelected = item == selected }
            }
        }
        content.btnSave.setOnClickListener {
            if (voice) settings.voiceOption = selected else settings.soundOption = selected
            renderChoices(binding)
            sheet.dismiss()
        }
        sheet.setOnDismissListener {
            audio.stop()
            if (optionsSheet === sheet) optionsSheet = null
        }
        sheet.setContentView(content.root)
        sheet.show()
        sheet.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            ?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        sheet.behavior.state = com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
    }

    override fun onStop() {
        attemptPopup?.dismiss()
        optionsSheet?.dismiss()
        audio.stop()
        super.onStop()
    }
}


class IntruderSelfieDetailFragment : Fragment(R.layout.fragment_intruder_selfie_detail) {
    private var photo: IntruderPhoto? = null
    private val export = registerForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { uri ->
        val item = photo ?: return@registerForActivityResult
        if (uri == null) return@registerForActivityResult
        val resolver = requireContext().contentResolver
        viewLifecycleOwner.lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    checkNotNull(resolver.openOutputStream(uri)).use { output ->
                        item.file.inputStream().use { it.copyTo(output) }
                    }
                }.isSuccess
            }
            Toast.makeText(requireContext(), if (saved) R.string.intruder_exported else R.string.intruder_export_failed, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentIntruderSelfieDetailBinding.bind(view)
        val name = arguments?.getString(PHOTO_NAME)
        val navigator = findNavController()
        binding.btnBack.setOnClickListener { navigator.popBackStack() }
        binding.btnDismiss.setOnClickListener { navigator.popBackStack() }
        val app = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val item = withContext(Dispatchers.IO) { IntruderPhoto.all(app).firstOrNull { it.file.name == name } }
            if (item == null) {
                navigator.popBackStack()
                return@launch
            }
            photo = item
            Glide.with(view).load(item.file).into(binding.ivSelfie)
            binding.tvAttempt.text = getString(R.string.intruder_attempt_number, item.attempt)
            binding.tvAppName.setText(R.string.app_name)
            binding.tvUnlockMethod.setText(when (item.method) {
                "pattern" -> R.string.pattern_lock
                "time" -> R.string.home_time_lock
                "voice" -> R.string.voice_lock
                "fingerprint" -> R.string.fingerprint
                else -> R.string.pin_lock
            })
            binding.tvTime.text = DateFormat.getDateTimeInstance().format(Date(item.time))
            val save = View.OnClickListener {
                if (Build.VERSION.SDK_INT >= 29) saveToGallery(item) else export.launch(item.file.name)
            }
            binding.btnSave.setOnClickListener(save)
            binding.btnDownload.setOnClickListener(save)
            binding.btnDelete.setOnClickListener { confirmDelete(listOf(item)) { navigator.popBackStack() } }
        }
    }
    @androidx.annotation.RequiresApi(29)
    private fun saveToGallery(photo: IntruderPhoto) {
        val resolver = requireContext().contentResolver
        viewLifecycleOwner.lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, photo.file.name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Voice Lock")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                runCatching {
                    val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
                    try {
                        checkNotNull(resolver.openOutputStream(uri)).use { output ->
                            photo.file.inputStream().use { it.copyTo(output) }
                        }
                        values.clear()
                        values.put(MediaStore.Images.Media.IS_PENDING, 0)
                        check(resolver.update(uri, values, null, null) > 0)
                    } catch (error: Exception) {
                        runCatching { resolver.delete(uri, null, null) }
                        throw error
                    }
                }.isSuccess
            }
            Toast.makeText(requireContext(), if (saved) R.string.intruder_image_saved_gallery else R.string.intruder_export_failed, Toast.LENGTH_SHORT).show()
        }
    }
}

private class PhotoAdapter(
    photos: List<IntruderPhoto>,
    private val onSelectionChanged: (Boolean) -> Unit,
    private val open: (IntruderPhoto) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    private sealed interface Row {
        data class DateHeader(val label: String) : Row
        data class Selfie(val photo: IntruderPhoto) : Row
    }

    private val rows = buildList {
        val format = DateFormat.getDateInstance(DateFormat.LONG)
        photos.groupBy { format.format(Date(it.time)) }.forEach { (date, entries) ->
            add(Row.DateHeader(date))
            entries.forEach { add(Row.Selfie(it)) }
        }
    }
    private val selected = mutableSetOf<IntruderPhoto>()
    private class PhotoHolder(val binding: ItemIntruderSelfieBinding) : RecyclerView.ViewHolder(binding.root)
    private class DateHolder(val binding: ItemIntruderDateHeaderBinding) : RecyclerView.ViewHolder(binding.root)

    override fun getItemCount() = rows.size
    override fun getItemViewType(position: Int) = if (rows[position] is Row.DateHeader) DATE else PHOTO

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == DATE) DateHolder(ItemIntruderDateHeaderBinding.inflate(inflater, parent, false))
        else PhotoHolder(ItemIntruderSelfieBinding.inflate(inflater, parent, false))
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = rows[position]) {
            is Row.DateHeader -> (holder as DateHolder).binding.root.text = row.label
            is Row.Selfie -> bindPhoto((holder as PhotoHolder).binding, row.photo)
        }
    }

    private fun bindPhoto(binding: ItemIntruderSelfieBinding, photo: IntruderPhoto) {
        val context = binding.root.context
        Glide.with(binding.root).load(photo.file).into(binding.ivSelfie)
        binding.tvAppName.setText(R.string.app_name)
        binding.tvAttempt.text = context.getString(R.string.intruder_attempt_number, photo.attempt)
        binding.ivSelectionCheck.isVisible = photo in selected
        binding.root.setOnClickListener {
            if (selected.isEmpty()) open(photo) else toggle(binding, photo)
        }
        binding.root.setOnLongClickListener {
            toggle(binding, photo)
            true
        }
    }

    private fun toggle(binding: ItemIntruderSelfieBinding, photo: IntruderPhoto) {
        if (!selected.add(photo)) selected.remove(photo)
        onSelectionChanged(selected.isNotEmpty())
        binding.ivSelectionCheck.isVisible = photo in selected
    }

    fun selectedPhotos() = selected.toList()

    companion object {
        const val DATE = 0
        private const val PHOTO = 1
    }
}


private fun Fragment.confirmDelete(photos: List<IntruderPhoto>, done: () -> Unit) {
    MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.intruder_delete_photos)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(R.string.intruder_delete) { _, _ ->
            viewLifecycleOwner.lifecycleScope.launch {
                val deleted = withContext(Dispatchers.IO) { photos.map { it.file.delete() }.all { it } }
                if (!deleted) Toast.makeText(requireContext(), R.string.intruder_delete_failed, Toast.LENGTH_SHORT).show()
                done()
            }
        }.show()
}

internal const val PHOTO_NAME = "intruder_photo_name"
