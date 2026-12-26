package com.ivzb.urgat.ui.addEditInvestment

import com.ivzb.urgat.data.marketPrice.PriceHistoryRange

sealed class AddEditInvestmentIntent {
    data class UpdateName(val value: String): AddEditInvestmentIntent()
    data class UpdateShares(val value: String): AddEditInvestmentIntent()
    data class UpdateCostPrice(val value: String): AddEditInvestmentIntent()
    data class UpdateCategory(val value: String): AddEditInvestmentIntent()
    data class UpdateCurrency(val value: String): AddEditInvestmentIntent()
    data class UpdateDate(val value: Long): AddEditInvestmentIntent()
    data class SelectPriceHistoryRange(val value: PriceHistoryRange): AddEditInvestmentIntent()
    object SaveInvestment: AddEditInvestmentIntent()
    object DeleteInvestment: AddEditInvestmentIntent()
    object DuplicateInvestment: AddEditInvestmentIntent()
    object TogglePreviewMode: AddEditInvestmentIntent()
    object UserMessageShown: AddEditInvestmentIntent()
}
