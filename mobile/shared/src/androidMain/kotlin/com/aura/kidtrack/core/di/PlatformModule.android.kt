package com.aura.kidtrack.core.di

import android.content.Context
import com.aura.kidtrack.domain.tracking.LocationTracker
import com.aura.kidtrack.feature.tracking.TripServiceLauncher
import com.aura.kidtrack.platform.AndroidLocationTracker
import com.aura.kidtrack.platform.DriverLocationService
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

fun androidPlatformModule() = module {
    single<LocationTracker> { AndroidLocationTracker(androidContext()) }
    single<TripServiceLauncher> { DriverLocationService.launcher(androidContext()) }
}

/** Call from Application.onCreate(). Pass BuildConfig.DEBUG && <your flag> to use local emulators. */
fun initKoinAndroid(context: Context, useEmulators: Boolean = false) {
    if (useEmulators) com.aura.kidtrack.core.firebase.FirebaseEmulators.connect("10.0.2.2")
    startKoin {
        androidContext(context)
        modules(appModules(androidPlatformModule()))
    }
}
