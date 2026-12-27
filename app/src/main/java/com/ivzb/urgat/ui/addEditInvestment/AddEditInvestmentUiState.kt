package com.ivzb.urgat.ui.addEditInvestment

import androidx.annotation.StringRes
import com.ivzb.urgat.data.investment.Investment
import com.ivzb.urgat.data.marketPrice.PriceHistory
import com.ivzb.urgat.data.marketPrice.PriceHistoryRange
import com.ivzb.urgat.data.marketPrice.PriceHistoryRangeRepository
import com.ivzb.urgat.ui.components.PreviewMode

data class AddEditInvestmentUiState(
    @StringRes
    val screenTitleResId: Int? = null,
    val name: String = "",
    val shares: String = "",
    val costPrice: String = "",
    val category: String = "",
    val currency: String = "",
    val date: Long = System.currentTimeMillis(),
    val focusIndex: Int = 0,
    val isLoading: Boolean = false,
    val userMessage: Int? = null,
    val withDelete: Boolean = false,
    val withDuplicate: Boolean = false,
    val previewMode: PreviewMode = PreviewMode(),
    val investment: Investment? = null,
    val priceHistoryRange: PriceHistoryRange = PriceHistoryRangeRepository.DEFAULT_RANGE,
    val priceHistory: PriceHistory? = null,
    val isPriceHistoryLoading: Boolean = false,
    val shouldNavigateBack: Boolean = false,
)
