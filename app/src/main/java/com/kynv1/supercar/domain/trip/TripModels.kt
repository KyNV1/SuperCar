package com.kynv1.supercar.domain.trip

import androidx.annotation.DrawableRes

data class LatLngValue(val lat: Double, val lng: Double)

enum class Partner { BE, GSM }

enum class VehicleType { BIKE, CAR }

data class Driver(
    val id: String,
    val name: String,
    val plate: String,
    val vehicleName: String,
    @DrawableRes val avatarRes: Int,
)

data class Stop(val name: String, val address: String, val position: LatLngValue)

/** The person who booked the trip (shown to the third party on the tracking screen). */
data class Booker(val name: String, val phone: String)

data class Trip(
    val id: String,
    val partner: Partner,
    val vehicleType: VehicleType,
    val pickup: Stop,
    val dropoffs: List<Stop>,
    /** Path the driver follows from his start position to [pickup]. */
    val approachRoute: List<LatLngValue>,
    /** `legs[i]` is the path to `dropoffs[i]`; leg 0 starts at [pickup]. */
    val legs: List<List<LatLngValue>>,
    val booker: Booker,
    /** One link per trip; assigned when the first driver accepts and kept for the rest of the trip. */
    val shareToken: String?,
) {
    /** Whole passenger route, used by the map. */
    val route: List<LatLngValue> get() = legs.flatten()
    val isMultiStop: Boolean get() = dropoffs.size > 1
}

enum class CancelSource {
    USER,

    /** Driver cancelled and the customer has to book again. */
    DRIVER_REBOOK,
}

sealed interface TripStatus {
    val isTerminal: Boolean get() = false

    data object SearchingDriver : TripStatus

    data class DriverArriving(val driver: Driver, val progress: Float) : TripStatus

    data class DriverArrived(val driver: Driver) : TripStatus

    /** [currentStopIndex] is the index of the dropoff the vehicle is heading to. */
    data class InTrip(val driver: Driver, val currentStopIndex: Int, val progress: Float) : TripStatus

    data object Completed : TripStatus {
        override val isTerminal: Boolean get() = true
    }

    data class Cancelled(val by: CancelSource) : TripStatus {
        override val isTerminal: Boolean get() = true
    }

    data object BookingFailed : TripStatus {
        override val isTerminal: Boolean get() = true
    }
}

/** Driver of the trip when one is assigned, otherwise null. */
fun TripStatus.driverOrNull(): Driver? = when (this) {
    is TripStatus.DriverArriving -> driver
    is TripStatus.DriverArrived -> driver
    is TripStatus.InTrip -> driver
    else -> null
}

data class TripState(
    val trip: Trip,
    val status: TripStatus,
    /** Monotonic; events with a version at or below this are stale and ignored. */
    val version: Long,
    val vehiclePosition: LatLngValue? = null,
)
