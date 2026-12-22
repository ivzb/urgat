package com.ivzb.urgat.ui.addEditExpense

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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.ivzb.urgat.ui.components.AllDevicesPreview
import com.ivzb.urgat.ui.components.CheckboxWithLabel
import com.ivzb.urgat.ui.components.DatePicker
import com.ivzb.urgat.ui.components.DeleteButton
import com.ivzb.urgat.ui.components.LoadingState
import com.ivzb.urgat.ui.components.MoreMenu
import com.ivzb.urgat.ui.components.PreviewField
import com.ivzb.urgat.ui.components.PreviewMode
import com.ivzb.urgat.ui.components.PreviewModeToggleButton
import com.ivzb.urgat.ui.components.TextTopAppBar
import com.ivzb.urgat.ui.components.rememberDebouncedClick
import com.ivzb.urgat.ui.components.responsiveButtonWidth
import com.ivzb.urgat.ui.theme.UrgatTheme
import com.ivzb.urgat.util.annotateExpenses
import com.ivzb.urgat.util.format
import com.ivzb.urgat.util.sanitize
import com.ivzb.urgat.util.toLocalDate
import kotlinx.coroutines.launch

private enum class FieldId {
    Name,
    Amount,
    Currency,
    Category,
    Date,
}

@Composable
fun AddEditExpenseScreen(
    viewModel: AddEditExpenseViewModel,

    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AddEditExpenseScreen(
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
fun AddEditExpenseScreen(
    uiState: AddEditExpenseUiState,
    onIntent: (AddEditExpenseIntent) -> Unit,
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
            AddEditExpenseTopAppBar(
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
                ExpensePreviewContent(uiState = uiState)
            } else {
                AddEditExpenseForm(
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
                onIntent(AddEditExpenseIntent.UserMessageShown)
            }
        }
    }
}

@Composable
private fun AddEditExpenseTopAppBar(
    uiState: AddEditExpenseUiState,
    onIntent: (AddEditExpenseIntent) -> Unit,
    onBack: () -> Unit,
) {
    TextTopAppBar(
        title = uiState.screenTitleResId,
        onBack = onBack,
        actionsContent = {
            PreviewModeToggleButton(
                previewMode = uiState.previewMode,
                onClick = { onIntent(AddEditExpenseIntent.TogglePreviewMode) },
            )

            if (uiState.withDelete) {
                DeleteButton(onClick = { onIntent(AddEditExpenseIntent.DeleteExpense) })
            }

            MoreMenu(
                listOfNotNull(
                    (R.string.duplicate to { onIntent(AddEditExpenseIntent.DuplicateExpense) }).takeIf { uiState.withDuplicate },
                )
            )
        },
    )
}

@Composable
private fun ColumnScope.AddEditExpenseForm(
    uiState: AddEditExpenseUiState,
    onIntent: (AddEditExpenseIntent) -> Unit,
    focusRequesters: List<FocusRequester>,
) {
    var nameTextFieldValue by remember { mutableStateOf(TextFieldValue(uiState.name)) }

    NameRow(
        nameTextFieldValue = nameTextFieldValue,
        onNameChange = {
            nameTextFieldValue = it
            onIntent(AddEditExpenseIntent.UpdateName(it.text))
        },
        focusRequesters = focusRequesters,
    )

    Spacer(
        modifier = Modifier
            .height(dimensionResource(R.dimen.vertical_margin))
    )

    AmountAndCurrencyRow(
        uiState = uiState,
        onIntent = onIntent,
        focusRequesters = focusRequesters,
    )

    Spacer(
        modifier = Modifier
            .height(dimensionResource(R.dimen.vertical_margin))
    )

    CategoryAndDateRow(
        uiState = uiState,
        onIntent = onIntent,
        focusRequesters = focusRequesters,
    )

    Spacer(
        modifier = Modifier
            .height(dimensionResource(R.dimen.vertical_margin))
    )

    ExcludeFromAnalyticsRow(
        excludeFromAnalytics = uiState.excludeFromAnalytics,
        onIntent = onIntent,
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
        placeholder = { Text(text = stringResource(id = R.string.expense_hint)) },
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
private fun AmountAndCurrencyRow(
    uiState: AddEditExpenseUiState,
    onIntent: (AddEditExpenseIntent) -> Unit,
    focusRequesters: List<FocusRequester>,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.horizontal_margin))
    ) {
        TextField(
            value = uiState.amount,
            onValueChange = {
                onIntent(AddEditExpenseIntent.UpdateAmount(it))
            },
            placeholder = { Text(stringResource(id = R.string.amount_hint)) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Next,
            ),
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequesters[FieldId.Amount.ordinal]),
        )

        TextField(
            value = uiState.currency,
            onValueChange = {
                onIntent(AddEditExpenseIntent.UpdateCurrency(it))
            },
            placeholder = { Text(stringResource(id = R.string.currency_hint)) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next,
            ),
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequesters[FieldId.Currency.ordinal]),
        )
    }
}

@Composable
private fun CategoryAndDateRow(
    uiState: AddEditExpenseUiState,
    onIntent: (AddEditExpenseIntent) -> Unit,
    focusRequesters: List<FocusRequester>,
) {
    val focusManager = LocalFocusManager.current

    Row(
        modifier = Modifier
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.horizontal_margin))
    ) {
        TextField(
            value = uiState.category,
            onValueChange = {
                onIntent(AddEditExpenseIntent.UpdateCategory(it))
            },
            placeholder = { Text(stringResource(id = R.string.category_hint)) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
            ),
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequesters[FieldId.Category.ordinal]),
        )

        DatePicker(
            timestamp = uiState.date,
            onTimestampSelected = {
                onIntent(AddEditExpenseIntent.UpdateDate(it))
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
private fun ExcludeFromAnalyticsRow(
    excludeFromAnalytics: Boolean,
    onIntent: (AddEditExpenseIntent) -> Unit,
) {
    CheckboxWithLabel(
        value = excludeFromAnalytics,
        onValueChange = {
            onIntent(AddEditExpenseIntent.UpdateExcludeFromAnalytics(it))
        },
        label = stringResource(R.string.exclude_from_analytics),
    )
}

@Composable
private fun ExpensePreviewContent(
    uiState: AddEditExpenseUiState,
) {
    PreviewField(label = R.string.expense_hint, value = uiState.name)

    val amount = uiState.amount.sanitize().toBigDecimalOrNull()

    if (amount != null) {
        PreviewField(label = R.string.amount_hint, value = annotateExpenses(amount, uiState.currency))
    }

    PreviewField(label = R.string.category_hint, value = uiState.category)
    PreviewField(label = R.string.date, value = uiState.date.toLocalDate().format())
    PreviewField(
        label = R.string.exclude_from_analytics,
        value = stringResource(if (uiState.excludeFromAnalytics) R.string.yes else R.string.no),
    )
}

@Composable
private fun SaveButton(
    onIntent: (AddEditExpenseIntent) -> Unit,
) {
    Button(
        onClick = rememberDebouncedClick {
            onIntent(AddEditExpenseIntent.SaveExpense)
        },
        modifier = Modifier
            .responsiveButtonWidth()
    ) {
        Text(stringResource(R.string.save))
    }
}

@AllDevicesPreview
@Composable
private fun AddExpenseScreenPreview() {
    UrgatTheme {
        Surface {
            AddEditExpenseScreen(
                uiState = AddEditExpenseUiState(
                    screenTitleResId = R.string.add_expense,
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
private fun EditExpenseScreenPreview() {
    UrgatTheme {
        Surface {
            AddEditExpenseScreen(
                uiState = AddEditExpenseUiState(
                    screenTitleResId = R.string.edit_expense,
                    name = "Title",
                    amount = "12.3",
                    category = "",
                    date = 0L,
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
private fun PreviewExpenseScreenPreview() {
    UrgatTheme {
        Surface {
            AddEditExpenseScreen(
                uiState = AddEditExpenseUiState(
                    screenTitleResId = R.string.view_expense,
                    name = "Title",
                    amount = "12.3",
                    currency = "EUR",
                    category = "Groceries",
                    date = 0L,
                    withDelete = true,
                    withDuplicate = true,
                    previewMode = PreviewMode.Enabled,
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
private fun LoadingExpenseScreenPreview() {
    UrgatTheme {
        Surface {
            AddEditExpenseScreen(
                uiState = AddEditExpenseUiState(
                    screenTitleResId = R.string.edit_expense,
                    isLoading = true
                ),
                onIntent = {},
                onBack = {},
                modifier = Modifier
            )
        }
    }
}
