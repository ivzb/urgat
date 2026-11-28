package com.ivzb.urgat.domain.finance

import com.ivzb.urgat.ui.components.Page
import com.ivzb.urgat.ui.finance.FinancePage
import com.ivzb.urgat.ui.finance.FinanceUiState
import com.ivzb.urgat.util.Async
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ObserveFinanceUiStateUseCaseTest : ObserveFinanceUiStateUseCaseTestBase() {

    @Test
    fun `pages are loading initially`() = runTest {
        emitAllLoading()

        val result = invokeUseCase().first()

        advanceUntilIdle()

        assertTrue(result is Async.Success)
        val uiState = result.data
        assertFalse(uiState.isLoading)
        assertTrue(uiState.expensesUiState.isLoading)
        assertTrue(uiState.reportUiState.isLoading)
        assertTrue(uiState.fireUiState.isLoading)
        assertFalse(uiState.hasError)
    }

    @Test
    fun `emits page error states when use cases return error`() = runTest {
        emitAllError()

        val result = invokeUseCase().first()

        advanceUntilIdle()

        assertTrue(result is Async.Success)
        val uiState = result.data
        assertTrue(uiState.expensesUiState.hasError)
        assertTrue(uiState.reportUiState.hasError)
        assertTrue(uiState.fireUiState.hasError)
        assertFalse(uiState.isLoading)
    }

    @Test
    fun `emits success state with all data populated`() = runTest {
        emitAllSuccess()

        val result = invokeUseCase().first()

        advanceUntilIdle()

        assertTrue(result is Async.Success)
        val uiState = result.data
        assertFalse(uiState.isLoading)
        assertFalse(uiState.hasError)

        assertEquals(fakeExpenses, uiState.expensesUiState.expenses)
        assertFalse(uiState.expensesUiState.filteringUiInfo.hasAppliedFilters)
        assertFalse(uiState.expensesUiState.filteringUiInfo.showFilterBadge)
        assertFalse(uiState.expensesUiState.filteringUiInfo.showSortBadge)

        assertEquals(fakeInvestments, uiState.investmentsUiState.investments)
        assertFalse(uiState.investmentsUiState.filteringUiInfo.hasAppliedFilters)
        assertFalse(uiState.investmentsUiState.filteringUiInfo.showFilterBadge)
        assertFalse(uiState.investmentsUiState.filteringUiInfo.showSortBadge)

        assertEquals(fakeSavings, uiState.savingsUiState.savings)
        assertFalse(uiState.savingsUiState.filteringUiInfo.hasAppliedFilters)
        assertFalse(uiState.savingsUiState.filteringUiInfo.showSortBadge)

        assertEquals(fakeBudgets, uiState.budgetsUiState.budgets)
        assertFalse(uiState.budgetsUiState.filteringUiInfo.hasAppliedFilters)
        assertFalse(uiState.budgetsUiState.filteringUiInfo.showFilterBadge)
        assertFalse(uiState.budgetsUiState.filteringUiInfo.showSortBadge)

        assertEquals(fakeReportBudget, uiState.reportUiState.reportBudget)

        assertEquals(fakeFiRe, uiState.fireUiState.fire)
    }

    @Test
    fun `emits success state with null report budget and fire`() = runTest {
        emitAllSuccess(reportBudget = null, fire = null)

        val result = invokeUseCase().first()

        advanceUntilIdle()

        assertTrue(result is Async.Success)
        val uiState = result.data
        assertFalse(uiState.isLoading)
        assertFalse(uiState.hasError)
        assertNull(uiState.reportUiState.reportBudget)
        assertNull(uiState.fireUiState.fire)
    }

    @Test
    fun `pages include report when reportBudget is not null`() = runTest {
        emitAllSuccess(reportBudget = fakeReportBudget)

        val result = invokeUseCase().first()

        advanceUntilIdle()

        assertTrue(result is Async.Success)
        assertNotNull(result.data.reportUiState.reportBudget)
    }

    @Test
    fun `pages exclude report when reportBudget is null`() = runTest {
        emitAllSuccess(reportBudget = null)

        val result = invokeUseCase().first()

        advanceUntilIdle()

        assertTrue(result is Async.Success)
        assertNull(result.data.reportUiState.reportBudget)
    }

    @Test
    fun `pages include fire when fire is not null`() = runTest {
        emitAllSuccess(fire = fakeFiRe)

        val result = invokeUseCase().first()

        advanceUntilIdle()

        assertTrue(result is Async.Success)
        assertNotNull(result.data.fireUiState.fire)
    }

    @Test
    fun `pages exclude fire when fire is null`() = runTest {
        emitAllSuccess(fire = null)

        val result = invokeUseCase().first()

        advanceUntilIdle()

        assertTrue(result is Async.Success)
        assertNull(result.data.fireUiState.fire)
    }

    @Test
    fun `observes a page only once it is opened`() = runTest {
        emitAllSuccess()
        val openedPagesFlow = MutableStateFlow<Set<Page>>(setOf(FinancePage.Expenses))
        val results = mutableListOf<FinanceUiState>()

        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            invokeUseCase(openedPagesFlow = openedPagesFlow).collect { results += (it as Async.Success).data }
        }
        advanceUntilIdle()

        val beforeOpening = results.last()
        assertEquals(fakeExpenses, beforeOpening.expensesUiState.expenses)
        assertTrue(beforeOpening.investmentsUiState.isLoading)
        assertTrue(beforeOpening.reportUiState.isLoading)

        openedPagesFlow.value = setOf(FinancePage.Expenses, FinancePage.Investments)
        advanceUntilIdle()

        val afterOpening = results.last()
        assertFalse(afterOpening.investmentsUiState.isLoading)
        assertEquals(fakeInvestments, afterOpening.investmentsUiState.investments)
        assertTrue(results.none { it.isLoading })

        job.cancel()
    }
}
