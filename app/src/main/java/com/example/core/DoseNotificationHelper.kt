package com.example.core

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
import com.example.MainActivity
import com.example.R

object DoseNotificationHelper {
    private const val CHANNEL_ID = "qafilah_reminders"
    private const val CHANNEL_NAME = "تذكيرات القافلة والأدوية"
    private const val SUPERVISOR_CHANNEL_ID = "qafilah_supervisor_alerts"
    private const val SUPERVISOR_CHANNEL_NAME = "تنبيهات المشرف الفورية"
    private const val EMERGENCY_CHANNEL_ID = "qafilah_health_emergencies"
    private const val EMERGENCY_CHANNEL_NAME = "نداءات الطوارئ الصحية العاجلة"
    private const val PREFS_NAME = "qafilah_alert_push_prefs"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "تنبيهات مواعيد الأدوية والتعليمات العاجلة للحاج والمشرف"
            }
            manager.createNotificationChannel(channel)
        }
        if (manager.getNotificationChannel(SUPERVISOR_CHANNEL_ID) == null) {
            val alertChannel = NotificationChannel(
                SUPERVISOR_CHANNEL_ID,
                SUPERVISOR_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "إشعارات فورية للمشرف عند تغيّر الحالة الصحية للحاج أو تأخره عن المجموعة"
                enableVibration(true)
                enableLights(true)
                setShowBadge(true)
            }
            manager.createNotificationChannel(alertChannel)
        }
        if (manager.getNotificationChannel(EMERGENCY_CHANNEL_ID) == null) {
            val emergencyChannel = NotificationChannel(
                EMERGENCY_CHANNEL_ID,
                EMERGENCY_CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "نداءات استغاثة وتنبيهات طوارئ فورية عند تدهور الحالة الصحية لأي حاج"
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 400L, 160L, 400L, 160L, 600L)
                enableLights(true)
                lightColor = android.graphics.Color.RED
                setShowBadge(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(emergencyChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showReminderNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        navTarget: String? = null
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!navTarget.isNullOrBlank()) {
                putExtra("nav_target", navTarget)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked at runtime
        }
    }

    fun showSupervisorAlertNotification(
        context: Context,
        alertId: String,
        title: String,
        body: String,
        pilgrimId: String = "",
        urgent: Boolean = true,
        isEmergency: Boolean = false
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)
        val notificationId = alertId.hashCode() and 0x7FFFFFFF
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("nav_target", "alerts")
            if (pilgrimId.isNotBlank()) {
                putExtra("pilgrim_id", pilgrimId)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val channelId = if (isEmergency) EMERGENCY_CHANNEL_ID else SUPERVISOR_CHANNEL_ID
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(if (isEmergency) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_STATUS)
            .setPriority(if (urgent || isEmergency) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(!isEmergency)
            .setContentIntent(pendingIntent)
        if (isEmergency) {
            builder.setColor(0xFFB3261E.toInt())
            builder.setTicker(title)
        }
        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked at runtime
        }
    }

    fun getNotifiedAlertIds(context: Context, userId: String): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet("seen_$userId", emptySet()) ?: emptySet()
    }

    fun markAlertsNotified(context: Context, userId: String, ids: Collection<String>) {
        if (ids.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = HashSet(getNotifiedAlertIds(context, userId)).apply { addAll(ids) }
        // Keep bounded to most recent 250 alert IDs
        val bounded = if (updated.size > 250) updated.toList().takeLast(250).toSet() else updated
        prefs.edit().putStringSet("seen_$userId", bounded).apply()
    }
}
