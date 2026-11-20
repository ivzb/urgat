package com.ivzb.urgat.ui.car

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ivzb.urgat.R
import com.ivzb.urgat.data.carMaintenance.CarMaintenance
import com.ivzb.urgat.data.fuelConsumption.FuelConsumption
import com.ivzb.urgat.data.source.sample.SampleData
import com.ivzb.urgat.navigation.FakeNavigator
import com.ivzb.urgat.navigation.Navigator
import com.ivzb.urgat.ui.carMaintenance.CarMaintenanceFilteringUiInfo
import com.ivzb.urgat.ui.carMaintenance.CarMaintenanceItem
import com.ivzb.urgat.ui.carMaintenance.CarMaintenanceUiState
import com.ivzb.urgat.ui.components.AllDevicesPreview
import com.ivzb.urgat.ui.components.EmptyState
import com.ivzb.urgat.ui.components.FilterMenu
import com.ivzb.urgat.ui.components.ItemHeaderSmall
import com.ivzb.urgat.ui.components.ItemHeaderWithMore
import com.ivzb.urgat.ui.components.MoreMenu
import com.ivzb.urgat.ui.components.Page
import com.ivzb.urgat.ui.components.SortMenu
import com.ivzb.urgat.ui.components.screens.NavigationPagerScreen
import com.ivzb.urgat.ui.components.uiState.UiState
import com.ivzb.urgat.ui.fuelConsumption.FuelConsumptionFilteringUiInfo
import com.ivzb.urgat.ui.fuelConsumption.FuelConsumptionUiState
import com.ivzb.urgat.ui.theme.UrgatTheme
import com.ivzb.urgat.util.paddingIf

@Composable
fun CarScreen(
    viewModel: CarViewModel,

    onAddFuelConsumption: () -> Unit,
    onMoreFuelConsumption: () -> Unit,
    onFuelConsumptionClick: (FuelConsumption) -> Unit,

    onAddCarMaintenance: () -> Unit,
    onMoreCarMaintenance: () -> Unit,
    onCarMaintenanceClick: (CarMaintenance) -> Unit,

    navigator: Navigator,
    modifier: Modifier = Modifier,
) {

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    CarScreen(
        uiState = uiState,
        onIntent = viewModel::onIntent,

        onMoreFuelConsumption = onMoreFuelConsumption,
        onFuelConsumptionClick = onFuelConsumptionClick,

        onMoreCarMaintenance = onMoreCarMaintenance,
        onCarMaintenanceClick = onCarMaintenanceClick,

        navigator = navigator,
        modifier = modifier
    )

    LaunchedEffect(uiState.uiEvent) {
        uiState.uiEvent?.let { event ->
            when (event) {
                is CarUiEvent.AddFuelConsumption -> onAddFuelConsumption()
                is CarUiEvent.AddCarMaintenance -> onAddCarMaintenance()
            }

            viewModel.onIntent(CarIntent.EventConsumed)
        }
    }
}

@VisibleForTesting
@Composable
fun CarScreen(
    uiState: CarUiState,
    onIntent: (CarIntent) -> Unit,

    onMoreFuelConsumption: () -> Unit,
    onFuelConsumptionClick: (FuelConsumption) -> Unit,

    onMoreCarMaintenance: () -> Unit,
    onCarMaintenanceClick: (CarMaintenance) -> Unit,

    navigator: Navigator,
    modifier: Modifier = Modifier,
) {

    var isSearchFocused by rememberSaveable { mutableStateOf(false) }

    NavigationPagerScreen(
        uiState = uiState,

        route = CarRoute,
        searchQuery = uiState.filteringUiInfo.searchQuery,
        onSearchQueryChanged = { query -> onIntent(CarIntent.SearchQueryChanged(query)) },
        onFabActionClick = { page -> onIntent(CarIntent.FabActionClick(page)) },
        navigator = navigator,

        withSearch = { page -> uiState.withTopbarActions(page) },
        withFab = { _ -> !isSearchFocused },
        onSearchFocusChanged = { isSearchFocused = it },
        topAppBarActionsContent = { page ->
            CarTopAppBarActions(
                page = page,
                uiState = uiState,
                onIntent = onIntent,
            )
        },

        content = { page, listState, onListStateChanged ->
            CarPageContent(
                page = page,
                uiState = uiState,
                onIntent = onIntent,

                onMoreFuelConsumption = onMoreFuelConsumption,
                onFuelConsumptionClick = onFuelConsumptionClick,

                onMoreCarMaintenance = onMoreCarMaintenance,
                onCarMaintenanceClick = onCarMaintenanceClick,

                listState = listState,
                onListStateChanged = onListStateChanged,
            )
        },

        modifier = modifier
    )
}

@Composable
private fun CarTopAppBarActions(
    page: Page,
    uiState: CarUiState,
    onIntent: (CarIntent) -> Unit,
) {
    if (uiState.withTopbarActions(page)) {
        when (page) {
            CarPage.FuelConsumption -> {
                FuelConsumptionTopAppBarActions(
                    uiState = uiState,
                    onIntent = onIntent,
                )
            }

            CarPage.Maintenance -> {
                CarMaintenanceTopAppBarActions(
                    uiState = uiState,
                    onIntent = onIntent,
                )
            }
        }

        MoreMenu(
            listOfNotNull(
                (R.string.reset_filters to { onIntent(CarIntent.ResetFilters) }).takeIf { uiState.hasAppliedFilters },
            )
        )
    }
}

@Composable
private fun FuelConsumptionTopAppBarActions(
    uiState: CarUiState,
    onIntent: (CarIntent) -> Unit,
) {
    FilterMenu(
        items = uiState.fuelConsumptionUiState.filteringUiInfo.filterMenuItems,
        showBadge = uiState.fuelConsumptionUiState.filteringUiInfo.showFilterBadge,
        onFilter = { onIntent(CarIntent.SetFuelConsumptionFiltering(it)) },
    )

    FilterMenu(
        items = uiState.fuelConsumptionUiState.filteringUiInfo.carFilterMenuItems,
        showBadge = uiState.fuelConsumptionUiState.filteringUiInfo.showCarFilterBadge,
        onFilter = { onIntent(CarIntent.SetFuelConsumptionCarFiltering(it)) },
        iconResId = R.drawable.ic_filter_car,
        contentDescriptionResId = R.string.menu_filter_car,
    )

    SortMenu(
        items = uiState.fuelConsumptionUiState.filteringUiInfo.sortMenuItems,
        showBadge = uiState.fuelConsumptionUiState.filteringUiInfo.showSortBadge,
        onFilter = { onIntent(CarIntent.SetFuelConsumptionSorting(it)) },
    )
}

@Composable
private fun CarMaintenanceTopAppBarActions(
    uiState: CarUiState,
    onIntent: (CarIntent) -> Unit,
) {
    FilterMenu(
        items = uiState.carMaintenanceUiState.filteringUiInfo.filterMenuItems,
        showBadge = uiState.carMaintenanceUiState.filteringUiInfo.showFilterBadge,
        onFilter = { onIntent(CarIntent.SetCarMaintenanceFiltering(it)) },
    )

    SortMenu(
        items = uiState.carMaintenanceUiState.filteringUiInfo.sortMenuItems,
        showBadge = uiState.carMaintenanceUiState.filteringUiInfo.showSortBadge,
        onFilter = { onIntent(CarIntent.SetCarMaintenanceSorting(it)) },
    )
}

@Composable
private fun CarPageContent(
    page: Page,
    uiState: CarUiState,
    onIntent: (CarIntent) -> Unit,

    onMoreFuelConsumption: () -> Unit,
    onFuelConsumptionClick: (FuelConsumption) -> Unit,

    onMoreCarMaintenance: () -> Unit,
    onCarMaintenanceClick: (CarMaintenance) -> Unit,

    listState: LazyListState,
    onListStateChanged: (LazyListState) -> Unit,
) {
    when (page) {
        CarPage.FuelConsumption -> FuelConsumptionPage(
            uiState = uiState.fuelConsumptionUiState,

            onMoreFuelConsumption = onMoreFuelConsumption,
            onAddFuelConsumption = { onIntent(CarIntent.FabActionClick(page)) },
            onFuelConsumptionClick = onFuelConsumptionClick,
            onResetFilters = { onIntent(CarIntent.ResetFilters) },

            listState = listState,
            onListStateChanged = onListStateChanged,
        )

        CarPage.Maintenance -> CarMaintenancePage(
            uiState = uiState.carMaintenanceUiState,

            onMoreCarMaintenance = onMoreCarMaintenance,
            onAddCarMaintenance = { onIntent(CarIntent.FabActionClick(page)) },
            onCarMaintenanceClick = onCarMaintenanceClick,
            onResetFilters = { onIntent(CarIntent.ResetFilters) },

            listState = listState,
            onListStateChanged = onListStateChanged,
        )
    }
}

@Composable
private fun CarPage(
    uiState: UiState,
    onEmptyStateButtonClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    when {
        uiState.isEmpty -> {
            EmptyState(uiState.filteringUiInfo, onEmptyStateButtonClick)
        }

        else -> {
            content()
        }
    }
}

@Composable
private fun FuelConsumptionPage(
    uiState: FuelConsumptionUiState,

    onMoreFuelConsumption: () -> Unit,
    onAddFuelConsumption: () -> Unit,
    onFuelConsumptionClick: (FuelConsumption) -> Unit,
    onResetFilters: () -> Unit,

    listState: LazyListState,
    onListStateChanged: (LazyListState) -> Unit,
) {

    CarPage(
        uiState = uiState,
        onEmptyStateButtonClick = if (uiState.filteringUiInfo.hasAppliedFilters) onResetFilters else onAddFuelConsumption,

        content = {
            com.ivzb.urgat.ui.fuelConsumption.TransactionsPage(
                fuelConsumption = uiState.fuelConsumption,
                onFuelConsumptionClick = onFuelConsumptionClick,

                header = {
                    ItemHeaderWithMore(
                        title = stringResource(uiState.filteringUiInfo.currentFilteringLabel),
                        onMoreClick = onMoreFuelConsumption,
                    )
                },

                listState = listState,
                onListStateChanged = onListStateChanged,
            )
        }
    )
}

@Composable
private fun CarMaintenancePage(
    uiState: CarMaintenanceUiState,

    onMoreCarMaintenance: () -> Unit,
    onAddCarMaintenance: () -> Unit,
    onCarMaintenanceClick: (CarMaintenance) -> Unit,
    onResetFilters: () -> Unit,

    listState: LazyListState,
    onListStateChanged: (LazyListState) -> Unit,
) {

    CarPage(
        uiState = uiState,
        onEmptyStateButtonClick = if (uiState.filteringUiInfo.hasAppliedFilters) onResetFilters else onAddCarMaintenance,

        content = {
            LaunchedEffect(Unit) {
                onListStateChanged(listState)
            }

            LazyColumn(
                contentPadding = PaddingValues(
                    horizontal = dimensionResource(R.dimen.content_padding_horizontal),
                    vertical = dimensionResource(R.dimen.content_padding_vertical),
                ),
                state = listState,
                modifier = Modifier
                    .fillMaxSize(),
            ) {

                item {
                    ItemHeaderWithMore(
                        title = stringResource(uiState.filteringUiInfo.currentFilteringLabel),
                        onMoreClick = onMoreCarMaintenance,
                    )
                }

                carMaintenanceGroupItems(
                    uiState = uiState,
                    onCarMaintenanceClick = onCarMaintenanceClick,
                )
            }
        }
    )
}

private fun LazyListScope.carMaintenanceGroupItems(
    uiState: CarMaintenanceUiState,
    onCarMaintenanceClick: (CarMaintenance) -> Unit,
) {
    uiState.carMaintenance.forEachIndexed { index, (group, _, items) ->
        item {
            ItemHeaderSmall(
                text = group,
                total = AnnotatedString(""),
                modifier = Modifier
                    .paddingIf(index == 0, bottom = dimensionResource(R.dimen.vertical_margin))
                    .paddingIf(index > 0, vertical = dimensionResource(R.dimen.vertical_margin))
            )
        }

        items(
            items = items,
            key = { it.id },
        ) { carMaintenance ->

            CarMaintenanceItem(
                carMaintenance = carMaintenance,
                onCarMaintenanceClick = onCarMaintenanceClick,
            )
        }
    }
}

@AllDevicesPreview
@Composable
private fun CarScreenPreview() {
    UrgatTheme {
        CarScreen(
            uiState = CarUiState(
                fuelConsumptionUiState = FuelConsumptionUiState(
                    fuelConsumption = SampleData.SAMPLE_FUEL_CONSUMPTION_GROUPED,
                    filteringUiInfo = FuelConsumptionFilteringUiInfo(),
                ),
                carMaintenanceUiState = CarMaintenanceUiState(
                    carMaintenance = SampleData.SAMPLE_CAR_MAINTENANCE_GROUPED,
                    filteringUiInfo = CarMaintenanceFilteringUiInfo(),
                ),
                isLoading = false,
                hasError = false,
                filteringUiInfo = CarFilteringUiInfo(),
            ),
            onIntent = {},
            onMoreFuelConsumption = {},
            onFuelConsumptionClick = {},
            onMoreCarMaintenance = {},
            onCarMaintenanceClick = {},
            navigator = FakeNavigator(),
            modifier = Modifier
        )
    }
}

@AllDevicesPreview
@Composable
private fun CarScreenEmptyPreview() {
    UrgatTheme {
        CarScreen(
            uiState = CarUiState(
                fuelConsumptionUiState = FuelConsumptionUiState(
                    fuelConsumption = listOf(),
                    filteringUiInfo = FuelConsumptionFilteringUiInfo(),
                ),
                carMaintenanceUiState = CarMaintenanceUiState(),
                isLoading = false,
                hasError = false,
                filteringUiInfo = CarFilteringUiInfo(),
            ),
            onIntent = {},
            onMoreFuelConsumption = {},
            onFuelConsumptionClick = {},
            onMoreCarMaintenance = {},
            onCarMaintenanceClick = {},
            navigator = FakeNavigator(),
            modifier = Modifier
        )
    }
}

@AllDevicesPreview
@Composable
private fun CarScreenLoadingPreview() {
    UrgatTheme {
        CarScreen(
            uiState = CarUiState(
                fuelConsumptionUiState = FuelConsumptionUiState(
                    fuelConsumption = listOf(),
                    filteringUiInfo = FuelConsumptionFilteringUiInfo(),
                ),
                carMaintenanceUiState = CarMaintenanceUiState(),
                isLoading = true,
                hasError = false,
                filteringUiInfo = CarFilteringUiInfo(),
            ),
            onIntent = {},
            onMoreFuelConsumption = {},
            onFuelConsumptionClick = {},
            onMoreCarMaintenance = {},
            onCarMaintenanceClick = {},
            navigator = FakeNavigator(),
            modifier = Modifier
        )
    }
}

@AllDevicesPreview
@Composable
private fun CarScreenErrorPreview() {
    UrgatTheme {
        CarScreen(
            uiState = CarUiState(
                fuelConsumptionUiState = FuelConsumptionUiState(
                    fuelConsumption = listOf(),
                    filteringUiInfo = FuelConsumptionFilteringUiInfo(),
                ),
                carMaintenanceUiState = CarMaintenanceUiState(),
                isLoading = false,
                hasError = true,
                filteringUiInfo = CarFilteringUiInfo(),
            ),
            onIntent = {},
            onMoreFuelConsumption = {},
            onFuelConsumptionClick = {},
            onMoreCarMaintenance = {},
            onCarMaintenanceClick = {},
            navigator = FakeNavigator(),
            modifier = Modifier
        )
    }
}
