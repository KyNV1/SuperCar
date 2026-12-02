package com.kynv1.supercar.data.trip

import com.kynv1.supercar.R
import com.kynv1.supercar.domain.trip.Booker
import com.kynv1.supercar.domain.trip.BookingRequest
import com.kynv1.supercar.domain.trip.Driver
import com.kynv1.supercar.domain.trip.LatLngValue
import com.kynv1.supercar.domain.trip.SimulationScenario
import com.kynv1.supercar.domain.trip.Stop
import com.kynv1.supercar.domain.trip.Trip
import com.kynv1.supercar.domain.trip.VehicleType

/** Demo data around Hanoi so the simulator has realistic stops, drivers and routes. */
object SampleTrips {

    private val pickup = Stop(
        name = "1 Giang Văn Minh",
        address = "1 Giang Văn Minh, Ba Đình, Hà Nội",
        position = LatLngValue(21.0322, 105.8200),
    )

    private val stopA = Stop(
        name = "Lotte Center Hanoi",
        address = "54 Liễu Giai, Ba Đình, Hà Nội",
        position = LatLngValue(21.0318, 105.8122),
    )

    private val stopB = Stop(
        name = "Văn Miếu - Quốc Tử Giám",
        address = "58 Quốc Tử Giám, Đống Đa, Hà Nội",
        position = LatLngValue(21.0293, 105.8355),
    )

    private val stopC = Stop(
        name = "Hồ Hoàn Kiếm",
        address = "Đinh Tiên Hoàng, Hoàn Kiếm, Hà Nội",
        position = LatLngValue(21.0285, 105.8522),
    )

    private val driverStart = LatLngValue(21.0405, 105.8120)

    private val booker = Booker(name = "Phan Hoàng Nam", phone = "0849 566 334")

    fun create(request: BookingRequest, tripId: String): Trip {
        val dropoffs = if (request.scenario == SimulationScenario.MULTI_STOP_ABC) {
            listOf(stopA, stopB, stopC)
        } else {
            listOf(stopC)
        }
        val waypoints = listOf(pickup) + dropoffs
        return Trip(
            id = tripId,
            partner = request.partner,
            vehicleType = request.vehicleType,
            pickup = pickup,
            dropoffs = dropoffs,
            approachRoute = cornerPath(driverStart, pickup.position),
            legs = waypoints.zipWithNext { from, to -> cornerPath(from.position, to.position) },
            booker = booker,
            shareToken = null,
        )
    }

    fun driverFor(vehicleType: VehicleType): Driver = when (vehicleType) {
        VehicleType.BIKE -> Driver(
            id = "driver-bike-1",
            name = "Nguyễn Văn An",
            plate = "29K - 99999",
            vehicleName = "SH MODE",
            avatarRes = R.drawable.driver_avatar_sample,
        )

        VehicleType.CAR -> Driver(
            id = "driver-car-1",
            name = "Trần Minh Đức",
            plate = "30H - 123.45",
            vehicleName = "VinFast VF 5",
            avatarRes = R.drawable.driver_avatar_sample,
        )
    }

    /** L-shaped path so the demo route bends like streets instead of a straight line. */
    private fun cornerPath(from: LatLngValue, to: LatLngValue): List<LatLngValue> =
        listOf(from, LatLngValue(from.lat, to.lng), to)
}
