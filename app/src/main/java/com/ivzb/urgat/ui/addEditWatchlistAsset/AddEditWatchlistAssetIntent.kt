package com.ivzb.urgat.ui.addEditWatchlistAsset

import com.ivzb.urgat.data.marketPrice.PriceHistoryRange

sealed class AddEditWatchlistAssetIntent {
    data class UpdateName(val value: String): AddEditWatchlistAssetIntent()
    data class SelectPriceHistoryRange(val value: PriceHistoryRange): AddEditWatchlistAssetIntent()
    object SaveWatchlistAsset: AddEditWatchlistAssetIntent()
    object DeleteWatchlistAsset: AddEditWatchlistAssetIntent()
    object UserMessageShown: AddEditWatchlistAssetIntent()
    object TogglePreviewMode: AddEditWatchlistAssetIntent()
}
