package com.ivzb.urgat.sample

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ivzb.urgat.di.ApplicationScope
import com.ivzb.urgat.domain.sample.SampleUseCase
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Adds the sample data, so the :baselineprofile generator and benchmarks have content to render.
 * Only part of the build types created by the baselineprofile plugin, not of the production release build:
 *
 * `adb shell am broadcast -n com.ivzb.urgat/com.ivzb.urgat.sample.SeedSampleDataReceiver`
 *
 * prints `Broadcast completed: result=-1` (`Activity.RESULT_OK`) once the data is added.
 */
@AndroidEntryPoint
class SeedSampleDataReceiver : BroadcastReceiver() {

    @Inject
    lateinit var sampleUseCase: SampleUseCase

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()

        applicationScope.launch {
            try {
                sampleUseCase()
                pendingResult.resultCode = Activity.RESULT_OK
            } finally {
                pendingResult.finish()
            }
        }
    }

}
