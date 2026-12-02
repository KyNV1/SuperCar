package com.kynv1.supercar.data.trip

import com.kynv1.supercar.domain.trip.Trip
import com.kynv1.supercar.domain.trip.TripEvent
import com.kynv1.supercar.domain.trip.pointAt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Plays a scenario script on [scope], turning each step into [TripEvent]s. */
class TripSimulator(
    private val scope: CoroutineScope,
    private val tickMillis: Long,
) {
    private var job: Job? = null

    @Synchronized
    fun start(
        trip: Trip,
        steps: List<ScenarioStep>,
        nextVersion: () -> Long,
        dispatch: (TripEvent) -> Unit,
    ) {
        job?.cancel()
        job = scope.launch {
            for (step in steps) run(step, trip, nextVersion, dispatch)
        }
    }

    @Synchronized
    fun stop() {
        job?.cancel()
        job = null
    }

    private suspend fun run(
        step: ScenarioStep,
        trip: Trip,
        nextVersion: () -> Long,
        dispatch: (TripEvent) -> Unit,
    ) {
        when (step) {
            is ScenarioStep.Wait -> delay(step.millis)
            is ScenarioStep.Emit -> dispatch(step.build(trip.id, nextVersion()))
            is ScenarioStep.Drive -> {
                val path = when (step.path) {
                    DrivePath.APPROACH -> trip.approachRoute
                    DrivePath.LEG -> trip.legs[step.legIndex]
                }
                val ticks = maxOf(1L, step.durationMillis / tickMillis).toInt()
                for (tick in 1..ticks) {
                    delay(tickMillis)
                    val progress = step.from + (step.to - step.from) * tick / ticks
                    dispatch(TripEvent.DriverProgress(trip.id, nextVersion(), progress, path.pointAt(progress)))
                }
            }
        }
    }
}
