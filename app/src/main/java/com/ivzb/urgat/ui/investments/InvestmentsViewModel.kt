package com.ivzb.urgat.ui.investments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ivzb.urgat.data.finance.FinanceRepository
import com.ivzb.urgat.data.marketPrice.PriceHistoryRange
import com.ivzb.urgat.domain.investment.ObserveInvestmentsUiStateUseCase
import com.ivzb.urgat.domain.marketPrice.ObservePriceHistoryRangeUseCase
import com.ivzb.urgat.domain.marketPrice.UpdatePriceHistoryRangeUseCase
import com.ivzb.urgat.util.WhileUiSubscribed
import com.ivzb.urgat.util.combineUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class InvestmentsViewModel @Inject constructor(
    observeInvestmentsUiStateUseCase: ObserveInvestmentsUiStateUseCase,
    private val financeRepository: FinanceRepository,
    observePriceHistoryRangeUseCase: ObservePriceHistoryRangeUseCase,
    private val updatePriceHistoryRangeUseCase: UpdatePriceHistoryRangeUseCase,
) : ViewModel() {

    private val savedFilterTypeFlow = financeRepository.investmentsFilterTypeFlow
    private val savedSortTypeFlow = financeRepository.investmentsSortTypeFlow
    private val searchQueryFlow = financeRepository.searchQueryFlow
    private val moversRangeFlow = observePriceHistoryRangeUseCase()

    val uiState: StateFlow<InvestmentsUiState> = combineUiState(
        observeInvestmentsUiStateUseCase(searchQueryFlow, savedFilterTypeFlow, savedSortTypeFlow, moversRangeFlow),

        onLoading = { InvestmentsUiState(isLoading = true) },
        onError = { InvestmentsUiState(hasError = true) },
        onSuccess = { investmentsUiState -> investmentsUiState },
    )
        .stateIn(
            scope = viewModelScope,
            started = WhileUiSubscribed,
            initialValue = InvestmentsUiState(isLoading = true)
        )

    fun onIntent(intent: InvestmentsIntent) {
        when (intent) {
            is InvestmentsIntent.SearchQueryChanged -> onSearchQueryChanged(intent.query)
            is InvestmentsIntent.SetFiltering -> setFiltering(intent.filterType)
            is InvestmentsIntent.SetSorting -> setSorting(intent.sortType)
            is InvestmentsIntent.SelectMoversRange -> selectMoversRange(intent.range)
            is InvestmentsIntent.ResetFilters -> resetFilters()
        }
    }

    private fun onSearchQueryChanged(newQuery: String) {
        viewModelScope.launch {
            financeRepository.updateSearchQuery(newQuery)
        }
    }

    private fun setFiltering(filterType: String) {
        viewModelScope.launch {
            financeRepository.updateInvestmentsFilterType(filterType)
        }
    }

    private fun setSorting(sortType: InvestmentsSortType) {
        viewModelScope.launch {
            financeRepository.updateInvestmentsSortType(sortType)
        }
    }

    private fun selectMoversRange(range: PriceHistoryRange) {
        viewModelScope.launch {
            updatePriceHistoryRangeUseCase(range)
        }
    }

    private fun resetFilters() {
        onSearchQueryChanged("")
        setFiltering(INVESTMENTS_FILTER_TYPE_ALL)
        setSorting(InvestmentsSortType.BY_DATE)
    }

}
