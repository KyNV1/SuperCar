package com.kynv1.supercar.data.trip

import com.kynv1.supercar.domain.trip.BookingRequest
import com.kynv1.supercar.domain.trip.TripEvent
import com.kynv1.supercar.domain.trip.TripRepository
import com.kynv1.supercar.domain.trip.TripState
import com.kynv1.supercar.domain.trip.TripStatus
import com.kynv1.supercar.domain.trip.reduce
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Trip source backed by [TripSimulator]. Replace with an API/FCM-backed implementation later;
 * everything else only sees [TripRepository].
 */
class SimulatedTripRepository(
    scope: CoroutineScope,
    private val timing: SimulationTiming = SimulationTiming.Demo,
    private val newId: () -> String = { "trip-" + UUID.randomUUID() },
    private val newShareToken: () -> String = { UUID.randomUUID().toString().replace("-", "") },
) : TripRepository {

    private val _activeTrip = MutableStateFlow<TripState?>(null)
    override val activeTrip: StateFlow<TripState?> = _activeTrip.asStateFlow()

    private val _events = MutableSharedFlow<TripEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<TripEvent> = _events.asSharedFlow()

    private val versions = AtomicLong(0)
    private val simulator = TripSimulator(scope, timing.tickMillis)

    /** Share links stay resolvable after the trip finishes so the tracking screen can show MH-08 / MH-09. */
    private val stateByToken = ConcurrentHashMap<String, TripState>()

    override suspend fun book(request: BookingRequest): String {
        simulator.stop()
        val trip = SampleTrips.create(request, newId())
        val steps = Scenarios.build(
            scenario = request.scenario,
            trip = trip,
            driver = SampleTrips.driverFor(request.vehicleType),
            shareToken = newShareToken(),
            timing = timing,
        )
        versions.set(0)
        _activeTrip.value = TripState(trip, TripStatus.SearchingDriver, version = 0)
        simulator.start(trip, steps, nextVersion = versions::incrementAndGet, dispatch = ::dispatch)
        return trip.id
    }

    override suspend fun cancel(tripId: String) {
        val current = _activeTrip.value ?: return
        if (current.trip.id != tripId) return
        simulator.stop()
        dispatch(TripEvent.UserCancelled(tripId, versions.incrementAndGet()))
    }

    override fun snapshotByShareToken(token: String): TripState? = stateByToken[token]

    @Synchronized
    private fun dispatch(event: TripEvent) {
        val old = _activeTrip.value ?: return
        val new = reduce(old, event)
        if (new === old) return
        _activeTrip.value = new
        new.trip.shareToken?.let { stateByToken[it] = new }
        _events.tryEmit(event)
    }
}
