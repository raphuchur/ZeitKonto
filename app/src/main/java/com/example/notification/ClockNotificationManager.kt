package com.example.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.preferences.ActiveClockSession
import com.example.data.preferences.PendingAutoClockOut
import com.example.util.DateTimeUtils

object ClockNotificationManager {

    const val CHANNEL_ID = "zeitkonto_active_clock"
    const val AUTO_CLOCK_OUT_CHANNEL_ID = "zeitkonto_auto_clock_out"
    const val NOTIFICATION_ID = 2001
    const val AUTO_CLOCK_OUT_NOTIFICATION_ID = 2002

    private const val REQ_OPEN_APP = 3001
    private const val REQ_CLOCK_OUT = 3002
    private const val REQ_OPEN_AUTO_REVIEW = 3003

    fun hasNotificationPermission(context: Context): Boolean {
        val notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (!notificationsEnabled) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_clock_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_channel_clock_desc)
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }

        if (manager.getNotificationChannel(AUTO_CLOCK_OUT_CHANNEL_ID) == null) {
            val autoChannel = NotificationChannel(
                AUTO_CLOCK_OUT_CHANNEL_ID,
                context.getString(R.string.notification_channel_auto_clock_out_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_auto_clock_out_desc)
                setShowBadge(true)
            }
            manager.createNotificationChannel(autoChannel)
        }
    }

    fun syncForSession(context: Context, activeSession: ActiveClockSession?) {
        if (activeSession == null) {
            cancel(context)
        } else {
            showOrUpdate(context, activeSession)
        }
    }

    fun showOrUpdate(context: Context, activeSession: ActiveClockSession) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            REQ_OPEN_APP,
            MainActivity.buildLaunchIntent(context, openClockOut = false),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val clockOutPendingIntent = PendingIntent.getActivity(
            context,
            REQ_CLOCK_OUT,
            MainActivity.buildLaunchIntent(context, openClockOut = true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val startedAtLabel = DateTimeUtils.formatClockTimeMillis(activeSession.startedAtMillis)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_zeitkonto)
            .setColor(ContextCompat.getColor(context, R.color.widget_primary))
            .setContentTitle(context.getString(R.string.notification_clock_title))
            .setContentText(context.getString(R.string.notification_clock_body, startedAtLabel))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(true)
            .setWhen(activeSession.startedAtMillis)
            .setUsesChronometer(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppPendingIntent)
            .addAction(
                0,
                context.getString(R.string.notification_action_clock_out),
                clockOutPendingIntent
            )
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    fun cancel(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        }
    }

    fun showAutoClockOutNotice(context: Context, pending: PendingAutoClockOut) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val openReviewPendingIntent = PendingIntent.getActivity(
            context,
            REQ_OPEN_AUTO_REVIEW,
            MainActivity.buildLaunchIntent(context, openClockOut = false),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val startedAtLabel = DateTimeUtils.formatClockTimeMillis(pending.startedAtMillis)
        val notification = NotificationCompat.Builder(context, AUTO_CLOCK_OUT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_zeitkonto)
            .setColor(ContextCompat.getColor(context, R.color.widget_primary))
            .setContentTitle(context.getString(R.string.notification_auto_clock_out_title))
            .setContentText(
                context.getString(R.string.notification_auto_clock_out_body, startedAtLabel)
            )
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    context.getString(R.string.notification_auto_clock_out_body, startedAtLabel)
                )
            )
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openReviewPendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(AUTO_CLOCK_OUT_NOTIFICATION_ID, notification)
        }
    }

    fun cancelAutoClockOutNotice(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(AUTO_CLOCK_OUT_NOTIFICATION_ID)
        }
    }

    fun buildNotificationSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
            }
        }
    }
}
