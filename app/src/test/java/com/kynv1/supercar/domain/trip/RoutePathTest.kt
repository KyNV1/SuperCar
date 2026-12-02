package com.kynv1.supercar.domain.trip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RoutePathTest {

    private val delta = 1e-3

    private fun assertPoint(lat: Double, lng: Double, actual: LatLngValue) {
        assertEquals(lat, actual.lat, delta)
        assertEquals(lng, actual.lng, delta)
    }

    @Test
    fun `fraction 0 and 1 give the first and last point`() {
        val path = listOf(LatLngValue(0.0, 0.0), LatLngValue(0.0, 1.0), LatLngValue(1.0, 1.0))
        assertPoint(0.0, 0.0, path.pointAt(0f))
        assertPoint(1.0, 1.0, path.pointAt(1f))
    }

    @Test
    fun `fraction is measured by length on a straight line`() {
        val path = listOf(LatLngValue(0.0, 0.0), LatLngValue(0.0, 2.0))
        assertPoint(0.0, 0.5, path.pointAt(0.25f))
    }

    @Test
    fun `the corner of an L path is reached at the matching fraction`() {
        val path = listOf(LatLngValue(0.0, 0.0), LatLngValue(0.0, 1.0), LatLngValue(1.0, 1.0))
        assertPoint(0.0, 1.0, path.pointAt(0.5f))
        assertPoint(0.5, 1.0, path.pointAt(0.75f))
    }

    @Test
    fun `out of range fractions are clamped`() {
        val path = listOf(LatLngValue(0.0, 0.0), LatLngValue(0.0, 1.0))
        assertPoint(0.0, 0.0, path.pointAt(-1f))
        assertPoint(0.0, 1.0, path.pointAt(2f))
    }

    @Test
    fun `single point and empty path`() {
        assertEquals(LatLngValue(3.0, 4.0), listOf(LatLngValue(3.0, 4.0)).pointAt(0.5f))
        assertThrows(IllegalArgumentException::class.java) { emptyList<LatLngValue>().pointAt(0.5f) }
    }
}
