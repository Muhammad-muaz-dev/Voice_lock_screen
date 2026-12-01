package com.futurecode.voicelockscreen.ui.afterlogin

import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.futurecode.voicelockscreen.R
import com.futurecode.voicelockscreen.ads.AdPlacement
import com.futurecode.voicelockscreen.ads.AdsConfig
import com.futurecode.voicelockscreen.api.wallpaper.Wallpaper
import com.futurecode.voicelockscreen.api.wallpaper.WallpaperCategory
import com.futurecode.voicelockscreen.api.wallpaper.WallpaperRepository
import com.futurecode.voicelockscreen.base.BaseFragment
import com.futurecode.voicelockscreen.databinding.FragmentSeeAllthemesBinding
import com.futurecode.voicelockscreen.databinding.ItemThemeNativeAdBinding
import com.futurecode.voicelockscreen.databinding.ItemWallpaperCategoryBinding
import com.futurecode.voicelockscreen.databinding.VnItemThemeVerticalBinding
import com.futurecode.voicelockscreen.databinding.VnItemUploadImageBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/**
 * Lock screen themes from the themes API: category chips, then an "Upload image" header and a
 * 2-column wallpaper grid that pages in as you scroll. Tapping a wallpaper opens Preview / Apply.
 */
class SeeAllthemesFragment : BaseFragment<FragmentSeeAllthemesBinding>(FragmentSeeAllthemesBinding::inflate) {

    private var categories: List<WallpaperCategory> = emptyList()
    private var selectedCategoryId: Int? = null
    private var hasNextPage = false
    private var loadJob: Job? = null
    private var pagingJob: Job? = null

    private val categoryAdapter = CategoryAdapter()
    private val wallpaperAdapter = WallpaperAdapter()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // Keep the chosen category when returning from Preview (the fragment instance survives).
        savedInstanceState?.getInt(KEY_CATEGORY)?.takeIf { it != 0 }?.let { selectedCategoryId = it }
        binding.ivBack.setOnClickListener { findNavController().popBackStack() }
        binding.btnThemesRetry.setOnClickListener { loadCategories(forceRefresh = true) }
        binding.rvCategories.adapter = categoryAdapter
        setupGrid()
        loadCategories(forceRefresh = false)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        selectedCategoryId?.let { outState.putInt(KEY_CATEGORY, it) }
    }

    // region Setup

    private fun setupGrid() {
        val grid = GridLayoutManager(requireContext(), GRID_COLUMNS)
        grid.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int) =
                if (wallpaperAdapter.getItemViewType(position) == TYPE_THEME) 1 else GRID_COLUMNS
        }
        binding.rvThemes.layoutManager = grid
        binding.rvThemes.adapter = wallpaperAdapter
        val gap = resources.getDimensionPixelSize(R.dimen.spacing_md)
        binding.rvThemes.addItemDecoration(object : RecyclerView.ItemDecoration() {
            override fun getItemOffsets(out: Rect, v: View, parent: RecyclerView, state: RecyclerView.State) {
                val pos = parent.getChildAdapterPosition(v)
                if (pos == RecyclerView.NO_POSITION) return
                if (wallpaperAdapter.getItemViewType(pos) == TYPE_NATIVE_AD) return
                out.bottom = gap
                if (pos == 0) return
                val column = wallpaperAdapter.themeIndex(pos) % GRID_COLUMNS
                out.left = if (column == 0) 0 else gap / 2
                out.right = if (column == 0) gap / 2 else 0
            }
        })
        binding.rvThemes.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0 || !hasNextPage || pagingJob?.isActive == true) return
                if (grid.findLastVisibleItemPosition() >= wallpaperAdapter.itemCount - PAGING_THRESHOLD) loadNextPage()
            }
        })
    }

    // endregion

    // region Loading

    private fun loadCategories(forceRefresh: Boolean) {
        loadJob?.cancel()
        showLoading()
        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            val result = runCatching { WallpaperRepository.categories(forceRefresh) }
            ensureActive()
            val loaded = result.getOrNull()
            if (loaded.isNullOrEmpty()) {
                showState(message = if (result.isFailure) R.string.themes_load_error else R.string.themes_empty, retry = true)
                return@launch
            }
            categories = loaded
            val selected = selectedCategoryId?.takeIf { id -> loaded.any { it.id == id } } ?: loaded.first().id
            selectCategory(selected, forceRefresh)
        }
    }

    private fun selectCategory(categoryId: Int, forceRefresh: Boolean = false) {
        selectedCategoryId = categoryId
        categoryAdapter.notifyDataSetChanged()
        scrollChipIntoView(categoryId)
        loadJob?.cancel()
        showLoading()
        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            val result = runCatching { WallpaperRepository.wallpapers(categoryId, forceRefresh) }
            ensureActive()
            val page = result.getOrElse {
                showState(message = R.string.themes_load_error, retry = true)
                return@launch
            }
            if (selectedCategoryId != categoryId) return@launch
            hasNextPage = page.hasNext
            wallpaperAdapter.submit(page.items)
            binding.rvThemes.scrollToPosition(0)
            if (page.items.isEmpty()) showState(message = R.string.themes_empty) else showState()
        }
    }

    private fun loadNextPage() {
        val categoryId = selectedCategoryId ?: return
        pagingJob = viewLifecycleOwner.lifecycleScope.launch {
            yield()
            wallpaperAdapter.setPagingPlaceholders(visible = true)
            val result = runCatching { WallpaperRepository.loadNextPage(categoryId) }
            ensureActive()
            wallpaperAdapter.setPagingPlaceholders(visible = false)
            result.onSuccess { page ->
                if (selectedCategoryId == categoryId) {
                    hasNextPage = page.hasNext
                    wallpaperAdapter.submit(page.items, appendedPage = true)
                }
            }
        }
    }

    private fun showLoading() {
        hasNextPage = false
        pagingJob?.cancel()
        wallpaperAdapter.showPlaceholders()
        showState()
        binding.rvThemes.scrollToPosition(0)
    }

    private fun showState(@StringRes message: Int? = null, retry: Boolean = false) {
        val b = bindingOrNull ?: return
        b.tvThemesMessage.isVisible = message != null
        message?.let { b.tvThemesMessage.setText(it) }
        b.btnThemesRetry.isVisible = retry
        b.rvThemes.isVisible = !retry
        b.rvCategories.isVisible = categories.isNotEmpty()
    }

    private fun scrollChipIntoView(categoryId: Int) {
        val index = categories.indexOfFirst { it.id == categoryId }
        if (index >= 0) binding.rvCategories.smoothScrollToPosition(index)
    }

    private fun openPreview(wallpaper: Wallpaper) {
        findNavController().navigate(
            R.id.themePreviewFragment,
            ThemePreviewFragment.wallpaperArgs(wallpaper),
            VoiceNoteUi.slideNavOptions
        )
    }

    // endregion

    // region Adapters

    private inner class CategoryAdapter : RecyclerView.Adapter<CategoryAdapter.Holder>() {
        inner class Holder(val chip: ItemWallpaperCategoryBinding) : RecyclerView.ViewHolder(chip.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemWallpaperCategoryBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount() = categories.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val category = categories[position]
            holder.chip.tvCategory.text = category.name
            holder.chip.tvCategory.isSelected = category.id == selectedCategoryId
            holder.chip.tvCategory.setOnClickListener {
                if (category.id != selectedCategoryId) selectCategory(category.id)
            }
        }
    }

    private inner class WallpaperAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        private var items: List<Wallpaper> = emptyList()
        private var showNativeAds = false
        private var showingPlaceholders = false
        private var showingPagingPlaceholders = false

        inner class UploadHolder(val b: VnItemUploadImageBinding) : RecyclerView.ViewHolder(b.root)
        inner class ThemeHolder(val b: VnItemThemeVerticalBinding) : RecyclerView.ViewHolder(b.root)
        inner class NativeAdHolder(val b: ItemThemeNativeAdBinding) : RecyclerView.ViewHolder(b.root) {
            var clearAd: (() -> Unit)? = null
        }

        fun showPlaceholders() {
            if (showingPlaceholders) return
            showingPlaceholders = true
            showingPagingPlaceholders = false
            showNativeAds = false
            items = emptyList()
            notifyDataSetChanged()
        }

        fun setPagingPlaceholders(visible: Boolean) {
            if (showingPagingPlaceholders == visible) return
            showingPagingPlaceholders = visible
            if (visible) notifyItemRangeInserted(contentCount, GRID_COLUMNS)
            else notifyItemRangeRemoved(contentCount, GRID_COLUMNS)
        }

        fun submit(newItems: List<Wallpaper>, appendedPage: Boolean = false) {
            val previousCount = itemCount
            val adsAllowed = AdsConfig.adsAllowed
            val canAppend = appendedPage && !showingPlaceholders && showNativeAds == adsAllowed &&
                newItems.size >= items.size && newItems.subList(0, items.size) == items
            items = newItems
            showNativeAds = adsAllowed
            showingPlaceholders = false
            if (canAppend) {
                val addedCount = itemCount - previousCount
                if (addedCount > 0) notifyItemRangeInserted(previousCount, addedCount)
            } else {
                notifyDataSetChanged()
            }
        }

        fun themeIndex(position: Int): Int =
            position - 1 - if (showNativeAds) {
                minOf(position / (THEMES_PER_AD + 1), items.size / THEMES_PER_AD)
            } else 0

        override fun getItemViewType(position: Int) = when {
            position == 0 -> TYPE_UPLOAD
            showNativeAds && position < contentCount &&
                position % (THEMES_PER_AD + 1) == 0 -> TYPE_NATIVE_AD
            else -> TYPE_THEME
        }

        private val contentCount: Int
            get() = items.size + 1 + if (showNativeAds) items.size / THEMES_PER_AD else 0

        override fun getItemCount() =
            if (showingPlaceholders) 1 + LOADING_CELL_COUNT
            else contentCount + if (showingPagingPlaceholders) GRID_COLUMNS else 0

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            return when (viewType) {
                TYPE_UPLOAD -> UploadHolder(VnItemUploadImageBinding.inflate(inflater, parent, false))
                TYPE_NATIVE_AD -> NativeAdHolder(ItemThemeNativeAdBinding.inflate(inflater, parent, false))
                else -> ThemeHolder(VnItemThemeVerticalBinding.inflate(inflater, parent, false))
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (holder) {
                is UploadHolder -> holder.b.root.setOnClickListener {
                    findNavController().navigate(R.id.customThemeFragment, null, VoiceNoteUi.slideNavOptions)
                }
                is ThemeHolder -> {
                    bindTheme(holder, items.getOrNull(themeIndex(position)))
                }
                is NativeAdHolder -> {
                    holder.clearAd?.invoke()
                    holder.clearAd = AdPlacement.loadAndShowNative(viewLifecycleOwner, holder.b.nativeAdContainer)
                }
            }
        }

        private fun bindTheme(holder: ThemeHolder, wallpaper: Wallpaper?) {
            val b = holder.b
            val glide = Glide.with(b.ivTheme)
            glide.clear(b.ivTheme)
            b.ivTheme.contentDescription = wallpaper?.let { it.title ?: getString(R.string.preview) }
            b.ivPremium.isVisible = wallpaper?.isPremium == true && !prefManager.isPro
            b.wallpaperShimmer.isVisible = true
            b.root.setOnClickListener(wallpaper?.let { theme -> View.OnClickListener { openPreview(theme) } })
            b.root.isClickable = wallpaper != null
            if (wallpaper == null) return

            glide.load(wallpaper.fileUrl)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .override(THUMB_WIDTH_PX, THUMB_HEIGHT_PX)
                .placeholder(R.color.vn_neutral09)
                .error(R.color.vn_neutral09)
                .centerCrop()
                .listener(object : RequestListener<Drawable> {
                    override fun onLoadFailed(
                        e: GlideException?, model: Any?, target: Target<Drawable>, isFirstResource: Boolean
                    ): Boolean {
                        b.wallpaperShimmer.isVisible = false
                        return false
                    }

                    override fun onResourceReady(
                        resource: Drawable, model: Any, target: Target<Drawable>?,
                        dataSource: DataSource, isFirstResource: Boolean
                    ): Boolean {
                        b.wallpaperShimmer.isVisible = false
                        return false
                    }
                })
                .into(b.ivTheme)
        }

        override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
            when (holder) {
                is ThemeHolder -> Glide.with(holder.b.ivTheme).clear(holder.b.ivTheme)
                is NativeAdHolder -> {
                    holder.clearAd?.invoke()
                    holder.clearAd = null
                }
            }
            super.onViewRecycled(holder)
        }
    }

    // endregion

    private companion object {
        const val KEY_CATEGORY = "wallpaper_category"
        const val GRID_COLUMNS = 2
        const val LOADING_CELL_COUNT = 4
        const val PAGING_THRESHOLD = 6
        const val TYPE_UPLOAD = 0
        const val TYPE_THEME = 1
        const val TYPE_NATIVE_AD = 2
        const val THEMES_PER_AD = 6
        const val THUMB_WIDTH_PX = 360
        const val THUMB_HEIGHT_PX = 640
    }
}
