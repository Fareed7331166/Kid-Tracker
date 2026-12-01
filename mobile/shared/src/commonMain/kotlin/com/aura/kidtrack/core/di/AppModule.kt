package com.aura.kidtrack.core.di

import com.aura.kidtrack.data.repository.FirebaseAuthRepository
import com.aura.kidtrack.data.repository.FirebaseDriverRepository
import com.aura.kidtrack.data.repository.FirebaseDriverTripRepository
import com.aura.kidtrack.data.repository.FirebaseParentRepository
import com.aura.kidtrack.data.repository.FirebaseTrackingRepository
import com.aura.kidtrack.domain.repository.AuthRepository
import com.aura.kidtrack.domain.repository.DriverRepository
import com.aura.kidtrack.domain.repository.DriverTripRepository
import com.aura.kidtrack.domain.repository.ParentRepository
import com.aura.kidtrack.domain.repository.TrackingRepository
import com.aura.kidtrack.feature.tracking.DriverTripController
import com.aura.kidtrack.feature.tracking.ParentTrackingController
import com.aura.kidtrack.feature.tracking.TripLocationPublisher
import org.koin.core.module.Module
import org.koin.dsl.module

/** Shared bindings. Platforms add LocationTracker and TripServiceLauncher (see platformModule). */
val sharedModule = module {
    single<AuthRepository> { FirebaseAuthRepository() }
    single<TrackingRepository> { FirebaseTrackingRepository() }
    single<DriverTripRepository> { FirebaseDriverTripRepository() }
    single<DriverRepository> { FirebaseDriverRepository() }
    single<ParentRepository> { FirebaseParentRepository() }
    single { TripLocationPublisher(get(), get(), get()) }
    single { ParentTrackingController(get()) }
    single { DriverTripController(get(), get(), get()) }
}

fun appModules(platform: Module): List<Module> = listOf(sharedModule, platform)
