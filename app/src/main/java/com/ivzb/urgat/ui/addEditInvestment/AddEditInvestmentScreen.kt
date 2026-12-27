package com.ivzb.urgat.ui.addEditInvestment

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ivzb.urgat.R
import com.ivzb.urgat.data.investment.Investment
import com.ivzb.urgat.data.marketPrice.PriceHistory
import com.ivzb.urgat.data.marketPrice.PriceHistoryRange
import com.ivzb.urgat.ui.components.AllDevicesPreview
import com.ivzb.urgat.ui.components.DatePicker
import com.ivzb.urgat.ui.components.DeleteButton
import com.ivzb.urgat.ui.components.LoadingState
import com.ivzb.urgat.ui.components.MoreMenu
import com.ivzb.urgat.ui.components.PreviewField
import com.ivzb.urgat.ui.components.PreviewMode
import com.ivzb.urgat.ui.components.PreviewModeToggleButton
import com.ivzb.urgat.ui.components.PreviewPriceChange
import com.ivzb.urgat.ui.components.PreviewPriceHistory
import com.ivzb.urgat.ui.components.TextTopAppBar
import com.ivzb.urgat.ui.components.rememberDebouncedClick
import com.ivzb.urgat.ui.components.responsiveButtonWidth
import com.ivzb.urgat.ui.theme.UrgatTheme
import com.ivzb.urgat.util.format
import com.ivzb.urgat.util.formatCurrency
import com.ivzb.urgat.util.formatPrice
import com.ivzb.urgat.util.toLocalDate
import java.math.BigDecimal
import kotlinx.coroutines.launch

private enum class FieldId {
    Name,
    Shares,
    Cost,
    Category,
    Currency,
    Date,
}

@Composable
fun AddEditInvestmentScreen(
    viewModel: AddEditInvestmentViewModel,

    onBack: () -> Unit,

    modifier: Modifier = Modifier,
) {

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AddEditInvestmentScreen(
        uiState = uiState,
        onIntent = viewModel::onIntent,
        onBack = onBack,
        modifier = modifier
    )

    LaunchedEffect(uiState.shouldNavigateBack) {
        if (uiState.shouldNavigateBack) {
            onBack()
        }
    }
}

@VisibleForTesting
@Composable
fun AddEditInvestmentScreen(
    uiState: AddEditInvestmentUiState,
    onIntent: (AddEditInvestmentIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val focusRequesters = remember {
        List(FieldId.entries.size) { FocusRequester() }
    }

    Scaffold(
        topBar = {
            AddEditInvestmentTopAppBar(
                uiState = uiState,
                onIntent = onIntent,
                onBack = onBack,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) { innerPadding ->

        Column(
            modifier = modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(
                    horizontal = dimensionResource(R.dimen.content_padding_horizontal),
                    vertical = dimensionResource(R.dimen.content_padding_vertical),
                )
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (uiState.isLoading) {
                LoadingState(
                    label = R.string.loading,
                    modifier = Modifier.weight(1f)
                )
            } else if (uiState.previewMode.isEnabled) {
                InvestmentPreviewContent(uiState = uiState, onIntent = onIntent)
            } else {
                AddEditInvestmentForm(
                    uiState = uiState,
                    onIntent = onIntent,
                    focusRequesters = focusRequesters,
                )
            }
        }
    }

    uiState.userMessage?.let { userMessage ->
        val snackbarText = stringResource(userMessage)

        LaunchedEffect(userMessage) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(snackbarText)
                onIntent(AddEditInvestmentIntent.UserMessageShown)
            }
        }
    }
}

@Composable
private fun AddEditInvestmentTopAppBar(
    uiState: AddEditInvestmentUiState,
    onIntent: (AddEditInvestmentIntent) -> Unit,
    onBack: () -> Unit,
) {
    TextTopAppBar(
        title = uiState.screenTitleResId,
        onBack = onBack,
        actionsContent = {
            PreviewModeToggleButton(
                previewMode = uiState.previewMode,
                onClick = { onIntent(AddEditInvestmentIntent.TogglePreviewMode) },
            )

            if (uiState.withDelete) {
                DeleteButton(onClick = { onIntent(AddEditInvestmentIntent.DeleteInvestment) })
            }

            MoreMenu(
                listOfNotNull(
                    (R.string.duplicate to { onIntent(AddEditInvestmentIntent.DuplicateInvestment) }).takeIf { uiState.withDuplicate },
                )
            )
        },
    )
}

@Composable
private fun ColumnScope.AddEditInvestmentForm(
    uiState: AddEditInvestmentUiState,
    onIntent: (AddEditInvestmentIntent) -> Unit,
    focusRequesters: List<FocusRequester>,
) {
    var nameTextFieldValue by remember { mutableStateOf(TextFieldValue(uiState.name)) }

    NameRow(
        nameTextFieldValue = nameTextFieldValue,
        onNameChange = {
            nameTextFieldValue = it
            onIntent(AddEditInvestmentIntent.UpdateName(it.text))
        },
        focusRequesters = focusRequesters,
    )

    Spacer(
        modifier = Modifier
            .height(dimensionResource(R.dimen.vertical_margin))
    )

    SharesAndCostRow(
        uiState = uiState,
        onIntent = onIntent,
        focusRequesters = focusRequesters,
    )

    Spacer(
        modifier = Modifier
            .height(dimensionResource(R.dimen.vertical_margin))
    )

    CategoryRow(
        category = uiState.category,
        onIntent = onIntent,
        focusRequesters = focusRequesters,
    )

    Spacer(
        modifier = Modifier
            .height(dimensionResource(R.dimen.vertical_margin))
    )

    CurrencyAndDateRow(
        uiState = uiState,
        onIntent = onIntent,
        focusRequesters = focusRequesters,
    )

    Spacer(
        modifier = Modifier
            .weight(1f)
    )

    SaveButton(
        onIntent = onIntent,
    )

    LaunchedEffect(uiState.focusIndex) {
        focusRequesters.getOrNull(uiState.focusIndex)?.requestFocus()
    }

    LaunchedEffect(uiState.isLoading) {
        nameTextFieldValue = TextFieldValue(
            text = uiState.name,
            selection = TextRange(uiState.name.length)
        )

        focusRequesters.getOrNull(uiState.focusIndex)?.requestFocus()
    }
}

@Composable
private fun NameRow(
    nameTextFieldValue: TextFieldValue,
    onNameChange: (TextFieldValue) -> Unit,
    focusRequesters: List<FocusRequester>,
) {
    TextField(
        value = nameTextFieldValue,
        onValueChange = onNameChange,
        placeholder = { Text(text = stringResource(id = R.string.investment_hint)) },
        maxLines = 1,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Next
        ),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequesters[FieldId.Name.ordinal]),
    )
}

@Composable
private fun SharesAndCostRow(
    uiState: AddEditInvestmentUiState,
    onIntent: (AddEditInvestmentIntent) -> Unit,
    focusRequesters: List<FocusRequester>,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.horizontal_margin))
    ) {
        TextField(
            value = uiState.shares,
            onValueChange = {
                onIntent(AddEditInvestmentIntent.UpdateShares(it))
            },
            placeholder = { Text(stringResource(id = R.string.shares_hint)) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Next
            ),
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequesters[FieldId.Shares.ordinal]),
        )

        TextField(
            value = uiState.costPrice,
            onValueChange = {
                onIntent(AddEditInvestmentIntent.UpdateCostPrice(it))
            },
            placeholder = { Text(stringResource(id = R.string.cost_price_hint)) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Next
            ),
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequesters[FieldId.Cost.ordinal]),
        )
    }
}

@Composable
private fun CategoryRow(
    category: String,
    onIntent: (AddEditInvestmentIntent) -> Unit,
    focusRequesters: List<FocusRequester>,
) {
    TextField(
        value = category,
        onValueChange = {
            onIntent(AddEditInvestmentIntent.UpdateCategory(it))
        },
        placeholder = { Text(stringResource(id = R.string.category_hint)) },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Next
        ),
        maxLines = 1,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequesters[FieldId.Category.ordinal]),
    )
}

@Composable
private fun CurrencyAndDateRow(
    uiState: AddEditInvestmentUiState,
    onIntent: (AddEditInvestmentIntent) -> Unit,
    focusRequesters: List<FocusRequester>,
) {
    val focusManager = LocalFocusManager.current

    Row(
        modifier = Modifier
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.horizontal_margin))
    ) {
        TextField(
            value = uiState.currency,
            onValueChange = {
                onIntent(AddEditInvestmentIntent.UpdateCurrency(it))
            },
            placeholder = { Text(stringResource(id = R.string.currency_hint)) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done
            ),
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequesters[FieldId.Currency.ordinal]),
        )

        DatePicker(
            timestamp = uiState.date,
            onTimestampSelected = {
                onIntent(AddEditInvestmentIntent.UpdateDate(it))
            }
        ) { selectedDate, showDatePicker ->

            TextField(
                value = selectedDate,
                onValueChange = {},
                placeholder = { Text(stringResource(id = R.string.date_hint)) },
                label = { Text(stringResource(id = R.string.date_hint)) },
                readOnly = true,
                maxLines = 1,
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = stringResource(id = R.string.date_hint)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequesters[FieldId.Date.ordinal])
                    .onFocusChanged {
                        if (it.isFocused) {
                            showDatePicker()
                            focusManager.clearFocus()
                        }
                    },
            )
        }
    }
}

@Composable
private fun InvestmentPreviewContent(
    uiState: AddEditInvestmentUiState,
    onIntent: (AddEditInvestmentIntent) -> Unit,
) {
    val currency = uiState.currency.formatCurrency()

    PreviewField(label = R.string.name, value = uiState.name)

    uiState.investment?.let { investment ->
        InvestmentMarketPreview(
            investment = investment,
            priceHistoryRange = uiState.priceHistoryRange,
            priceHistory = uiState.priceHistory,
            isPriceHistoryLoading = uiState.isPriceHistoryLoading,
            onIntent = onIntent,
        )
    }

    PreviewField(label = R.string.shares_hint, value = uiState.shares)
    PreviewField(label = R.string.cost_price_hint, value = "${uiState.costPrice} $currency".trim())
    PreviewField(label = R.string.category_hint, value = uiState.category)
    PreviewField(label = R.string.currency_hint, value = currency)
    PreviewField(label = R.string.date, value = uiState.date.toLocalDate().format())
}

@Composable
private fun InvestmentMarketPreview(
    investment: Investment,
    priceHistoryRange: PriceHistoryRange,
    priceHistory: PriceHistory?,
    isPriceHistoryLoading: Boolean,
    onIntent: (AddEditInvestmentIntent) -> Unit,
) {
    investment.description?.let { description ->
        PreviewField(label = R.string.description, value = description)
    }

    // a stale quote is only the cost price, there is no market data to show
    if (investment.isMarketPriceStale) return

    PreviewPriceHistory(
        range = priceHistoryRange,
        priceHistory = priceHistory,
        isLoading = isPriceHistoryLoading,
        formatPrice = { it.toBigDecimal().format(digits = investment.pricePrecision) },
        onRangeChange = { onIntent(AddEditInvestmentIntent.SelectPriceHistoryRange(it)) },
    )

    PreviewField(
        label = R.string.market_price,
        value = investment.marketPrice.formatPrice(investment.currency, digits = investment.pricePrecision),
    )

    PreviewPriceChange(
        range = priceHistoryRange,
        priceHistory = priceHistory,
        // the market price is converted to the investment's currency, the quote's price is not
        price = investment.priceChange?.let { change -> investment.previousClosePrice?.plus(change) },
        previousClose = investment.previousClosePrice,
        digits = investment.pricePrecision,
    )
}

@Composable
private fun SaveButton(
    onIntent: (AddEditInvestmentIntent) -> Unit,
) {
    Button(
        onClick = rememberDebouncedClick {
            onIntent(AddEditInvestmentIntent.SaveInvestment)
        },
        modifier = Modifier
            .responsiveButtonWidth()
    ) {
        Text(stringResource(R.string.save))
    }
}

@AllDevicesPreview
@Composable
private fun AddInvestmentScreenPreview() {
    UrgatTheme {
        Surface {
            AddEditInvestmentScreen(
                uiState = AddEditInvestmentUiState(
                    screenTitleResId = R.string.add_investment,
                ),
                onIntent = {},
                onBack = {},
                modifier = Modifier
            )
        }
    }
}

@AllDevicesPreview
@Composable
private fun EditInvestmentContentPreview() {
    UrgatTheme {
        Surface {
            AddEditInvestmentScreen(
                uiState = AddEditInvestmentUiState(
                    screenTitleResId = R.string.edit_investment,
                    name = "SNP 500",
                    currency = "USD",
                    shares = "500",
                ),
                onIntent = {},
                onBack = {},
                modifier = Modifier
            )
        }
    }
}

@AllDevicesPreview
@Composable
private fun PreviewInvestmentContentPreview() {
    UrgatTheme {
        Surface {
            AddEditInvestmentScreen(
                uiState = AddEditInvestmentUiState(
                    screenTitleResId = R.string.view_investment,
                    name = "SNP 500",
                    currency = "USD",
                    shares = "500",
                    costPrice = "512.34",
                    category = "ETF",
                    withDelete = true,
                    withDuplicate = true,
                    previewMode = PreviewMode.Enabled,
                    investment = previewInvestment,
                    priceHistory = PriceHistory(
                        range = PriceHistoryRange.DAY,
                        prices = previewInvestment.priceHistory,
                        baseline = previewInvestment.previousClosePrice?.toDouble(),
                    ),
                ),
                onIntent = {},
                onBack = {},
                modifier = Modifier
            )
        }
    }
}

private val previewInvestment = Investment(
    id = "1",
    name = "SNP 500",
    shares = BigDecimal("500"),
    costPrice = BigDecimal("512.34"),
    marketPrice = BigDecimal("530.12"),
    category = "ETF",
    currency = "USD",
    date = 0L,
    isDeleted = false,
    createdAt = 0L,
    description = "SPDR S&P 500 ETF Trust",
    pricePrecision = 2,
    previousClosePrice = BigDecimal("525.00"),
    priceChange = BigDecimal("5.12"),
    priceHistory = listOf(525.4, 524.1, 526.8, 527.3, 526.2, 528.9, 529.5, 528.7, 530.12),
)

@AllDevicesPreview
@Composable
private fun LoadingContentPreview() {
    UrgatTheme {
        Surface {
            AddEditInvestmentScreen(
                uiState = AddEditInvestmentUiState(
                    screenTitleResId = R.string.edit_investment,
                    isLoading = true,
                ),
                onIntent = {},
                onBack = {},
                modifier = Modifier
            )
        }
    }
}
