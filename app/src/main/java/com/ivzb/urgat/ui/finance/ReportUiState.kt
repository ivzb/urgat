package com.ivzb.urgat.ui.finance

import com.ivzb.urgat.data.budget.GroupedBudget
import com.ivzb.urgat.ui.components.uiState.UiState

data class ReportUiState(
    val reportBudget: GroupedBudget? = null,

    override val isLoading: Boolean = false,
    override val hasError: Boolean = false,
    override val isEmpty: Boolean = reportBudget == null,

    override val filteringUiInfo: FinanceFilteringUiInfo = FinanceFilteringUiInfo(),
) : UiState
