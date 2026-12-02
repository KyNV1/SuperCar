package com.kynv1.supercar.ui.navigation

import kotlinx.serialization.Serializable

/** Type-safe navigation destinations. */
@Serializable
data object Booking

@Serializable
data class WaitingDriver(val tripId: String)

@Serializable
data class TripDetail(val tripId: String)

@Serializable
data class Rating(val tripId: String)

@Serializable
data class Tracking(val shareToken: String)
