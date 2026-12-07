package com.frange.zigurat.di

import com.frange.zigurat.data.repository.AndroidEngineRepository
import com.frange.zigurat.platform.EngineAndroidController
import com.frange.zigurat.shared.domain.repository.EngineRepository
import org.koin.dsl.module

val androidModule = module {
    single { EngineAndroidController(get()) }
    single<EngineRepository> { AndroidEngineRepository(get()) }
}