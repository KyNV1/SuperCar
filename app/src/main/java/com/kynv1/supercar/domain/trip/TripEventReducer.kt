package com.kynv1.supercar.domain.trip

/**
 * Pure state transition. The single entry point for every trip update, so swapping the simulator
 * for FCM later only changes who calls it.
 *
 * Returns the same instance when the event is ignored (stale version, other trip, finished trip,
 * or an event that makes no sense in the current status).
 */
fun reduce(state: TripState, event: TripEvent): TripState {
    if (event.tripId != state.trip.id) return state
    if (event.version <= state.version) return state
    if (state.status.isTerminal) return state

    val status = state.status
    val trip = state.trip
    val next: TripState = when (event) {
        is TripEvent.DriverAssigned -> state.copy(
            trip = trip.copy(shareToken = trip.shareToken ?: event.shareToken),
            status = TripStatus.DriverArriving(event.driver, progress = 0f),
        )

        is TripEvent.DriverProgress -> when (status) {
            is TripStatus.DriverArriving ->
                state.copy(status = status.copy(progress = event.progress), vehiclePosition = event.position)

            is TripStatus.InTrip ->
                state.copy(status = status.copy(progress = event.progress), vehiclePosition = event.position)

            else -> return state
        }

        is TripEvent.DriverArrived -> {
            val driver = status.driverOrNull() ?: return state
            state.copy(status = TripStatus.DriverArrived(driver), vehiclePosition = trip.pickup.position)
        }

        is TripEvent.TripStarted -> {
            val driver = status.driverOrNull() ?: return state
            state.copy(status = TripStatus.InTrip(driver, currentStopIndex = 0, progress = 0f))
        }

        is TripEvent.StopReached -> {
            if (status !is TripStatus.InTrip) return state
            val nextIndex = event.stopIndex + 1
            if (nextIndex >= trip.dropoffs.size) return state
            state.copy(status = status.copy(currentStopIndex = nextIndex, progress = 0f))
        }

        is TripEvent.TripCompleted ->
            state.copy(status = TripStatus.Completed, vehiclePosition = trip.dropoffs.last().position)

        is TripEvent.UserCancelled ->
            state.copy(status = TripStatus.Cancelled(CancelSource.USER))

        is TripEvent.DriverCancelledRequeue ->
            state.copy(status = TripStatus.SearchingDriver, vehiclePosition = null)

        is TripEvent.DriverCancelledRebook ->
            state.copy(status = TripStatus.Cancelled(CancelSource.DRIVER_REBOOK))

        is TripEvent.BookingFailed, is TripEvent.TooClose ->
            state.copy(status = TripStatus.BookingFailed)

        is TripEvent.PaymentFailed, is TripEvent.PriceChanged -> state.copy()
    }
    return next.copy(version = event.version)
}
