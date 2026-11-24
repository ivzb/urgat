package com.ivzb.baselineprofile

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Measures UI-thread jank while scrolling and paging through every bottom navigation tab.
 * Each iteration records a Perfetto trace that can be opened in https://ui.perfetto.dev.
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class FrameTimingBenchmarks {

    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun scrollThroughTabs() {
        rule.measureRepeated(
            packageName = targetAppId,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.DEFAULT,
            iterations = 5,
            setupBlock = {
                pressHome()
                grantNotificationPermission()
                launchAndAwaitLoaded()
                seedSampleDataIfEmpty()
            },
            measureBlock = {
                scrollThroughTabsJourney()
            }
        )
    }
}
