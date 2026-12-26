package com.ivzb.urgat.navigation

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.ui.NavDisplay
import com.ivzb.urgat.R
import com.ivzb.urgat.ui.inAppUpdate.InAppUpdateSnackbarHost
import com.ivzb.urgat.ui.inAppUpdate.InAppUpdateViewModel
import com.ivzb.urgat.ui.library.LibraryRoute
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

private const val DOUBLE_BACK_TO_EXIT_TIMEOUT_MILLIS = 2_000L

@Composable
fun UrgatNavGraph(
    modifier: Modifier = Modifier,
    deepLinks: Flow<DeepLink> = emptyFlow(),
) {
    val navigationState = rememberNavigationState(
        startRoute = LibraryRoute,
        topLevelRoutes = BOTTOM_NAVIGATION_SCREENS.map { it.route }.toSet()
    )
    val navigator = remember { UrgatNavigator(navigationState) }
    val navActions = remember(navigator) { UrgatNavActions(navigator) }
    val entryProvider = remember(navigator, navActions) {
        urgatEntryProvider(navigator, navActions)
    }

    LaunchedEffect(deepLinks, navActions) {
        deepLinks.collect(navActions::navigateToDeepLink)
    }

    val inAppUpdateViewModel: InAppUpdateViewModel = hiltViewModel()

    Box(modifier = modifier.fillMaxSize()) {
        NavDisplay(
            onBack = { navigator.goBack() },
            entries = navigationState.toEntries(entryProvider),
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            popTransitionSpec = { fadeIn() togetherWith fadeOut() },
            predictivePopTransitionSpec = { fadeIn() togetherWith fadeOut() },
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )

        InAppUpdateSnackbarHost(
            viewModel = inAppUpdateViewModel,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
        )
    }

    DoubleBackToExitApp(navigationState, navigator)
}

@Composable
private fun DoubleBackToExitApp(
    navigationState: NavigationState,
    navigator: Navigator,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    var backPressedOnce by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    BackHandler {
        if (!navigationState.isRoot) {
            navigator.goBack()
            return@BackHandler
        }

        if (backPressedOnce) {
            (context as? Activity)?.finish()
            return@BackHandler
        }

        backPressedOnce = true
        Toast.makeText(context, resources.getString(R.string.press_back_once_more_to_exit), Toast.LENGTH_SHORT).show()

        scope.launch {
            delay(DOUBLE_BACK_TO_EXIT_TIMEOUT_MILLIS)
            backPressedOnce = false
        }
    }
}
