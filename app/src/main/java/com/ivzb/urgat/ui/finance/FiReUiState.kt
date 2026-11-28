package com.ivzb.urgat.ui.finance

import com.ivzb.urgat.data.fire.FiRe
import com.ivzb.urgat.ui.components.uiState.UiState

data class FiReUiState(
    val fire: FiRe? = null,

    override val isLoading: Boolean = false,
    override val hasError: Boolean = false,
    override val isEmpty: Boolean = fire == null,

    override val filteringUiInfo: FinanceFilteringUiInfo = FinanceFilteringUiInfo(),
) : UiState
