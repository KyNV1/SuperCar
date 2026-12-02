package com.kynv1.supercar.domain.trip

/**
 * Everything a partner (or the simulator) can tell us about a trip.
 * A real backend delivers the same shape via FCM data messages.
 */
sealed interface TripEvent {
    val tripId: String
    val version: Long

    data class DriverAssigned(
        override val tripId: String,
        override val version: Long,
        val driver: Driver,
        val shareToken: String,
    ) : TripEvent

    /** Vehicle moved: [progress] is the fraction (0..1) of the current path. */
    data class DriverProgress(
        override val tripId: String,
        override val version: Long,
        val progress: Float,
        val position: LatLngValue,
    ) : TripEvent

    data class DriverArrived(override val tripId: String, override val version: Long) : TripEvent

    data class TripStarted(override val tripId: String, override val version: Long) : TripEvent

    /** Dropoff [stopIndex] was reached and the vehicle continues to the next one. */
    data class StopReached(
        override val tripId: String,
        override val version: Long,
        val stopIndex: Int,
    ) : TripEvent

    data class TripCompleted(override val tripId: String, override val version: Long) : TripEvent

    data class UserCancelled(override val tripId: String, override val version: Long) : TripEvent

    /** Driver cancelled; the system looks for another driver on its own. */
    data class DriverCancelledRequeue(override val tripId: String, override val version: Long) : TripEvent

    /** Driver cancelled; the customer must book again. */
    data class DriverCancelledRebook(override val tripId: String, override val version: Long) : TripEvent

    data class BookingFailed(override val tripId: String, override val version: Long) : TripEvent

    /** Pickup and dropoff are too close for the partner to create the trip. */
    data class TooClose(override val tripId: String, override val version: Long) : TripEvent

    /** Notice only: the trip status does not change. */
    data class PaymentFailed(override val tripId: String, override val version: Long) : TripEvent

    /** Notice only: the trip status does not change. */
    data class PriceChanged(override val tripId: String, override val version: Long) : TripEvent
}
