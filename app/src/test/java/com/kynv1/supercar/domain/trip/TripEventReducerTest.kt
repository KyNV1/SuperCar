package com.kynv1.supercar.domain.trip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TripEventReducerTest {

    private val origin = LatLngValue(0.0, 0.0)
    private val driver = Driver("d1", "An", "29K - 99999", "SH MODE", avatarRes = 0)

    private fun stop(name: String) = Stop(name, name, origin)

    private fun trip(dropoffs: Int = 1) = Trip(
        id = "t1",
        partner = Partner.BE,
        vehicleType = VehicleType.BIKE,
        pickup = stop("pickup"),
        dropoffs = List(dropoffs) { stop("drop$it") },
        approachRoute = listOf(origin),
        legs = List(dropoffs) { listOf(origin) },
        booker = Booker("Booker", "0900"),
        shareToken = null,
    )

    private fun searching(dropoffs: Int = 1) = TripState(trip(dropoffs), TripStatus.SearchingDriver, version = 0)

    private fun TripState.apply(vararg events: TripEvent): TripState = events.fold(this) { s, e -> reduce(s, e) }

    private fun assigned(version: Long, token: String = "tok") = TripEvent.DriverAssigned("t1", version, driver, token)

    @Test
    fun `stale or duplicate versions are ignored`() {
        val state = searching().apply(assigned(version = 5))
        assertSame(state, reduce(state, TripEvent.DriverArrived("t1", version = 5)))
        assertSame(state, reduce(state, TripEvent.DriverArrived("t1", version = 3)))
    }

    @Test
    fun `events for another trip are ignored`() {
        val state = searching()
        assertSame(state, reduce(state, TripEvent.DriverAssigned("other", 1, driver, "tok")))
    }

    @Test
    fun `driver assigned starts arriving and sets the share token`() {
        val state = searching().apply(assigned(1))
        assertEquals(TripStatus.DriverArriving(driver, 0f), state.status)
        assertEquals("tok", state.trip.shareToken)
        assertEquals(1L, state.version)
    }

    @Test
    fun `share token is kept when a new driver is assigned after requeue`() {
        val state = searching().apply(
            assigned(1, token = "first"),
            TripEvent.DriverCancelledRequeue("t1", 2),
            assigned(3, token = "second"),
        )
        assertEquals("first", state.trip.shareToken)
    }

    @Test
    fun `requeue returns to searching without finishing the trip`() {
        val state = searching().apply(
            assigned(1),
            TripEvent.DriverProgress("t1", 2, 0.5f, LatLngValue(1.0, 1.0)),
            TripEvent.DriverCancelledRequeue("t1", 3),
        )
        assertEquals(TripStatus.SearchingDriver, state.status)
        assertNull(state.vehiclePosition)
        assertTrue(!state.status.isTerminal)
    }

    @Test
    fun `progress updates position while arriving and in trip but not elsewhere`() {
        val position = LatLngValue(1.0, 2.0)
        val arriving = searching().apply(assigned(1), TripEvent.DriverProgress("t1", 2, 0.4f, position))
        assertEquals(TripStatus.DriverArriving(driver, 0.4f), arriving.status)
        assertEquals(position, arriving.vehiclePosition)

        val inTrip = arriving.apply(
            TripEvent.DriverArrived("t1", 3),
            TripEvent.TripStarted("t1", 4),
            TripEvent.DriverProgress("t1", 5, 0.7f, position),
        )
        assertEquals(TripStatus.InTrip(driver, 0, 0.7f), inTrip.status)

        val searchingState = searching()
        assertSame(searchingState, reduce(searchingState, TripEvent.DriverProgress("t1", 1, 0.5f, position)))
    }

    @Test
    fun `single stop trip goes through every status to completed`() {
        val state = searching()
        val arrived = state.apply(assigned(1), TripEvent.DriverArrived("t1", 2))
        assertEquals(TripStatus.DriverArrived(driver), arrived.status)
        assertEquals(arrived.trip.pickup.position, arrived.vehiclePosition)

        val done = arrived.apply(TripEvent.TripStarted("t1", 3), TripEvent.TripCompleted("t1", 4))
        assertEquals(TripStatus.Completed, done.status)
    }

    @Test
    fun `multi stop advances the current stop and ignores the last stop reached`() {
        val started = searching(dropoffs = 3).apply(
            assigned(1), TripEvent.DriverArrived("t1", 2), TripEvent.TripStarted("t1", 3),
        )
        val afterA = started.apply(TripEvent.StopReached("t1", 4, stopIndex = 0))
        assertEquals(TripStatus.InTrip(driver, currentStopIndex = 1, progress = 0f), afterA.status)

        val afterB = afterA.apply(TripEvent.StopReached("t1", 5, stopIndex = 1))
        assertEquals(TripStatus.InTrip(driver, currentStopIndex = 2, progress = 0f), afterB.status)

        assertSame(afterB, reduce(afterB, TripEvent.StopReached("t1", 6, stopIndex = 2)))
    }

    @Test
    fun `cancellations map to their own statuses`() {
        val byUser = searching().apply(TripEvent.UserCancelled("t1", 1))
        assertEquals(TripStatus.Cancelled(CancelSource.USER), byUser.status)

        val byDriver = searching().apply(assigned(1), TripEvent.DriverCancelledRebook("t1", 2))
        assertEquals(TripStatus.Cancelled(CancelSource.DRIVER_REBOOK), byDriver.status)
    }

    @Test
    fun `booking failure and too close both end as booking failed`() {
        assertEquals(TripStatus.BookingFailed, searching().apply(TripEvent.BookingFailed("t1", 1)).status)
        assertEquals(TripStatus.BookingFailed, searching().apply(TripEvent.TooClose("t1", 1)).status)
    }

    @Test
    fun `notice events keep the status but are applied`() {
        val before = searching().apply(assigned(1))
        val after = before.apply(TripEvent.PriceChanged("t1", 2), TripEvent.PaymentFailed("t1", 3))
        assertEquals(before.status, after.status)
        assertEquals(3L, after.version)
    }

    @Test
    fun `nothing changes once the trip is finished`() {
        val done = searching().apply(TripEvent.UserCancelled("t1", 1))
        assertSame(done, reduce(done, assigned(2)))
        assertSame(done, reduce(done, TripEvent.TripCompleted("t1", 3)))
    }
}
