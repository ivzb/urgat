package com.ivzb.urgat.ui.components.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivzb.urgat.navigation.Navigator
import com.ivzb.urgat.navigation.UrgatRootRoute
import com.ivzb.urgat.navigation.UrgatRoute
import com.ivzb.urgat.ui.components.Page
import com.ivzb.urgat.ui.components.uiState.PagerUiState
import com.ivzb.urgat.util.rememberLazyListStates
import kotlinx.coroutines.launch

typealias PagerContent = @Composable (
    page: Page,
    listState: LazyListState,
    onListStateChanged: (LazyListState) -> Unit,
) -> Unit

@Composable
fun NavigationPagerScreen(
    uiState: PagerUiState,

    route: UrgatRootRoute,
    searchQuery: String,
    onSearchQueryChanged: (String) -> Unit,
    onFabActionClick: (Page) -> Unit,
    navigator: Navigator,

    withSearch: (Page) -> Boolean,
    modifier: Modifier = Modifier,
    withFab: (Page) -> Boolean = { true },
    onSearchFocusChanged: ((Boolean) -> Unit)? = null,
    onPageOpened: ((Page) -> Unit)? = null,
    topAppBarActionsContent: (@Composable (Page) -> Unit)? = null,

    content: PagerContent,
) {
    val pagerState = rememberPagerState(initialPage = uiState.initialPage) { uiState.pages.size }
    val listStates = rememberLazyListStates(uiState.pages.size)
    val currentListState by remember(uiState.pages.size) {
        derivedStateOf { listStates[pagerState.currentPage] }
    }
    val page = uiState.pages[pagerState.currentPage]
    val targetPage = uiState.pages[pagerState.targetPage]

    LaunchedEffect(targetPage) {
        onPageOpened?.invoke(targetPage)
    }

    NavigationScreen(
        uiState = uiState,

        route = route,
        searchQuery = searchQuery,
        onSearchQueryChanged = onSearchQueryChanged,
        onFabActionClick = { onFabActionClick(page) },
        navigator = navigator,

        withSearch = withSearch(page),
        withFab = withFab(page),
        topAppBarActionsContent = { topAppBarActionsContent?.invoke(page) },
        listState = currentListState,
        onSearchFocusChanged = onSearchFocusChanged,

        content = {
            PagerContent(
                pages = uiState.pages,
                pagerState = pagerState,
                listStates = listStates,
                content = content,
            )
        },

        modifier = modifier
    )
}

@Composable
fun PagerScreen(
    uiState: PagerUiState,

    route: UrgatRoute,
    searchQuery: String,
    onSearchQueryChanged: (String) -> Unit,
    onBack: () -> Unit,

    modifier: Modifier = Modifier,
    withSearch: Boolean = true,
    topAppBarActionsContent: (@Composable () -> Unit)? = null,

    content: PagerContent,
) {
    val pagerState = rememberPagerState(initialPage = uiState.initialPage) { uiState.pages.size }
    val listStates = rememberLazyListStates(uiState.pages.size)
    val currentListState by remember(uiState.pages.size) {
        derivedStateOf { listStates[pagerState.currentPage] }
    }

    ListDetailScreen(
        uiState = uiState,

        route = route,
        searchQuery = searchQuery,
        onSearchQueryChanged = onSearchQueryChanged,
        onBack = onBack,

        withSearch = withSearch,
        topAppBarActionsContent = topAppBarActionsContent,
        listState = currentListState,

        content = {
            PagerContent(
                pages = uiState.pages,
                pagerState = pagerState,
                listStates = listStates,
                content = content,
            )
        },

        modifier = modifier,
    )
}

@Composable
fun PagerContent(
    pages: List<Page>,
    pagerState: PagerState,
    listStates: List<LazyListState>,
    modifier: Modifier = Modifier,
    onListStateChanged: ((LazyListState) -> Unit)? = null,
    content: PagerContent,
) {
    val scope = rememberCoroutineScope()
    val isHorizontalScrollEnabled by remember(pages.size) {
        derivedStateOf { pages[pagerState.currentPage].isHorizontalScrollEnabled }
    }

    Column(
        modifier = modifier,
    ) {
        PrimaryScrollableTabRow(
            selectedTabIndex = pagerState.currentPage,
            edgePadding = 0.dp
        ) {
            pages.forEachIndexed { index, page ->
                Tab(
                    text = {
                        Text(
                            text = stringResource(page.titleResId),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    selected = pagerState.currentPage == index,
                    onClick = {
                        scope.launch {
                            pagerState.animateScrollToPage(index)
                        }
                    },
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            userScrollEnabled = isHorizontalScrollEnabled,
            modifier = Modifier
                .fillMaxSize(),
        ) { pageIndex ->

            content(
                pages[pageIndex],
                listStates[pageIndex],
                onListStateChanged ?: {},
            )
        }
    }
}
