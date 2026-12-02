package com.kynv1.supercar.domain.trip

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/** Demo scenarios the simulator can play; a real backend has no equivalent. */
enum class SimulationScenario {
    SINGLE_STOP,
    MULTI_STOP_ABC,

    /** Keeps searching until the user cancels from the waiting screen. */
    USER_CANCEL,
    DRIVER_CANCEL_REQUEUE,
    DRIVER_CANCEL_REBOOK,
    BOOKING_FAILED,
    BOOKING_TOO_CLOSE,
    PAYMENT_AND_PRICE_NOTICES,
}

data class BookingRequest(
    val partner: Partner,
    val vehicleType: VehicleType,
    val scenario: SimulationScenario,
)

interface TripRepository {
    /** The trip currently being followed by the owner, or null before the first booking. */
    val activeTrip: StateFlow<TripState?>

    /** Every event that was applied (stale/ignored ones are not emitted). */
    val events: SharedFlow<TripEvent>

    /** Creates the trip and returns its id. */
    suspend fun book(request: BookingRequest): String

    suspend fun cancel(tripId: String)

    /** Latest known state for a share link, or null when the link is unknown. */
    fun snapshotByShareToken(token: String): TripState?
}
