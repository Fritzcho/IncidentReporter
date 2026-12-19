package app.havn.incidentreporter.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.havn.incidentreporter.MainActivity
import app.havn.incidentreporter.R

class NotificationService(private val context: Context) {

    companion object {
        const val CHANNEL_PROXIMITY = "havn_proximity_alerts"
        const val CHANNEL_SAFETY_TIMER = "havn_safety_timer"
        const val CHANNEL_ROUTE_UPDATES = "havn_route_updates"
    }

    init {
        createChannels()
    }

    private fun createChannels() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channels = listOf(
            NotificationChannel(
                CHANNEL_PROXIMITY,
                "Proximity Danger Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when you approach an active incident zone"
                enableVibration(true)
            },
            NotificationChannel(
                CHANNEL_SAFETY_TIMER,
                "Walk With Me Safety Timer",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Check-in reminders and expired safety timer alarms"
                enableVibration(true)
            },
            NotificationChannel(
                CHANNEL_ROUTE_UPDATES,
                "Safe Route Updates",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a new incident appears along your active route"
            }
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    fun showProximityAlert(incidentId: String, title: String, distanceMeters: Int) {
        postNotification(
            id = incidentId.hashCode(),
            channelId = CHANNEL_PROXIMITY,
            title = context.getString(R.string.approaching_danger),
            body = "$title (${distanceMeters}m away)"
        )
    }

    fun showSafetyTimerWarning(minutesRemaining: Int) {
        postNotification(
            id = 9001,
            channelId = CHANNEL_SAFETY_TIMER,
            title = context.getString(R.string.safety_timer_title),
            body = "$minutesRemaining min left until check-in. Open Havn to mark yourself safe."
        )
    }

    fun showSafetyTimerEscalated() {
        postNotification(
            id = 9002,
            channelId = CHANNEL_SAFETY_TIMER,
            title = context.getString(R.string.timer_escalated_title),
            body = context.getString(R.string.timer_escalated_subtitle)
        )
    }

    fun showRouteUpdate(title: String, message: String) {
        postNotification(
            id = 9003,
            channelId = CHANNEL_ROUTE_UPDATES,
            title = title,
            body = message
        )
    }

    private fun postNotification(id: Int, channelId: String, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        NotificationManagerCompat.from(context).notify(id, notification)
    }
}
