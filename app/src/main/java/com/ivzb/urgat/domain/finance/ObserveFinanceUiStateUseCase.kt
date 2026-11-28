package com.ivzb.urgat.domain.finance

import com.ivzb.urgat.di.DefaultDispatcher
import com.ivzb.urgat.domain.budget.ObserveBudgetsFilteringUseCase
import com.ivzb.urgat.domain.budget.ObserveBudgetsSortingUseCase
import com.ivzb.urgat.domain.budget.ObserveBudgetsUseCase
import com.ivzb.urgat.domain.budget.ObserveReportBudgetUseCase
import com.ivzb.urgat.domain.expense.ObserveExpensesFilteringUseCase
import com.ivzb.urgat.domain.expense.ObserveExpensesSortingUseCase
import com.ivzb.urgat.domain.expense.ObserveGroupedExpensesMonthlyUseCase
import com.ivzb.urgat.domain.fire.ObserveFiReUseCase
import com.ivzb.urgat.domain.investment.ObserveGroupedInvestmentsMonthlyUseCase
import com.ivzb.urgat.domain.investment.ObserveInvestmentsFilteringUseCase
import com.ivzb.urgat.domain.investment.ObserveInvestmentsSortingUseCase
import com.ivzb.urgat.domain.saving.ObserveGroupedSavingsMonthlyUseCase
import com.ivzb.urgat.domain.saving.ObserveSavingsSortingUseCase
import com.ivzb.urgat.domain.trades.ObserveGroupedTradesMonthlyUseCase
import com.ivzb.urgat.domain.trades.ObserveTradesFilteringUseCase
import com.ivzb.urgat.domain.trades.ObserveTradesSortingUseCase
import com.ivzb.urgat.domain.watchlist.ObserveWatchlistAssetsSortingUseCase
import com.ivzb.urgat.domain.watchlist.ObserveWatchlistAssetsUseCase
import com.ivzb.urgat.ui.budgets.BudgetsFilterType
import com.ivzb.urgat.ui.budgets.BudgetsFilteringUiInfo
import com.ivzb.urgat.ui.budgets.BudgetsSortType
import com.ivzb.urgat.ui.budgets.BudgetsUiState
import com.ivzb.urgat.ui.components.Page
import com.ivzb.urgat.ui.expenses.ExpensesFilterType
import com.ivzb.urgat.ui.expenses.ExpensesFilteringUiInfo
import com.ivzb.urgat.ui.expenses.ExpensesSortType
import com.ivzb.urgat.ui.expenses.ExpensesUiState
import com.ivzb.urgat.ui.finance.FiReUiState
import com.ivzb.urgat.ui.finance.FinanceFilteringUiInfo
import com.ivzb.urgat.ui.finance.FinancePage
import com.ivzb.urgat.ui.finance.FinanceUiState
import com.ivzb.urgat.ui.finance.ReportUiState
import com.ivzb.urgat.ui.fire.FireDateRangeType
import com.ivzb.urgat.ui.investments.InvestmentsFilteringUiInfo
import com.ivzb.urgat.ui.investments.InvestmentsSortType
import com.ivzb.urgat.ui.investments.InvestmentsUiState
import com.ivzb.urgat.ui.savings.SavingsFilteringUiInfo
import com.ivzb.urgat.ui.savings.SavingsSortType
import com.ivzb.urgat.ui.savings.SavingsUiState
import com.ivzb.urgat.ui.trades.TradesFilteringUiInfo
import com.ivzb.urgat.ui.trades.TradesSortType
import com.ivzb.urgat.ui.trades.TradesUiState
import com.ivzb.urgat.ui.watchlist.WatchlistAssetsFilteringUiInfo
import com.ivzb.urgat.ui.watchlist.WatchlistAssetsSortType
import com.ivzb.urgat.ui.watchlist.WatchlistAssetsUiState
import com.ivzb.urgat.util.Async
import com.ivzb.urgat.util.combineUiState
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

interface ObserveFinanceUiStateUseCase {

    /**
     * A page's data is observed only after the page appears in [openedPagesFlow].
     */
    operator fun invoke(
        openedPagesFlow: Flow<Set<Page>>,

        searchQueryFlow: Flow<String>,

        expensesFilterTypeFlow: Flow<ExpensesFilterType>,
        expensesSortTypeFlow: Flow<ExpensesSortType>,

        investmentsFilterTypeFlow: Flow<String>,
        investmentsSortTypeFlow: Flow<InvestmentsSortType>,

        tradesFilterTypeFlow: Flow<String>,
        tradesSortTypeFlow: Flow<TradesSortType>,

        savingsSortTypeFlow: Flow<SavingsSortType>,

        budgetsFilterTypeFlow: Flow<BudgetsFilterType>,
        budgetsSortTypeFlow: Flow<BudgetsSortType>,
        budgetDateRangeFlow: Flow<LongRange>,

        watchlistAssetsSortTypeFlow: Flow<WatchlistAssetsSortType>,

        withdrawalRateFlow: Flow<BigDecimal?>,
        returnOfInvestmentFlow: Flow<BigDecimal?>,
        taxRateFlow: Flow<BigDecimal?>,

        fireDateRangeFlow: Flow<LongRange>,
        fireDateRangeTypeFlow: Flow<FireDateRangeType>,
        fireCustomStartFlow: Flow<Long>,
        fireCustomEndFlow: Flow<Long>,
    ): Flow<Async<FinanceUiState>>

}

class DefaultObserveFinanceUiStateUseCase @Inject constructor(
    private val observeGroupedExpensesMonthlyUseCase: ObserveGroupedExpensesMonthlyUseCase,
    private val observeExpensesFilteringUseCase: ObserveExpensesFilteringUseCase,
    private val observeExpensesSortingUseCase: ObserveExpensesSortingUseCase,
    private val observeGroupedInvestmentsMonthlyUseCase: ObserveGroupedInvestmentsMonthlyUseCase,
    private val observeInvestmentsFilteringUseCase: ObserveInvestmentsFilteringUseCase,
    private val observeInvestmentsSortingUseCase: ObserveInvestmentsSortingUseCase,
    private val observeGroupedTradesMonthlyUseCase: ObserveGroupedTradesMonthlyUseCase,
    private val observeTradesFilteringUseCase: ObserveTradesFilteringUseCase,
    private val observeTradesSortingUseCase: ObserveTradesSortingUseCase,
    private val observeGroupedSavingsMonthlyUseCase: ObserveGroupedSavingsMonthlyUseCase,
    private val observeSavingsSortingUseCase: ObserveSavingsSortingUseCase,
    private val observeWatchlistAssetsUseCase: ObserveWatchlistAssetsUseCase,
    private val observeWatchlistAssetsSortingUseCase: ObserveWatchlistAssetsSortingUseCase,
    private val observeBudgetsUseCase: ObserveBudgetsUseCase,
    private val observeBudgetsFilteringUseCase: ObserveBudgetsFilteringUseCase,
    private val observeBudgetsSortingUseCase: ObserveBudgetsSortingUseCase,
    private val observeReportBudgetUseCase: ObserveReportBudgetUseCase,
    private val observeFiReUseCase: ObserveFiReUseCase,
    @DefaultDispatcher private val dispatcher: CoroutineDispatcher,
) : ObserveFinanceUiStateUseCase {

    override fun invoke(
        openedPagesFlow: Flow<Set<Page>>,

        searchQueryFlow: Flow<String>,

        expensesFilterTypeFlow: Flow<ExpensesFilterType>,
        expensesSortTypeFlow: Flow<ExpensesSortType>,

        investmentsFilterTypeFlow: Flow<String>,
        investmentsSortTypeFlow: Flow<InvestmentsSortType>,

        tradesFilterTypeFlow: Flow<String>,
        tradesSortTypeFlow: Flow<TradesSortType>,

        savingsSortTypeFlow: Flow<SavingsSortType>,

        budgetsFilterTypeFlow: Flow<BudgetsFilterType>,
        budgetsSortTypeFlow: Flow<BudgetsSortType>,
        budgetDateRangeFlow: Flow<LongRange>,

        watchlistAssetsSortTypeFlow: Flow<WatchlistAssetsSortType>,

        withdrawalRateFlow: Flow<BigDecimal?>,
        returnOfInvestmentFlow: Flow<BigDecimal?>,
        taxRateFlow: Flow<BigDecimal?>,

        fireDateRangeFlow: Flow<LongRange>,
        fireDateRangeTypeFlow: Flow<FireDateRangeType>,
        fireCustomStartFlow: Flow<Long>,
        fireCustomEndFlow: Flow<Long>,
    ): Flow<Async<FinanceUiState>> {

        val expensesFlow = openedPagesFlow.whenOpened(FinancePage.Expenses, ExpensesUiState(isLoading = true)) {
            observeExpensesLightUiState(searchQueryFlow, expensesFilterTypeFlow, expensesSortTypeFlow)
        }

        val investmentsFlow = openedPagesFlow.whenOpened(FinancePage.Investments, InvestmentsUiState(isLoading = true)) {
            observeInvestmentsLightUiState(searchQueryFlow, investmentsFilterTypeFlow, investmentsSortTypeFlow)
        }

        val tradesFlow = openedPagesFlow.whenOpened(FinancePage.Trades, TradesUiState(isLoading = true)) {
            observeTradesLightUiState(searchQueryFlow, tradesFilterTypeFlow, tradesSortTypeFlow)
        }

        val savingsFlow = openedPagesFlow.whenOpened(FinancePage.Savings, SavingsUiState(isLoading = true)) {
            observeSavingsLightUiState(searchQueryFlow, savingsSortTypeFlow)
        }

        val budgetsFlow = openedPagesFlow.whenOpened(FinancePage.Budgets, BudgetsUiState(isLoading = true)) {
            observeBudgetsLightUiState(searchQueryFlow, budgetsFilterTypeFlow, budgetsSortTypeFlow)
        }

        val watchlistAssetsFlow = openedPagesFlow.whenOpened(FinancePage.Watchlist, WatchlistAssetsUiState(isLoading = true)) {
            observeWatchlistAssetsLightUiState(searchQueryFlow, watchlistAssetsSortTypeFlow)
        }

        val reportFlow = openedPagesFlow.whenOpened(FinancePage.Report, ReportUiState(isLoading = true)) {
            observeReportLightUiState(budgetDateRangeFlow)
        }

        val fireFlow = openedPagesFlow.whenOpened(FinancePage.FIRE, FiReUiState(isLoading = true)) {
            observeFiReLightUiState(withdrawalRateFlow, returnOfInvestmentFlow, taxRateFlow, fireDateRangeFlow)
        }

        return combineUiState(
            expensesFlow,
            investmentsFlow,
            tradesFlow,
            savingsFlow,
            budgetsFlow,
            watchlistAssetsFlow,
            reportFlow,
            fireFlow,
            fireDateRangeTypeFlow.map { Async.Success(it) },
            fireCustomStartFlow.map { Async.Success(it) },
            fireCustomEndFlow.map { Async.Success(it) },
            searchQueryFlow.map { Async.Success(it) },

            onLoading = {
                FinanceUiState(isLoading = true)
            },
            onError = {
                FinanceUiState(hasError = true)
            },
            onSuccess = { expensesUiState, investmentsUiState, tradesUiState, savingsUiState, budgetsUiState, watchlistAssetsUiState, reportUiState, fireUiState, fireDateRangeType, fireCustomStart, fireCustomEnd, searchQuery ->
                FinanceUiState(
                    expensesUiState = expensesUiState,
                    investmentsUiState = investmentsUiState,
                    tradesUiState = tradesUiState,
                    savingsUiState = savingsUiState,
                    budgetsUiState = budgetsUiState,
                    watchlistAssetsUiState = watchlistAssetsUiState,
                    reportUiState = reportUiState,
                    fireUiState = fireUiState,
                    fireDateRangeType = fireDateRangeType,
                    fireCustomStart = fireCustomStart,
                    fireCustomEnd = fireCustomEnd,
                    isLoading = false,
                    filteringUiInfo = FinanceFilteringUiInfo(
                        searchQuery = searchQuery,
                    ),
                )
            }
        ).map { Async.Success(it) }
            .flowOn(dispatcher)
    }

    private fun observeReportLightUiState(
        budgetDateRangeFlow: Flow<LongRange>,
    ): Flow<Async<ReportUiState>> = combineUiState(
        observeReportBudgetUseCase(budgetDateRangeFlow),

        onLoading = {
            ReportUiState(isLoading = true)
        },
        onError = {
            ReportUiState(hasError = true)
        },
        onSuccess = { reportBudget ->
            ReportUiState(reportBudget = reportBudget)
        }
    ).map { Async.Success(it) }

    private fun observeFiReLightUiState(
        withdrawalRateFlow: Flow<BigDecimal?>,
        returnOfInvestmentFlow: Flow<BigDecimal?>,
        taxRateFlow: Flow<BigDecimal?>,
        fireDateRangeFlow: Flow<LongRange>,
    ): Flow<Async<FiReUiState>> = combineUiState(
        observeFiReUseCase(withdrawalRateFlow, returnOfInvestmentFlow, taxRateFlow, fireDateRangeFlow),

        onLoading = {
            FiReUiState(isLoading = true)
        },
        onError = {
            FiReUiState(hasError = true)
        },
        onSuccess = { fire ->
            FiReUiState(fire = fire)
        }
    ).map { Async.Success(it) }

    private fun observeExpensesLightUiState(
        searchQueryFlow: Flow<String>,
        filterTypeFlow: Flow<ExpensesFilterType>,
        sortTypeFlow: Flow<ExpensesSortType>,
    ): Flow<Async<ExpensesUiState>> = combineUiState(
        observeGroupedExpensesMonthlyUseCase(searchQueryFlow = searchQueryFlow, dateRangeFlow = null, filterTypeFlow = filterTypeFlow, sortTypeFlow = sortTypeFlow, limitFlow = null),
        observeExpensesFilteringUseCase(),
        observeExpensesSortingUseCase(),
        combine(searchQueryFlow, filterTypeFlow, sortTypeFlow, ::Triple).map { Async.Success(it) },

        onLoading = {
            ExpensesUiState(isLoading = true)
        },
        onError = {
            ExpensesUiState(hasError = true)
        },
        onSuccess = { expenses, filtering, sorting, (searchQuery, filterType, sortType) ->
            ExpensesUiState(
                expenses = expenses,
                filteringUiInfo = ExpensesFilteringUiInfo.from(
                    searchQuery = searchQuery,
                    filterType = filterType,
                    filterMenuItems = filtering,
                    sortType = sortType,
                    sortMenuItems = sorting,
                ),
            )
        }
    ).map { Async.Success(it) }

    private fun observeInvestmentsLightUiState(
        searchQueryFlow: Flow<String>,
        filterTypeFlow: Flow<String>,
        sortTypeFlow: Flow<InvestmentsSortType>,
    ): Flow<Async<InvestmentsUiState>> = combineUiState(
        observeGroupedInvestmentsMonthlyUseCase(searchQueryFlow = searchQueryFlow, dateRangeFlow = null, filterTypeFlow = filterTypeFlow, sortTypeFlow = sortTypeFlow, limitFlow = null),
        observeInvestmentsFilteringUseCase(),
        observeInvestmentsSortingUseCase(),
        observeGroupedInvestmentsMonthlyUseCase.isRefreshingFlow.map { Async.Success(it) },
        combine(searchQueryFlow, filterTypeFlow, sortTypeFlow, ::Triple).map { Async.Success(it) },

        onLoading = {
            InvestmentsUiState(isLoading = true)
        },
        onError = {
            InvestmentsUiState(hasError = true)
        },
        onSuccess = { investments, filtering, sorting, isRefreshing, (searchQuery, filterType, sortType) ->
            InvestmentsUiState(
                investments = investments,
                isRefreshing = isRefreshing,
                filteringUiInfo = InvestmentsFilteringUiInfo.from(
                    searchQuery = searchQuery,
                    filterType = filterType,
                    filterMenuItems = filtering,
                    sortType = sortType,
                    sortMenuItems = sorting,
                ),
            )
        }
    ).map { Async.Success(it) }

    private fun observeTradesLightUiState(
        searchQueryFlow: Flow<String>,
        filterTypeFlow: Flow<String>,
        sortTypeFlow: Flow<TradesSortType>,
    ): Flow<Async<TradesUiState>> = combineUiState(
        observeGroupedTradesMonthlyUseCase(searchQueryFlow = searchQueryFlow, dateRangeFlow = null, filterTypeFlow = filterTypeFlow, sortTypeFlow = sortTypeFlow, limitFlow = null),
        observeTradesFilteringUseCase(),
        observeTradesSortingUseCase(),
        observeGroupedTradesMonthlyUseCase.isRefreshingFlow.map { Async.Success(it) },
        combine(searchQueryFlow, filterTypeFlow, sortTypeFlow, ::Triple).map { Async.Success(it) },

        onLoading = {
            TradesUiState(isLoading = true)
        },
        onError = {
            TradesUiState(hasError = true)
        },
        onSuccess = { trades, filtering, sorting, isRefreshing, (searchQuery, filterType, sortType) ->
            TradesUiState(
                trades = trades,
                isRefreshing = isRefreshing,
                filteringUiInfo = TradesFilteringUiInfo.from(
                    searchQuery = searchQuery,
                    filterType = filterType,
                    filterMenuItems = filtering,
                    sortType = sortType,
                    sortMenuItems = sorting,
                ),
            )
        }
    ).map { Async.Success(it) }

    private fun observeSavingsLightUiState(
        searchQueryFlow: Flow<String>,
        sortTypeFlow: Flow<SavingsSortType>,
    ): Flow<Async<SavingsUiState>> = combineUiState(
        observeGroupedSavingsMonthlyUseCase(searchQueryFlow = searchQueryFlow, dateRangeFlow = null, filterTypeFlow = null, sortTypeFlow = sortTypeFlow, limitFlow = null),
        observeSavingsSortingUseCase(),
        combine(searchQueryFlow, sortTypeFlow, ::Pair).map { Async.Success(it) },

        onLoading = {
            SavingsUiState(isLoading = true)
        },
        onError = {
            SavingsUiState(hasError = true)
        },
        onSuccess = { savings, sorting, (searchQuery, sortType) ->
            SavingsUiState(
                savings = savings,
                filteringUiInfo = SavingsFilteringUiInfo.from(
                    searchQuery = searchQuery,
                    sortType = sortType,
                    sortMenuItems = sorting,
                ),
            )
        }
    ).map { Async.Success(it) }

    private fun observeBudgetsLightUiState(
        searchQueryFlow: Flow<String>,
        filterTypeFlow: Flow<BudgetsFilterType>,
        sortTypeFlow: Flow<BudgetsSortType>,
    ): Flow<Async<BudgetsUiState>> = combineUiState(
        observeBudgetsUseCase(searchQueryFlow = searchQueryFlow, dateRangeFlow = null, filterTypeFlow = filterTypeFlow, sortTypeFlow = sortTypeFlow, limitFlow = null),
        observeBudgetsFilteringUseCase(),
        observeBudgetsSortingUseCase(),
        combine(searchQueryFlow, filterTypeFlow, sortTypeFlow, ::Triple).map { Async.Success(it) },

        onLoading = {
            BudgetsUiState(isLoading = true)
        },
        onError = {
            BudgetsUiState(hasError = true)
        },
        onSuccess = { budgets, filtering, sorting, (searchQuery, filterType, sortType) ->
            BudgetsUiState(
                budgets = budgets,
                filteringUiInfo = BudgetsFilteringUiInfo.from(
                    searchQuery = searchQuery,
                    filterType = filterType,
                    filterMenuItems = filtering,
                    sortType = sortType,
                    sortMenuItems = sorting,
                ),
            )
        }
    ).map { Async.Success(it) }

    private fun observeWatchlistAssetsLightUiState(
        searchQueryFlow: Flow<String>,
        sortTypeFlow: Flow<WatchlistAssetsSortType>,
    ): Flow<Async<WatchlistAssetsUiState>> = combineUiState(
        observeWatchlistAssetsUseCase(searchQueryFlow = searchQueryFlow, dateRangeFlow = null, filterTypeFlow = null, sortTypeFlow = sortTypeFlow, limitFlow = null),
        observeWatchlistAssetsSortingUseCase(),
        observeWatchlistAssetsUseCase.isRefreshingFlow.map { Async.Success(it) },
        combine(searchQueryFlow, sortTypeFlow, ::Pair).map { Async.Success(it) },

        onLoading = {
            WatchlistAssetsUiState(isLoading = true)
        },
        onError = {
            WatchlistAssetsUiState(hasError = true)
        },
        onSuccess = { watchlistAssets, sorting, isRefreshing, (searchQuery, sortType) ->
            WatchlistAssetsUiState(
                watchlistAssets = watchlistAssets,
                isRefreshing = isRefreshing,
                filteringUiInfo = WatchlistAssetsFilteringUiInfo.from(
                    searchQuery = searchQuery,
                    sortType = sortType,
                    sortMenuItems = sorting,
                ),
            )
        }
    ).map { Async.Success(it) }

    // Until the page is opened emits the placeholder, then the page's data.
    private fun <T> Flow<Set<Page>>.whenOpened(
        page: Page,
        placeholder: T,
        observe: () -> Flow<Async<T>>,
    ): Flow<Async<T>> = flow {
        if (page !in first()) {
            emit(Async.Success(placeholder))
            first { page in it }
        }
        emitAll(observe())
    }

}
