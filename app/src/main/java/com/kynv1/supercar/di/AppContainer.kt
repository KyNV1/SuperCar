package com.kynv1.supercar.di

import android.content.Context
import com.kynv1.supercar.data.trip.SimulatedTripRepository
import com.kynv1.supercar.domain.trip.TripRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency container. Later phases add lazy singletons here
 * (notifier, share launcher) instead of pulling in a DI framework.
 */
class AppContainer(val appContext: Context) {

    /** Lives as long as the process; used by the simulator. */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val tripRepository: TripRepository by lazy { SimulatedTripRepository(appScope) }
}
