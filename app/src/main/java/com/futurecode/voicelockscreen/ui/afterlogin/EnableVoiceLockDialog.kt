package com.futurecode.voicelockscreen.ui.afterlogin

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.fragment.app.DialogFragment
import com.futurecode.voicelockscreen.databinding.DialogEnableVoiceLockBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class EnableVoiceLockDialog : DialogFragment() {
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = DialogEnableVoiceLockBinding.inflate(layoutInflater)
        binding.closeDialog.setOnClickListener { dismiss() }
        binding.maybeLater.setOnClickListener { dismiss() }
        binding.startVoiceSetup.setOnClickListener {
            dismiss()
            parentFragmentManager.setFragmentResult(RESULT, Bundle())
        }
        return MaterialAlertDialogBuilder(requireContext())
            .setBackground(ColorDrawable(Color.TRANSPARENT))
            .setView(binding.root)
            .create()
    }

    companion object {
        const val RESULT = "enable_voice_lock_setup"
    }
}
