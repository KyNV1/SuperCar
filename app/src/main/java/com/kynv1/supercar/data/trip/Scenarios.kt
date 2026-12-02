package com.kynv1.supercar.data.trip

import com.kynv1.supercar.domain.trip.Driver
import com.kynv1.supercar.domain.trip.SimulationScenario
import com.kynv1.supercar.domain.trip.Trip
import com.kynv1.supercar.domain.trip.TripEvent

/** How fast the simulator plays. Tests use tiny values; the demo is slow enough to watch. */
data class SimulationTiming(
    val searchMillis: Long,
    val driveMillis: Long,
    val pauseMillis: Long,
    val tickMillis: Long,
) {
    companion object {
        val Demo = SimulationTiming(searchMillis = 4_000, driveMillis = 10_000, pauseMillis = 3_000, tickMillis = 2_000)
    }
}

enum class DrivePath { APPROACH, LEG }

/** One instruction of a scenario script. */
sealed interface ScenarioStep {
    data class Wait(val millis: Long) : ScenarioStep

    /** Builds an event for the running trip; the simulator supplies the id and next version. */
    data class Emit(val build: (tripId: String, version: Long) -> TripEvent) : ScenarioStep

    /** Moves the vehicle from [from] to [to] (fractions of the path), emitting a progress event per tick. */
    data class Drive(
        val path: DrivePath,
        val from: Float,
        val to: Float,
        val durationMillis: Long,
        val legIndex: Int = 0,
    ) : ScenarioStep
}

/** Scripts for every [SimulationScenario], expressed as data so they can be unit tested. */
object Scenarios {

    fun build(
        scenario: SimulationScenario,
        trip: Trip,
        driver: Driver,
        shareToken: String,
        timing: SimulationTiming,
    ): List<ScenarioStep> = with(StepBuilder(trip, driver, shareToken, timing)) {
        when (scenario) {
            SimulationScenario.SINGLE_STOP, SimulationScenario.MULTI_STOP_ABC -> buildList {
                add(search()); add(assigned()); addAll(approach()); addAll(ride())
            }

            SimulationScenario.USER_CANCEL -> emptyList()

            SimulationScenario.DRIVER_CANCEL_REQUEUE -> buildList {
                add(search()); add(assigned())
                add(partialApproach())
                add(emit { id, v -> TripEvent.DriverCancelledRequeue(id, v) })
                add(search()); add(assigned()); addAll(approach()); addAll(ride())
            }

            SimulationScenario.DRIVER_CANCEL_REBOOK -> listOf(
                search(), assigned(), partialApproach(),
                emit { id, v -> TripEvent.DriverCancelledRebook(id, v) },
            )

            SimulationScenario.BOOKING_FAILED -> listOf(
                ScenarioStep.Wait(1_500), emit { id, v -> TripEvent.BookingFailed(id, v) },
            )

            SimulationScenario.BOOKING_TOO_CLOSE -> listOf(
                ScenarioStep.Wait(1_500), emit { id, v -> TripEvent.TooClose(id, v) },
            )

            SimulationScenario.PAYMENT_AND_PRICE_NOTICES -> buildList {
                add(search()); add(assigned())
                add(drive(DrivePath.APPROACH, 0f, 0.5f, timing.driveMillis / 2))
                add(emit { id, v -> TripEvent.PriceChanged(id, v) })
                add(drive(DrivePath.APPROACH, 0.5f, 1f, timing.driveMillis / 2))
                add(emit { id, v -> TripEvent.DriverArrived(id, v) })
                add(ScenarioStep.Wait(timing.pauseMillis))
                addAll(ride(beforeCompletion = emit { id, v -> TripEvent.PaymentFailed(id, v) }))
            }
        }
    }

    private class StepBuilder(
        private val trip: Trip,
        private val driver: Driver,
        private val shareToken: String,
        private val timing: SimulationTiming,
    ) {
        fun search() = ScenarioStep.Wait(timing.searchMillis)

        fun emit(build: (tripId: String, version: Long) -> TripEvent) = ScenarioStep.Emit(build)

        fun assigned() = emit { id, v -> TripEvent.DriverAssigned(id, v, driver, shareToken) }

        fun drive(path: DrivePath, from: Float, to: Float, millis: Long, legIndex: Int = 0) =
            ScenarioStep.Drive(path, from, to, millis, legIndex)

        fun partialApproach() = drive(DrivePath.APPROACH, 0f, 0.4f, timing.driveMillis * 2 / 5)

        /** Driver drives to the pickup point, then waits for the customer. */
        fun approach(): List<ScenarioStep> = listOf(
            drive(DrivePath.APPROACH, 0f, 1f, timing.driveMillis),
            emit { id, v -> TripEvent.DriverArrived(id, v) },
            ScenarioStep.Wait(timing.pauseMillis),
        )

        /** The passenger ride through every dropoff (single or multi stop) until completion. */
        fun ride(beforeCompletion: ScenarioStep? = null): List<ScenarioStep> = buildList {
            add(emit { id, v -> TripEvent.TripStarted(id, v) })
            trip.dropoffs.indices.forEach { index ->
                add(drive(DrivePath.LEG, 0f, 1f, timing.driveMillis, legIndex = index))
                if (index < trip.dropoffs.lastIndex) {
                    add(emit { id, v -> TripEvent.StopReached(id, v, index) })
                    add(ScenarioStep.Wait(timing.pauseMillis))
                }
            }
            beforeCompletion?.let(::add)
            add(emit { id, v -> TripEvent.TripCompleted(id, v) })
        }
    }
}
