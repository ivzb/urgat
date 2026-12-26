package com.ivzb.urgat.di

import com.ivzb.urgat.domain.marketPrice.DefaultGetPriceHistoryUseCase
import com.ivzb.urgat.domain.marketPrice.DefaultObservePriceHistoryRangeUseCase
import com.ivzb.urgat.domain.marketPrice.DefaultUpdatePriceHistoryRangeUseCase
import com.ivzb.urgat.domain.marketPrice.GetPriceHistoryUseCase
import com.ivzb.urgat.domain.marketPrice.ObservePriceHistoryRangeUseCase
import com.ivzb.urgat.domain.marketPrice.UpdatePriceHistoryRangeUseCase
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
interface MarketPriceUseCaseModule {

    @Singleton
    @Binds
    fun bindsGetPriceHistoryUseCase(useCase: DefaultGetPriceHistoryUseCase): GetPriceHistoryUseCase

    @Singleton
    @Binds
    fun bindsObservePriceHistoryRangeUseCase(useCase: DefaultObservePriceHistoryRangeUseCase): ObservePriceHistoryRangeUseCase

    @Singleton
    @Binds
    fun bindsUpdatePriceHistoryRangeUseCase(useCase: DefaultUpdatePriceHistoryRangeUseCase): UpdatePriceHistoryRangeUseCase

}
