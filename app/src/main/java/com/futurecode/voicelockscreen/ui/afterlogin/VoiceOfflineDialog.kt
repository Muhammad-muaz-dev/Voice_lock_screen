package com.futurecode.voicelockscreen.ui.afterlogin

import android.app.Dialog
import android.os.Bundle
import android.view.View
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.utils.CameraSpeech
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class VoiceOfflineDialog : DialogFragment() {
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val content = layoutInflater.inflate(R.layout.dialog_voice_offline, null)
        val dialog = MaterialAlertDialogBuilder(requireContext()).setView(content).create()
        content.findViewById<View>(R.id.retryVoice).setOnClickListener {
            if (CameraSpeech.hasInternet(requireContext())) {
                dismiss()
                parentFragmentManager.setFragmentResult(RESULT, Bundle())
            }
        }
        return dialog
    }

    companion object {
        const val RESULT = "voice_offline_retry"

        fun check(context: android.content.Context, manager: FragmentManager): Boolean {
            if (CameraSpeech.hasInternet(context)) return true
            if (!manager.isStateSaved && manager.findFragmentByTag(RESULT) == null) {
                VoiceOfflineDialog().showNow(manager, RESULT)
            }
            return false
        }
    }
}
