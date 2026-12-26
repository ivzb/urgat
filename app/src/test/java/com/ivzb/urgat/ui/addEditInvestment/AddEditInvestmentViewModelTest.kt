package com.ivzb.urgat.ui.addEditInvestment

import com.ivzb.urgat.R
import com.ivzb.urgat.data.investment.Investment
import com.ivzb.urgat.data.marketPrice.PriceHistoryRange
import com.ivzb.urgat.domain.investment.FakeCreateInvestmentUseCase
import com.ivzb.urgat.domain.investment.FakeDeleteInvestmentUseCase
import com.ivzb.urgat.domain.investment.FakeGetInvestmentUseCase
import com.ivzb.urgat.domain.investment.FakeGetLastUsedInvestmentCurrencyUseCase
import com.ivzb.urgat.domain.investment.FakeUpdateInvestmentUseCase
import com.ivzb.urgat.domain.marketPrice.FakeGetPriceHistoryUseCase
import com.ivzb.urgat.domain.marketPrice.FakePriceHistoryRangeUseCases
import com.ivzb.urgat.ui.components.PreviewMode
import java.math.BigDecimal
import kotlin.test.assertFailsWith
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddEditInvestmentViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var getUseCase: FakeGetInvestmentUseCase

    private lateinit var getLastUsedCurrencyUseCase: FakeGetLastUsedInvestmentCurrencyUseCase

    private lateinit var createUseCase: FakeCreateInvestmentUseCase

    private lateinit var updateUseCase: FakeUpdateInvestmentUseCase

    private lateinit var deleteUseCase: FakeDeleteInvestmentUseCase

    private lateinit var priceHistoryRangeUseCases: FakePriceHistoryRangeUseCases

    private lateinit var getPriceHistoryUseCase: FakeGetPriceHistoryUseCase

    private lateinit var viewModel: AddEditInvestmentViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)

        getUseCase = FakeGetInvestmentUseCase()
        getLastUsedCurrencyUseCase = FakeGetLastUsedInvestmentCurrencyUseCase()
        createUseCase = FakeCreateInvestmentUseCase()
        updateUseCase = FakeUpdateInvestmentUseCase()
        deleteUseCase = FakeDeleteInvestmentUseCase()
        priceHistoryRangeUseCases = FakePriceHistoryRangeUseCases()
        getPriceHistoryUseCase = FakeGetPriceHistoryUseCase()

        viewModel = createViewModel(id = null)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `init with id loads price history for the remembered range`() = runTest {
        priceHistoryRangeUseCases.range.value = PriceHistoryRange.YEAR
        getUseCase.toReturn = sampleInvestment()

        viewModel = createViewModel(id = "123")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(PriceHistoryRange.YEAR, state.priceHistoryRange)
        assertEquals(PriceHistoryRange.YEAR, state.priceHistory?.range)
        assertEquals(listOf("SNP" to PriceHistoryRange.YEAR), getPriceHistoryUseCase.calls)
    }

    @Test
    fun `selecting a price history range remembers it and reloads the price history`() = runTest {
        getUseCase.toReturn = sampleInvestment()
        viewModel = createViewModel(id = "123")
        advanceUntilIdle()

        viewModel.onIntent(AddEditInvestmentIntent.SelectPriceHistoryRange(PriceHistoryRange.MONTH))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(PriceHistoryRange.MONTH, priceHistoryRangeUseCases.range.value)
        assertEquals(PriceHistoryRange.MONTH, state.priceHistoryRange)
        assertEquals(PriceHistoryRange.MONTH, state.priceHistory?.range)
    }

    @Test
    fun `stale investment does not load price history`() = runTest {
        getUseCase.toReturn = sampleInvestment().copy(isMarketPriceStale = true)

        viewModel = createViewModel(id = "123")
        advanceUntilIdle()

        assertTrue(getPriceHistoryUseCase.calls.isEmpty())
        assertNull(viewModel.uiState.value.priceHistory)
    }

    private fun sampleInvestment() = Investment(
        id = "123",
        name = "SNP",
        shares = BigDecimal("1"),
        costPrice = BigDecimal("100"),
        marketPrice = BigDecimal("110"),
        category = "ETF",
        currency = "USD",
        date = 0L,
        isDeleted = false,
        createdAt = 0L,
    )

    @Test
    fun `init without id does not load investment`() = runTest {
        assertNull(getUseCase.calledWithId)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `init with id loads investment`() = runTest {
        val investmentId = "123"
        val investment = Investment(
            id = investmentId,
            name = "SNP 500",
            shares = BigDecimal("150"),
            costPrice = BigDecimal("250"),
            marketPrice = BigDecimal("0"),
            category = "etfs",
            currency = "USD",
            date = 1L,
            isDeleted = false,
            createdAt = 1L,
        )

        getUseCase.toReturn = investment

        viewModel = createViewModel(id = investmentId)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("SNP 500", state.name)
        assertEquals("150", state.shares)
        assertEquals("250", state.costPrice)
        assertEquals("etfs", state.category)
        assertEquals("USD", state.currency)
        assertEquals(1L, state.date)
        assertEquals(true, state.withDelete)
        assertEquals(PreviewMode.Enabled, state.previewMode)
        assertEquals(R.string.view_investment, state.screenTitleResId)
        assertEquals(investment, state.investment)
        assertEquals(false, state.shouldNavigateBack)
    }

    @Test
    fun `togglePreviewMode switches between preview and edit keeping edits`() = runTest {
        val investmentId = "123"
        getUseCase.toReturn = Investment(
            id = investmentId,
            name = "SNP 500",
            shares = BigDecimal("150"),
            costPrice = BigDecimal("250"),
            marketPrice = BigDecimal("0"),
            category = "etfs",
            currency = "USD",
            date = 1L,
            isDeleted = false,
            createdAt = 1L,
        )

        viewModel = createViewModel(id = investmentId)

        advanceUntilIdle()

        viewModel.onIntent(AddEditInvestmentIntent.TogglePreviewMode)
        assertFalse(viewModel.uiState.value.previewMode.isEnabled)
        assertEquals(R.string.edit_investment, viewModel.uiState.value.screenTitleResId)

        viewModel.onIntent(AddEditInvestmentIntent.UpdateShares("200"))
        viewModel.onIntent(AddEditInvestmentIntent.TogglePreviewMode)

        val state = viewModel.uiState.value
        assertTrue(state.previewMode.isEnabled)
        assertEquals(R.string.view_investment, state.screenTitleResId)
        assertEquals("200", state.shares)
    }

    @Test
    fun `togglePreviewMode for new investment previews the draft`() = runTest {
        viewModel.onIntent(AddEditInvestmentIntent.TogglePreviewMode)

        val state = viewModel.uiState.value
        assertTrue(state.previewMode.isEnabled)
        assertEquals(R.string.view_investment, state.screenTitleResId)
    }

    @Test
    fun `updateName updates uiState`() = runTest {
        viewModel.onIntent(AddEditInvestmentIntent.UpdateName("SNP 500"))
        assertEquals("SNP 500", viewModel.uiState.value.name)
    }

    @Test
    fun `updateCurrency updates uiState`() = runTest {
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCurrency("USD"))
        assertEquals("USD", viewModel.uiState.value.currency)
    }

    @Test
    fun `updateShares updates uiState`() = runTest {
        viewModel.onIntent(AddEditInvestmentIntent.UpdateShares("150"))
        assertEquals("150", viewModel.uiState.value.shares)
    }

    @Test
    fun `updateCategory updates uiState`() = runTest {
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCategory("etfs"))
        assertEquals("etfs", viewModel.uiState.value.category)
    }

    @Test
    fun `saveInvestment with empty fields shows message`() = runTest {
        viewModel.onIntent(AddEditInvestmentIntent.SaveInvestment)
        assertEquals(R.string.empty_investment_message, viewModel.uiState.value.userMessage)
    }

    @Test
    fun `saveInvestment with spaces shows message`() = runTest {
        viewModel.onIntent(AddEditInvestmentIntent.UpdateName(" "))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCurrency(" "))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateShares(" "))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCategory(" "))
        viewModel.onIntent(AddEditInvestmentIntent.SaveInvestment)

        advanceUntilIdle()

        assertTrue(createUseCase.created.isEmpty())
        val uiState = viewModel.uiState.value
        assertEquals(R.string.empty_investment_message, uiState.userMessage)
        assertFalse(uiState.shouldNavigateBack)
    }

    @Test
    fun `saveInvestment creates new investment`() = runTest {
        viewModel.onIntent(AddEditInvestmentIntent.UpdateName("SNP 500"))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateShares("250"))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCostPrice("120"))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCategory("etfs"))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCurrency("USD"))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateDate(1L))
        viewModel.onIntent(AddEditInvestmentIntent.SaveInvestment)

        advanceUntilIdle()

        val expected = listOf("SNP 500", BigDecimal("250"), BigDecimal("120"), "etfs", "USD", 1L)
        val actual = createUseCase.created
        assertEquals(expected, actual)
        assertTrue(viewModel.uiState.value.shouldNavigateBack)
    }

    @Test
    fun `saveInvestment creates new investment trimmed`() = runTest {
        viewModel.onIntent(AddEditInvestmentIntent.UpdateName(" SNP 500 "))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateShares(" 250 "))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCostPrice(" 370 "))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCategory(" etfs "))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCurrency(" USD "))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateDate(1L))
        viewModel.onIntent(AddEditInvestmentIntent.SaveInvestment)

        advanceUntilIdle()

        val expected = listOf("SNP 500", BigDecimal("250"), BigDecimal("370"), "etfs", "USD", 1L)
        val actual = createUseCase.created
        assertEquals(expected, actual)
        assertTrue(viewModel.uiState.value.shouldNavigateBack)
    }

    @Test
    fun `saveInvestment updates existing investment`() = runTest {
        val investmentId = "123"
        val investment = Investment(
            id = investmentId,
            name = "SNP 500",
            shares = BigDecimal("150"),
            costPrice = BigDecimal("250"),
            marketPrice = BigDecimal("0"),
            category = "etfs",
            currency = "USD",
            date = 1L,
            isDeleted = false,
            createdAt = 1L,
        )
        getUseCase.toReturn = investment

        viewModel = createViewModel(id = investmentId)

        advanceUntilIdle()

        val uiState = viewModel.uiState.value
        assertEquals(investment.name, uiState.name)
        assertEquals(investment.shares.toString(), uiState.shares)
        assertEquals(investment.costPrice.toString(), uiState.costPrice)
        assertEquals(investment.category, uiState.category)
        assertEquals(investment.currency, uiState.currency)
        assertEquals(investment.date, uiState.date)
        assertFalse(uiState.isLoading)

        viewModel.onIntent(AddEditInvestmentIntent.UpdateName("NVDA"))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCurrency("EUR"))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateShares("370"))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCategory("stocks"))
        viewModel.onIntent(AddEditInvestmentIntent.SaveInvestment)

        advanceUntilIdle()

        val expected = updateUseCase.updated
        val actual = listOf(investmentId, "NVDA", BigDecimal("370"), BigDecimal("250"), "stocks", "EUR", 1L)
        assertEquals(expected, actual)
        assertEquals(true, viewModel.uiState.value.shouldNavigateBack)
    }

    @Test
    fun `saveInvestment updates existing investment trimmed`() = runTest {
        val investmentId = "123"
        val investment = Investment(
            id = investmentId,
            name = "SNP 500",
            shares = BigDecimal("150"),
            costPrice = BigDecimal("250"),
            marketPrice = BigDecimal("0"),
            category = "etfs",
            currency = "USD",
            date = 1L,
            isDeleted = false,
            createdAt = 1L,
        )
        getUseCase.toReturn = investment

        viewModel = createViewModel(id = investmentId)

        advanceUntilIdle()

        val uiState = viewModel.uiState.value
        assertEquals(investment.name, uiState.name)
        assertEquals(investment.shares.toString(), uiState.shares)
        assertEquals(investment.costPrice.toString(), uiState.costPrice)
        assertEquals(investment.category, uiState.category)
        assertEquals(investment.currency, uiState.currency)
        assertEquals(investment.date, uiState.date)
        assertFalse(uiState.isLoading)

        viewModel.onIntent(AddEditInvestmentIntent.UpdateName(" NVDA "))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCurrency(" EUR "))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateShares(" 370 "))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCostPrice(" 250 "))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCategory(" stocks "))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateDate(1L))
        viewModel.onIntent(AddEditInvestmentIntent.SaveInvestment)

        advanceUntilIdle()

        val expected = updateUseCase.updated
        val actual = listOf(investmentId, "NVDA", BigDecimal("370"), BigDecimal("250"), "stocks", "EUR", 1L)
        assertEquals(expected, actual)
        assertEquals(true, viewModel.uiState.value.shouldNavigateBack)
    }

    @Test
    fun `deleteInvestment deletes existing investment`() = runTest {
        val investmentId = "123"

        viewModel = createViewModel(id = investmentId)
        advanceUntilIdle()

        viewModel.onIntent(AddEditInvestmentIntent.DeleteInvestment)
        advanceUntilIdle()

        val (id) = deleteUseCase.deleted
        assertEquals(investmentId, id)
    }

    @Test
    fun `deleteInvestment deletes non-existing investment`() = runTest {
        assertFailsWith<Exception> {
            viewModel.onIntent(AddEditInvestmentIntent.DeleteInvestment)

            val uiState = viewModel.uiState.value
            assertEquals(R.string.something_went_wrong, uiState.userMessage)
        }
    }

    @Test
    fun `duplicateInvestment resets state to create mode with current data`() = runTest {
        val investmentId = "123"
        val investment = Investment(
            id = investmentId,
            name = "SNP 500",
            shares = BigDecimal("150"),
            costPrice = BigDecimal("250"),
            marketPrice = BigDecimal("0"),
            category = "etfs",
            currency = "USD",
            date = 123L,
            isDeleted = false,
            createdAt = 123L,
        )
        getUseCase.toReturn = investment

        viewModel = createViewModel(investmentId)

        advanceUntilIdle()

        viewModel.onIntent(AddEditInvestmentIntent.DuplicateInvestment)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(R.string.add_investment, state.screenTitleResId)
        assertEquals("SNP 500", state.name)
        assertEquals("150", state.shares)
        assertEquals("250", state.costPrice)
        assertEquals("etfs", state.category)
        assertEquals("USD", state.currency)
        assertTrue(state.date > 123L)
        assertFalse(state.withDelete)
        assertFalse(state.withDuplicate)
        assertEquals(PreviewMode(), state.previewMode)
        assertNull(state.investment)
        assertFalse(state.shouldNavigateBack)
    }

    @Test
    fun `duplicateInvestment then save creates new investment`() = runTest {
        val investmentId = "123"
        val investment = Investment(
            id = investmentId,
            name = "SNP 500",
            shares = BigDecimal("150"),
            costPrice = BigDecimal("250"),
            marketPrice = BigDecimal("0"),
            category = "etfs",
            currency = "USD",
            date = 123L,
            isDeleted = false,
            createdAt = 123L,
        )
        getUseCase.toReturn = investment

        viewModel = createViewModel(investmentId)

        advanceUntilIdle()

        viewModel.onIntent(AddEditInvestmentIntent.DuplicateInvestment)

        advanceUntilIdle()

        viewModel.onIntent(AddEditInvestmentIntent.SaveInvestment)

        advanceUntilIdle()

        assertTrue(createUseCase.created.isNotEmpty())
        assertTrue(updateUseCase.updated.isEmpty())
        assertTrue(viewModel.uiState.value.shouldNavigateBack)
    }

    @Test
    fun `duplicateInvestment with modified fields then save creates new investment`() = runTest {
        val investmentId = "456"
        val investment = Investment(
            id = investmentId,
            name = "SNP 500",
            shares = BigDecimal("150"),
            costPrice = BigDecimal("250"),
            marketPrice = BigDecimal("0"),
            category = "etfs",
            currency = "USD",
            date = 123L,
            isDeleted = false,
            createdAt = 123L,
        )
        getUseCase.toReturn = investment

        viewModel = createViewModel(investmentId)

        advanceUntilIdle()

        viewModel.onIntent(AddEditInvestmentIntent.UpdateName("NVDA"))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateShares("300"))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCostPrice("500"))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCategory("stocks"))
        viewModel.onIntent(AddEditInvestmentIntent.UpdateCurrency("EUR"))
        viewModel.onIntent(AddEditInvestmentIntent.DuplicateInvestment)

        advanceUntilIdle()

        viewModel.onIntent(AddEditInvestmentIntent.SaveInvestment)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(R.string.add_investment, state.screenTitleResId)
        assertTrue(createUseCase.created.isNotEmpty())
        assertTrue(updateUseCase.updated.isEmpty())
        assertTrue(state.shouldNavigateBack)
    }

    @Test
    fun `duplicateInvestment without id shows error`() = runTest {
        assertFailsWith<Exception> {
            viewModel.onIntent(AddEditInvestmentIntent.DuplicateInvestment)

            val uiState = viewModel.uiState.value
            assertEquals(R.string.something_went_wrong, uiState.userMessage)
        }
    }

    @Test
    fun `userMessageShown clears message`() = runTest {
        viewModel.onIntent(AddEditInvestmentIntent.SaveInvestment)
        assertNotNull(viewModel.uiState.value.userMessage)

        viewModel.onIntent(AddEditInvestmentIntent.UserMessageShown)
        assertNull(viewModel.uiState.value.userMessage)
    }

    @Test
    fun `init without id autofills last used currency`() = runTest {
        getLastUsedCurrencyUseCase.toReturn = "USD"

        viewModel = createViewModel(id = null)

        advanceUntilIdle()

        assertEquals("USD", viewModel.uiState.value.currency)
    }

    @Test
    fun `init without id and no last currency keeps empty currency`() = runTest {
        getLastUsedCurrencyUseCase.toReturn = null

        viewModel = createViewModel(id = null)

        advanceUntilIdle()

        assertEquals("", viewModel.uiState.value.currency)
    }

    @Test
    fun `init with id does not autofill last used currency`() = runTest {
        getLastUsedCurrencyUseCase.toReturn = "GBP"
        val investmentId = "123"
        val investment = Investment(
            id = investmentId,
            name = "SNP 500",
            shares = BigDecimal("150"),
            costPrice = BigDecimal("250"),
            marketPrice = BigDecimal("0"),
            category = "etfs",
            currency = "USD",
            date = 1L,
            isDeleted = false,
            createdAt = 1L,
        )
        getUseCase.toReturn = investment

        viewModel = createViewModel(id = investmentId)

        advanceUntilIdle()

        assertEquals("USD", viewModel.uiState.value.currency)
    }

    private fun createViewModel(id: String?): AddEditInvestmentViewModel {
        val route = AddEditInvestmentRoute(id, if (id == null) R.string.add_investment else R.string.edit_investment)

        return AddEditInvestmentViewModel(
            route,
            getUseCase,
            getLastUsedCurrencyUseCase,
            createUseCase,
            updateUseCase,
            deleteUseCase,
            priceHistoryRangeUseCases,
            getPriceHistoryUseCase,
            priceHistoryRangeUseCases,
        )
    }

}
