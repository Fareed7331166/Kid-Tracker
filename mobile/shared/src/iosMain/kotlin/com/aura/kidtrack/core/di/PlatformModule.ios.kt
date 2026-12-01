package com.aura.kidtrack.core.di

import com.aura.kidtrack.domain.tracking.LocationTracker
import com.aura.kidtrack.feature.tracking.TripServiceLauncher
import com.aura.kidtrack.platform.IosLocationTracker
import com.aura.kidtrack.platform.IosTripServiceLauncher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.context.startKoin
import org.koin.dsl.module

/** Call from Swift after AppSetup.configure(): PlatformModule_iosKt.doInitKoinIos(useEmulators: false) */
fun initKoinIos(useEmulators: Boolean = false) {
    if (useEmulators) com.aura.kidtrack.core.firebase.FirebaseEmulators.connect("127.0.0.1")
    startKoin {
        modules(appModules(module {
            single<LocationTracker> { IosLocationTracker() }
            single<TripServiceLauncher> { IosTripServiceLauncher(get(), CoroutineScope(SupervisorJob() + Dispatchers.Main)) }
        }))
    }
}
