package com.futurecode.voicelockscreen.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.RecyclerView
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.databinding.ItemLanguageBinding
import com.futurecode.voicelockscreen.databinding.ItemLanguageSectionBinding
import com.futurecode.voicelockscreen.model.LanguageOption

class LanguageAdapter(
    private val languages: List<LanguageOption>,
    private var selectedLanguageCode: String?,
    private val onLanguageClick: (LanguageOption) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    override fun getItemViewType(position: Int) = when (position) {
        0, 2 -> TYPE_SECTION
        else -> TYPE_LANGUAGE
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_SECTION) {
            SectionViewHolder(ItemLanguageSectionBinding.inflate(inflater, parent, false))
        } else {
            LanguageViewHolder(ItemLanguageBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is SectionViewHolder -> holder.bind(
                if (position == 0) R.string.language_default_section else R.string.language_other_section
            )
            is LanguageViewHolder -> holder.bind(languages[if (position == 1) 0 else position - 2])
        }
    }

    override fun getItemCount() = languages.size + 2

    fun updateSelection(languageCode: String?) {
        selectedLanguageCode = languageCode
        notifyDataSetChanged()
    }

    inner class LanguageViewHolder(private val binding: ItemLanguageBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(language: LanguageOption) {
            val isSelected = selectedLanguageCode != null && language.code == selectedLanguageCode
            binding.tvLanguageName.text = language.nativeName
            binding.tvLanguageSubtitle.text = language.name
            binding.ivSelectedCheck.setImageResource(
                if (isSelected) R.drawable.ic_language_done else R.drawable.ic_language_unselected
            )
            binding.root.setBackgroundResource(
                if (isSelected) R.drawable.bg_language_picker_row_selected else R.drawable.bg_language_picker_row
            )
            binding.languageFlag.country = language.country
            binding.root.isSelected = isSelected
            ViewCompat.setStateDescription(
                binding.root,
                binding.root.context.getString(
                    if (isSelected) R.string.language_selected else R.string.language_not_selected
                )
            )
            binding.root.setOnClickListener { onLanguageClick(language) }
        }
    }

    private class SectionViewHolder(private val binding: ItemLanguageSectionBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(titleRes: Int) {
            binding.root.setText(titleRes)
            ViewCompat.setAccessibilityHeading(binding.root, true)
        }
    }

    private companion object {
        const val TYPE_SECTION = 0
        const val TYPE_LANGUAGE = 1
    }
}
