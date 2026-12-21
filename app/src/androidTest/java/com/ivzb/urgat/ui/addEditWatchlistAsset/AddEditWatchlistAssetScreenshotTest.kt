package com.ivzb.urgat.ui.addEditWatchlistAsset

import androidx.compose.ui.Modifier
import androidx.test.espresso.Espresso
import com.ivzb.urgat.R
import com.ivzb.urgat.annotations.Screenshot
import com.ivzb.urgat.data.watchlist.WatchlistAsset
import com.ivzb.urgat.ui.base.ScreenshotTest
import com.ivzb.urgat.ui.components.PreviewMode
import com.ivzb.urgat.ui.theme.UrgatTheme
import java.math.BigDecimal
import org.junit.Test

@Screenshot
class AddEditWatchlistAssetScreenshotTest: ScreenshotTest() {

    @Test
    fun screenshotTest_AddEditWatchlistAssetScreen_addWatchlistAsset() = screenshotTest(
        uiState = AddEditWatchlistAssetUiState(
            screenTitleResId = R.string.add_watchlist_asset,
        ),
    )

    @Test
    fun screenshotTest_AddEditWatchlistAssetScreen_editWatchlistAsset() = screenshotTest(
        uiState = AddEditWatchlistAssetUiState(
            screenTitleResId = R.string.edit_watchlist_asset,
            name = "GOOGL",
            focusIndex = -1,
        ),
    )

    @Test
    fun screenshotTest_AddEditWatchlistAssetScreen_previewWatchlistAsset() = screenshotTest(
        uiState = AddEditWatchlistAssetUiState(
            screenTitleResId = R.string.view_watchlist_asset,
            name = "GOOGL",
            withDelete = true,
            previewMode = PreviewMode.Enabled,
            asset = WatchlistAsset(
                id = "1",
                name = "GOOGL",
                description = "Alphabet Inc.",
                marketPrice = BigDecimal("172.40"),
                currency = "USD",
                previousClosePrice = BigDecimal("170.10"),
                pricePrecision = 2,
                isDeleted = false,
                createdAt = 0L,
                priceHistory = listOf(170.3, 171.2, 170.8, 171.9, 172.6, 172.4),
            ),
        ),
    )

    @Test
    fun screenshotTest_AddEditWatchlistAssetScreen_loading() = screenshotTest(
        uiState = AddEditWatchlistAssetUiState(
            screenTitleResId = R.string.edit_watchlist_asset,
            isLoading = true,
        ),
    )

    private fun screenshotTest(uiState: AddEditWatchlistAssetUiState) {
        composeTestRule.setContent {
            UrgatTheme {
                AddEditWatchlistAssetScreen(
                    uiState = uiState,
                    onIntent = {},
                    onBack = {},
                    modifier = Modifier,
                )
            }
        }

        Espresso.closeSoftKeyboard()

        screenshot()
    }

}
