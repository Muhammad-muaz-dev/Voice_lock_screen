package com.futurecode.voicelockscreen.ui.afterlogin

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.databinding.DialogEnableVoiceLockBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

internal class ManageBackupLockDialog : DialogFragment() {
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val arguments = requireArguments()
        val binding = DialogEnableVoiceLockBinding.inflate(layoutInflater)
        binding.voiceLockIcon.setImageResource(arguments.getInt(KEY_ICON))
        binding.dialogTitle.setText(arguments.getInt(KEY_TITLE))
        binding.dialogDescription.setText(R.string.manage_backup_lock_description)
        binding.closeDialog.setOnClickListener { dismiss() }
        binding.startVoiceSetup.setText(R.string.manage_backup_lock_change)
        binding.startVoiceSetup.setOnClickListener { select(disable = false) }
        binding.maybeLater.setText(R.string.manage_backup_lock_disable)
        binding.maybeLater.setOnClickListener { select(disable = true) }
        return MaterialAlertDialogBuilder(requireContext())
            .setBackground(ColorDrawable(Color.TRANSPARENT))
            .setView(binding.root)
            .create()
    }

    private fun select(disable: Boolean) {
        dismiss()
        parentFragmentManager.setFragmentResult(
            requireArguments().getString(KEY_REQUEST).orEmpty(),
            bundleOf(ARG_DISABLE to disable)
        )
    }

    companion object {
        const val ARG_DISABLE = "disable_backup_lock"
        private const val KEY_REQUEST = "backup_lock_request"
        private const val KEY_TITLE = "backup_lock_title"
        private const val KEY_ICON = "backup_lock_icon"

        fun newInstance(request: String, title: Int, icon: Int) = ManageBackupLockDialog().apply {
            arguments = bundleOf(KEY_REQUEST to request, KEY_TITLE to title, KEY_ICON to icon)
        }
    }
}
