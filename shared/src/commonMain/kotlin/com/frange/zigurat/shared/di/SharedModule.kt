package com.frange.zigurat.shared.di

import com.frange.zigurat.shared.data.remote.EngineApiClient
import com.frange.zigurat.shared.data.remote.HttpClientFactory
import com.frange.zigurat.shared.data.repository.EngineRepositoryImpl
import com.frange.zigurat.shared.domain.repository.EngineRepository
import org.koin.dsl.module

val sharedModule = module {
    single { HttpClientFactory.create() }
    single { EngineApiClient(get()) }
    single<EngineRepository> { EngineRepositoryImpl(get()) }
}