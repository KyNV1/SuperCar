package com.kynv1.supercar.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.kynv1.supercar.R

/**
 * Channel ids are permanent: once created, importance cannot be raised again,
 * so changing it later means shipping a new id.
 */
object NotificationChannels {
    /** Heads-up banner for status changes (MH-01). */
    const val TRIP_ALERT = "trip_alert"

    /** Silent, ongoing channel for the Live Trip Card. */
    const val TRIP_LIVE = "trip_live"

    fun create(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                TRIP_ALERT,
                context.getString(R.string.channel_trip_alert_name),
                NotificationManager.IMPORTANCE_HIGH,
            ),
        )
        manager.createNotificationChannel(
            NotificationChannel(
                TRIP_LIVE,
                context.getString(R.string.channel_trip_live_name),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
    }
}
