package com.ivzb.urgat.ui.investments

import com.ivzb.urgat.data.marketPrice.PriceHistoryRange

sealed class InvestmentsIntent {
    data class SearchQueryChanged(val query: String): InvestmentsIntent()
    data class SetFiltering(val filterType: String): InvestmentsIntent()
    data class SetSorting(val sortType: InvestmentsSortType): InvestmentsIntent()
    data class SelectMoversRange(val range: PriceHistoryRange): InvestmentsIntent()
    object ResetFilters: InvestmentsIntent()
}
