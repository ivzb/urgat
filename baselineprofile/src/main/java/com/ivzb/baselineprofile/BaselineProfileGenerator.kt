package com.ivzb.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() {
        rule.collect(
            packageName = targetAppId,
            includeInStartupProfile = true
        ) {
            pressHome()
            grantNotificationPermission()
            happyPathJourney()
        }
    }

    /**
     * Covers scrolling and paging through every tab with sample data, so list items, pages and charts are AOT-compiled.
     * Not part of the startup profile, to keep startup dex layout focused on startup code.
     */
    @Test
    fun generateScrollThroughTabs() {
        rule.collect(
            packageName = targetAppId,
            includeInStartupProfile = false
        ) {
            pressHome()
            grantNotificationPermission()
            launchAndAwaitLoaded()
            seedSampleDataIfEmpty()
            scrollThroughTabsJourney()
        }
    }
}
