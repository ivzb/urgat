package com.ivzb.urgat.ui.addEditSaving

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
import com.ivzb.urgat.ui.components.AllDevicesPreview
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
import com.ivzb.urgat.util.format
import com.ivzb.urgat.util.formatCurrency
import com.ivzb.urgat.util.toLocalDate
import kotlinx.coroutines.launch

private enum class FieldId {
    Name,
    Amount,
    Currency,
    Date,
}

@Composable
fun AddEditSavingScreen(
    viewModel: AddEditSavingViewModel,

    onBack: () -> Unit,

    modifier: Modifier = Modifier,
) {

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AddEditSavingScreen(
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
fun AddEditSavingScreen(
    uiState: AddEditSavingUiState,
    onIntent: (AddEditSavingIntent) -> Unit,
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
            AddEditSavingTopAppBar(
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
                SavingPreviewContent(uiState = uiState)
            } else {
                AddEditSavingForm(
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
                onIntent(AddEditSavingIntent.UserMessageShown)
            }
        }
    }
}

@Composable
private fun AddEditSavingTopAppBar(
    uiState: AddEditSavingUiState,
    onIntent: (AddEditSavingIntent) -> Unit,
    onBack: () -> Unit,
) {
    TextTopAppBar(
        title = uiState.screenTitleResId,
        onBack = onBack,
        actionsContent = {
            PreviewModeToggleButton(
                previewMode = uiState.previewMode,
                onClick = { onIntent(AddEditSavingIntent.TogglePreviewMode) },
            )

            if (uiState.withDelete) {
                DeleteButton(onClick = { onIntent(AddEditSavingIntent.DeleteSaving) })
            }

            MoreMenu(
                listOfNotNull(
                    (R.string.duplicate to { onIntent(AddEditSavingIntent.DuplicateSaving) }).takeIf { uiState.withDuplicate },
                )
            )
        },
    )
}

@Composable
private fun ColumnScope.AddEditSavingForm(
    uiState: AddEditSavingUiState,
    onIntent: (AddEditSavingIntent) -> Unit,
    focusRequesters: List<FocusRequester>,
) {
    var nameTextFieldValue by remember { mutableStateOf(TextFieldValue(uiState.name)) }

    NameRow(
        nameTextFieldValue = nameTextFieldValue,
        onNameChange = {
            nameTextFieldValue = it
            onIntent(AddEditSavingIntent.UpdateName(it.text))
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

    DateRow(
        date = uiState.date,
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
        placeholder = { Text(text = stringResource(id = R.string.saving_hint)) },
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
    uiState: AddEditSavingUiState,
    onIntent: (AddEditSavingIntent) -> Unit,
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
                onIntent(AddEditSavingIntent.UpdateAmount(it))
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
                onIntent(AddEditSavingIntent.UpdateCurrency(it))
            },
            placeholder = { Text(stringResource(id = R.string.currency_hint)) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
            ),
            maxLines = 1,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequesters[FieldId.Currency.ordinal]),
        )
    }
}

@Composable
private fun DateRow(
    date: Long,
    onIntent: (AddEditSavingIntent) -> Unit,
    focusRequesters: List<FocusRequester>,
) {
    val focusManager = LocalFocusManager.current

    Row(
        modifier = Modifier
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.horizontal_margin))
    ) {

        DatePicker(
            timestamp = date,
            onTimestampSelected = {
                onIntent(AddEditSavingIntent.UpdateDate(it))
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
private fun SavingPreviewContent(
    uiState: AddEditSavingUiState,
) {
    PreviewField(label = R.string.name, value = uiState.name)
    PreviewField(
        label = R.string.amount_hint,
        value = "${uiState.amount} ${uiState.currency.formatCurrency()}".trim(),
    )
    PreviewField(label = R.string.date, value = uiState.date.toLocalDate().format())
}

@Composable
private fun SaveButton(
    onIntent: (AddEditSavingIntent) -> Unit,
) {
    Button(
        onClick = rememberDebouncedClick {
            onIntent(AddEditSavingIntent.SaveSaving)
        },
        modifier = Modifier
            .responsiveButtonWidth()
    ) {
        Text(stringResource(R.string.save))
    }
}

@AllDevicesPreview
@Composable
private fun AddSavingScreenPreview() {
    UrgatTheme {
        Surface {
            AddEditSavingScreen(
                uiState = AddEditSavingUiState(
                    screenTitleResId = R.string.add_saving,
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
private fun EditSavingContentPreview() {
    UrgatTheme {
        Surface {
            AddEditSavingScreen(
                uiState = AddEditSavingUiState(
                    screenTitleResId = R.string.edit_saving,
                    name = "Emergency fund",
                    amount = "500",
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
private fun PreviewSavingContentPreview() {
    UrgatTheme {
        Surface {
            AddEditSavingScreen(
                uiState = AddEditSavingUiState(
                    screenTitleResId = R.string.view_saving,
                    name = "Emergency fund",
                    amount = "500",
                    currency = "EUR",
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
private fun LoadingContentPreview() {
    UrgatTheme {
        Surface {
            AddEditSavingScreen(
                uiState = AddEditSavingUiState(
                    screenTitleResId = R.string.edit_saving,
                    isLoading = true,
                ),
                onIntent = {},
                onBack = {},
                modifier = Modifier
            )
        }
    }
}
