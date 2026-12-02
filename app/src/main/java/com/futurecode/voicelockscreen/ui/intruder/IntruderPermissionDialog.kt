package com.futurecode.voicelockscreen.ui.intruder

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.databinding.DialogIntruderPermissionBinding
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/**
 * App-styled explanation shown on the Intruder Selfie home screen before any system
 * permission prompt. In settings mode (camera permanently denied) the primary action
 * opens the app's system settings instead.
 */
class IntruderPermissionDialog : BottomSheetDialogFragment() {

    private var resultSent = false
    private var surface: View? = null
    private val settingsMode get() = arguments?.getBoolean(ARG_SETTINGS) == true

    override fun getTheme() = R.style.VN_BottomSheet

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val binding = DialogIntruderPermissionBinding.inflate(inflater, container, false)
        surface = binding.intruderPermissionBody
        if (settingsMode) {
            binding.tvIntruderPermissionTitle.setText(R.string.intruder_permission_settings_title)
            binding.tvIntruderPermissionBody.setText(R.string.intruder_permission_settings_body)
            binding.btnIntruderPermissionAllow.setText(R.string.intruder_open_settings)
        }
        val baseBottomPadding = binding.intruderPermissionBody.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.intruderPermissionBody) { view, insets ->
            val navigationInset = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            view.updatePadding(bottom = baseBottomPadding + navigationInset)
            insets
        }
        binding.btnIntruderPermissionLater.setOnClickListener { respond(false) }
        binding.btnIntruderPermissionAllow.setOnClickListener { respond(true) }
        return binding.root
    }

    override fun onStart() {
        super.onStart()
        val sheetDialog = dialog as? BottomSheetDialog ?: return
        sheetDialog.behavior.apply {
            skipCollapsed = true
            state = BottomSheetBehavior.STATE_EXPANDED
        }
        sheetDialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)?.let { sheet ->
            sheet.setBackgroundResource(android.R.color.transparent)
            sheet.post { sheet.setBackgroundResource(android.R.color.transparent) }
        }
        surface?.let { ViewCompat.requestApplyInsets(it) }
    }

    override fun onCancel(dialog: DialogInterface) {
        sendResult(false)
        super.onCancel(dialog)
    }

    override fun onDestroyView() {
        surface = null
        super.onDestroyView()
    }

    private fun respond(allow: Boolean) {
        sendResult(allow)
        dismiss()
    }

    private fun sendResult(allow: Boolean) {
        if (resultSent) return
        resultSent = true
        parentFragmentManager.setFragmentResult(RESULT_KEY, Bundle().apply {
            putBoolean(RESULT_ALLOW, allow)
            putBoolean(RESULT_SETTINGS, settingsMode)
        })
    }

    companion object {
        const val TAG = "intruder_permission"
        const val RESULT_KEY = "intruder_permission_choice"
        const val RESULT_ALLOW = "allow"
        const val RESULT_SETTINGS = "settings"
        private const val ARG_SETTINGS = "settings_mode"

        fun newInstance(settingsMode: Boolean) = IntruderPermissionDialog().apply {
            arguments = Bundle().apply { putBoolean(ARG_SETTINGS, settingsMode) }
        }
    }
}
