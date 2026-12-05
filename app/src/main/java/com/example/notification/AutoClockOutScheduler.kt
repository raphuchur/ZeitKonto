package com.example.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.util.AutoClockOutPolicy

/**
 * Schedules a Play-policy-compliant inexact alarm (no SCHEDULE_EXACT_ALARM / USE_EXACT_ALARM needed)
 * so active sessions exceeding 10h 45m are automatically closed even while the app is not open.
 * App resume and widget sync act as an immediate safety net if Android defers background alarms.
 */
object AutoClockOutScheduler {

    const val ACTION_AUTO_CLOCK_OUT = "com.example.action.AUTO_CLOCK_OUT"
    private const val REQ_AUTO_CLOCK_OUT = 3105

    fun schedule(context: Context, startedAtMillis: Long) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAtMillis = AutoClockOutPolicy.computeAutoEndMillis(startedAtMillis)
        val pendingIntent = buildPendingIntent(appContext)

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        }
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching {
            alarmManager.cancel(buildPendingIntent(appContext))
        }
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, AutoClockOutReceiver::class.java).apply {
            action = ACTION_AUTO_CLOCK_OUT
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_AUTO_CLOCK_OUT,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
