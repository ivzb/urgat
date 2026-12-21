package com.ivzb.urgat.ui.addEditWatchlistAsset

import androidx.annotation.StringRes
import com.ivzb.urgat.data.watchlist.WatchlistAsset
import com.ivzb.urgat.ui.components.PreviewMode

data class AddEditWatchlistAssetUiState(
    @StringRes
    val screenTitleResId: Int? = null,
    val name: String = "",
    val focusIndex: Int = 0,
    val isLoading: Boolean = false,
    val userMessage: Int? = null,
    val withDelete: Boolean = false,
    val previewMode: PreviewMode = PreviewMode(),
    val asset: WatchlistAsset? = null,
    val shouldNavigateBack: Boolean = false
)
