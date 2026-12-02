package com.kynv1.supercar.domain.trip

import kotlin.math.cos
import kotlin.math.hypot

/**
 * Point located [fraction] (0..1) of the way along this polyline, measured by length.
 * Uses a flat-earth approximation, which is accurate enough at city scale.
 */
fun List<LatLngValue>.pointAt(fraction: Float): LatLngValue {
    require(isNotEmpty()) { "path must not be empty" }
    if (size == 1) return first()

    val lengths = zipWithNext { a, b -> distance(a, b) }
    val total = lengths.sum()
    if (total == 0.0) return first()

    var remaining = fraction.coerceIn(0f, 1f) * total
    for ((i, length) in lengths.withIndex()) {
        if (remaining <= length || i == lengths.lastIndex) {
            val t = if (length == 0.0) 0.0 else (remaining / length).coerceIn(0.0, 1.0)
            val a = this[i]
            val b = this[i + 1]
            return LatLngValue(a.lat + (b.lat - a.lat) * t, a.lng + (b.lng - a.lng) * t)
        }
        remaining -= length
    }
    return last()
}

private fun distance(a: LatLngValue, b: LatLngValue): Double {
    val dLat = b.lat - a.lat
    val dLng = (b.lng - a.lng) * cos(Math.toRadians((a.lat + b.lat) / 2))
    return hypot(dLat, dLng)
}
