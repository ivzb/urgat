package com.ivzb.baselineprofile

import android.os.Build
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

private const val UI_TIMEOUT_MS = 10_000L
private const val SEED_TIMEOUT_MS = 60_000L

private const val LOADING = "loading"
private const val EMPTY_STATE = "empty_state"

private const val MENU = "Menu"
private const val SAMPLE_DATA = "Sample data"
private const val ADD_SAMPLE_DATA = "Add sample data"
private const val SAMPLE_DATA_ADDED = "Sample data was added."

private const val TAB_LIBRARY = "nav_library"
private const val TAB_FINANCE = "nav_finance"
private const val TAB_CAR = "nav_car"
private const val TAB_WELLBEING = "nav_wellbeing"

private const val PAGER_SWIPES = 3
private const val FLINGS_PER_DIRECTION = 2
private const val FLING_STEPS = 8
private const val PAGE_SWIPE_STEPS = 20

private const val FLING_TOP_FRACTION = 0.3f
private const val FLING_BOTTOM_FRACTION = 0.75f
private const val PAGE_SWIPE_START_FRACTION = 0.9f
private const val PAGE_SWIPE_END_FRACTION = 0.1f

val targetAppId: String
    get() = InstrumentationRegistry.getArguments().getString("targetAppId")
        ?: throw IllegalStateException("targetAppId not passed as instrumentation runner arg")

fun MacrobenchmarkScope.grantNotificationPermission() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return
    }

    device.executeShellCommand("pm grant $targetAppId android.permission.POST_NOTIFICATIONS")
}

fun MacrobenchmarkScope.happyPathJourney() {
    launchAndAwaitLoaded()

    openTab(TAB_FINANCE)
    openTab(TAB_CAR)
    openTab(TAB_WELLBEING)
}

fun MacrobenchmarkScope.launchAndAwaitLoaded() {
    startActivityAndWait()

    awaitTab(TAB_LIBRARY)
    awaitLoaded()
}

/**
 * Adds the app's sample data through the "Sample data" drawer screen when the database is empty, so that lists, pages
 * and charts have content to render. Requires a build with `BuildConfig.SAMPLE_DATA_ENABLED`
 * (`nonMinifiedRelease` / `benchmarkRelease`). Must be called while the Library tab is shown.
 */
fun MacrobenchmarkScope.seedSampleDataIfEmpty() {
    if (!device.hasObject(By.res(EMPTY_STATE))) {
        return
    }

    awaitObject(By.desc(MENU)).click()
    awaitObject(By.text(SAMPLE_DATA)).click()
    awaitObject(By.text(ADD_SAMPLE_DATA)).click()

    if (!device.wait(Until.hasObject(By.text(SAMPLE_DATA_ADDED)), SEED_TIMEOUT_MS)) {
        throw AssertionError("Sample data not added after ${SEED_TIMEOUT_MS}ms")
    }

    device.pressBack()
    awaitTab(TAB_LIBRARY)
    awaitLoaded()

    if (!device.wait(Until.gone(By.res(EMPTY_STATE)), UI_TIMEOUT_MS)) {
        throw AssertionError("Library still empty after adding sample data")
    }
}

private fun MacrobenchmarkScope.awaitObject(selector: BySelector): UiObject2 =
    device.wait(Until.findObject(selector), UI_TIMEOUT_MS)
        ?: throw AssertionError("$selector not found after ${UI_TIMEOUT_MS}ms")

fun MacrobenchmarkScope.scrollThroughTabsJourney() {
    listOf(TAB_LIBRARY, TAB_FINANCE, TAB_CAR, TAB_WELLBEING).forEach { tab ->
        openTab(tab)
        scrollCurrentPage()

        repeat(PAGER_SWIPES) {
            swipeToNextPage()
            scrollCurrentPage()
        }
    }
}

private fun MacrobenchmarkScope.scrollCurrentPage() {
    val x = device.displayWidth / 2
    val top = (device.displayHeight * FLING_TOP_FRACTION).toInt()
    val bottom = (device.displayHeight * FLING_BOTTOM_FRACTION).toInt()

    repeat(FLINGS_PER_DIRECTION) {
        device.swipe(x, bottom, x, top, FLING_STEPS)
        device.waitForIdle()
    }

    repeat(FLINGS_PER_DIRECTION) {
        device.swipe(x, top, x, bottom, FLING_STEPS)
        device.waitForIdle()
    }
}

private fun MacrobenchmarkScope.swipeToNextPage() {
    val y = device.displayHeight / 2
    val startX = (device.displayWidth * PAGE_SWIPE_START_FRACTION).toInt()
    val endX = (device.displayWidth * PAGE_SWIPE_END_FRACTION).toInt()

    device.swipe(startX, y, endX, y, PAGE_SWIPE_STEPS)
    device.waitForIdle()
    awaitLoaded()
}

private fun MacrobenchmarkScope.openTab(tab: String) {
    awaitTab(tab).click()

    if (!device.wait(Until.hasObject(By.res(tab).selected(true)), UI_TIMEOUT_MS)) {
        throw AssertionError("Navigation item \"$tab\" not selected after ${UI_TIMEOUT_MS}ms")
    }

    awaitLoaded()
}

private fun MacrobenchmarkScope.awaitTab(tab: String): UiObject2 =
    device.wait(Until.findObject(By.res(tab)), UI_TIMEOUT_MS)
        ?: throw AssertionError("Navigation item \"$tab\" not found after ${UI_TIMEOUT_MS}ms")

private fun MacrobenchmarkScope.awaitLoaded() {
    if (!device.wait(Until.gone(By.res(LOADING)), UI_TIMEOUT_MS)) {
        throw AssertionError("Screen still loading after ${UI_TIMEOUT_MS}ms")
    }
}
