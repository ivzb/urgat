package com.ivzb.urgat.data.marketPrice

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ivzb.urgat.data.marketPrice.PriceHistoryRangeRepository.Companion.DEFAULT_RANGE
import com.ivzb.urgat.util.dataStoreEnumFlow
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class DefaultPriceHistoryRangeRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : PriceHistoryRangeRepository {

    override val rangeFlow: Flow<PriceHistoryRange> = dataStoreEnumFlow(dataStore, PRICE_HISTORY_RANGE, DEFAULT_RANGE)

    override suspend fun updateRange(range: PriceHistoryRange) {
        dataStore.edit { preferences ->
            preferences[PRICE_HISTORY_RANGE] = range.name
        }
    }

    companion object {

        private val PRICE_HISTORY_RANGE = stringPreferencesKey("price_history_range")

    }

}
