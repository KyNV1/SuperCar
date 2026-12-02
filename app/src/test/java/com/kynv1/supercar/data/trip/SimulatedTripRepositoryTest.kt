package com.kynv1.supercar.data.trip

import com.kynv1.supercar.domain.trip.BookingRequest
import com.kynv1.supercar.domain.trip.CancelSource
import com.kynv1.supercar.domain.trip.Partner
import com.kynv1.supercar.domain.trip.SimulationScenario
import com.kynv1.supercar.domain.trip.TripEvent
import com.kynv1.supercar.domain.trip.TripStatus
import com.kynv1.supercar.domain.trip.VehicleType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SimulatedTripRepositoryTest {

    private val timing = SimulationTiming(searchMillis = 100, driveMillis = 100, pauseMillis = 50, tickMillis = 50)

    private fun request(scenario: SimulationScenario) =
        BookingRequest(Partner.BE, VehicleType.BIKE, scenario)

    private fun TestScope.newRepository() = SimulatedTripRepository(
        scope = this,
        timing = timing,
        newId = { "trip-1" },
        newShareToken = { "token-1" },
    )

    private fun TestScope.collect(repository: SimulatedTripRepository): List<TripEvent> {
        val events = mutableListOf<TripEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repository.events.collect { events += it }
        }
        return events
    }

    /** Event names without the per-tick progress noise. */
    private fun List<TripEvent>.milestones() =
        filterNot { it is TripEvent.DriverProgress }.map { it::class.simpleName }

    @Test
    fun `single stop trip plays from search to completed`() = runTest {
        val repository = newRepository()
        val events = collect(repository)

        repository.book(request(SimulationScenario.SINGLE_STOP))
        assertEquals(TripStatus.SearchingDriver, repository.activeTrip.value?.status)
        advanceUntilIdle()

        assertEquals(
            listOf("DriverAssigned", "DriverArrived", "TripStarted", "TripCompleted"),
            events.milestones(),
        )
        assertEquals(TripStatus.Completed, repository.activeTrip.value?.status)
    }

    @Test
    fun `progress ticks stay within 0 to 1 and versions only increase`() = runTest {
        val repository = newRepository()
        val events = collect(repository)

        repository.book(request(SimulationScenario.SINGLE_STOP))
        advanceUntilIdle()

        val progress = events.filterIsInstance<TripEvent.DriverProgress>()
        assertTrue(progress.isNotEmpty())
        assertTrue(progress.all { it.progress in 0f..1f })
        assertEquals(events.map { it.version }.sorted(), events.map { it.version })
        assertEquals(events.map { it.version }.distinct(), events.map { it.version })
    }

    @Test
    fun `multi stop trip reports each stop before completing`() = runTest {
        val repository = newRepository()
        val events = collect(repository)

        repository.book(request(SimulationScenario.MULTI_STOP_ABC))
        advanceUntilIdle()

        assertEquals(
            listOf("DriverAssigned", "DriverArrived", "TripStarted", "StopReached", "StopReached", "TripCompleted"),
            events.milestones(),
        )
        assertEquals(listOf(0, 1), events.filterIsInstance<TripEvent.StopReached>().map { it.stopIndex })
        assertEquals(3, repository.activeTrip.value?.trip?.dropoffs?.size)
    }

    @Test
    fun `driver cancel with requeue goes back to searching and keeps one link`() = runTest {
        val repository = newRepository()
        val events = collect(repository)

        repository.book(request(SimulationScenario.DRIVER_CANCEL_REQUEUE))
        advanceUntilIdle()

        assertEquals(
            listOf(
                "DriverAssigned", "DriverCancelledRequeue", "DriverAssigned",
                "DriverArrived", "TripStarted", "TripCompleted",
            ),
            events.milestones(),
        )
        assertEquals("token-1", repository.activeTrip.value?.trip?.shareToken)
        assertEquals(TripStatus.Completed, repository.snapshotByShareToken("token-1")?.status)
    }

    @Test
    fun `driver cancel asking the customer to rebook is final`() = runTest {
        val repository = newRepository()
        val events = collect(repository)

        repository.book(request(SimulationScenario.DRIVER_CANCEL_REBOOK))
        advanceUntilIdle()

        assertEquals(listOf("DriverAssigned", "DriverCancelledRebook"), events.milestones())
        assertEquals(TripStatus.Cancelled(CancelSource.DRIVER_REBOOK), repository.activeTrip.value?.status)
    }

    @Test
    fun `booking failures end immediately`() = runTest {
        val repository = newRepository()
        val events = collect(repository)

        repository.book(request(SimulationScenario.BOOKING_FAILED))
        advanceUntilIdle()
        assertEquals(listOf("BookingFailed"), events.milestones())
        assertEquals(TripStatus.BookingFailed, repository.activeTrip.value?.status)

        repository.book(request(SimulationScenario.BOOKING_TOO_CLOSE))
        advanceUntilIdle()
        assertEquals("TooClose", events.milestones().last())
        assertEquals(TripStatus.BookingFailed, repository.activeTrip.value?.status)
    }

    @Test
    fun `payment and price notices are emitted around a normal ride`() = runTest {
        val repository = newRepository()
        val events = collect(repository)

        repository.book(request(SimulationScenario.PAYMENT_AND_PRICE_NOTICES))
        advanceUntilIdle()

        assertEquals(
            listOf(
                "DriverAssigned", "PriceChanged", "DriverArrived", "TripStarted", "PaymentFailed", "TripCompleted",
            ),
            events.milestones(),
        )
    }

    @Test
    fun `user cancel stops the simulation and nothing else is emitted`() = runTest {
        val repository = newRepository()
        val events = collect(repository)

        val tripId = repository.book(request(SimulationScenario.USER_CANCEL))
        advanceTimeBy(1_000)
        assertEquals(TripStatus.SearchingDriver, repository.activeTrip.value?.status)

        repository.cancel(tripId)
        advanceUntilIdle()

        assertEquals(TripStatus.Cancelled(CancelSource.USER), repository.activeTrip.value?.status)
        assertEquals(listOf("UserCancelled"), events.milestones())
    }

    @Test
    fun `share link only resolves after a driver accepted`() = runTest {
        val repository = newRepository()

        repository.book(request(SimulationScenario.SINGLE_STOP))
        assertNull(repository.snapshotByShareToken("token-1"))

        advanceUntilIdle()
        assertNotNull(repository.snapshotByShareToken("token-1"))
        assertNull(repository.snapshotByShareToken("unknown"))
    }

    @Test
    fun `booking again replaces the previous trip`() = runTest {
        val ids = ArrayDeque(listOf("trip-1", "trip-2"))
        val repository = SimulatedTripRepository(this, timing, newId = { ids.removeFirst() }, newShareToken = { "t" })

        repository.book(request(SimulationScenario.USER_CANCEL))
        repository.book(request(SimulationScenario.USER_CANCEL))

        assertEquals("trip-2", repository.activeTrip.value?.trip?.id)
        repository.cancel("trip-1")
        assertEquals(TripStatus.SearchingDriver, repository.activeTrip.value?.status)
        repository.cancel("trip-2")
        advanceUntilIdle()
    }
}
