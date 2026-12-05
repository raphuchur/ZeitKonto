package com.example.sync

import android.content.Context
import com.example.data.local.ZeitKontoDatabase
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.preferences.PendingAutoClockOut
import com.example.notification.AutoClockOutScheduler
import com.example.notification.ClockNotificationManager
import com.example.widget.ZeitKontoClockWidgetProvider

object ClockSystemSync {

    /**
     * Checks if an active session has reached 10h 45m (10h work + 45m break) and transitions it
     * atomically into a pending auto-clock-out awaiting user review on next app open.
     */
    suspend fun enforceAutoClockOutIfExpired(context: Context): PendingAutoClockOut? {
        val appContext = context.applicationContext
        val prefsRepo = AppPreferencesRepository(appContext)
        val triggered = prefsRepo.completeActiveSessionAsAutoClockOutIfExpired()
        if (triggered != null) {
            ClockNotificationManager.cancel(appContext)
            AutoClockOutScheduler.cancel(appContext)
            if (prefsRepo.getSnapshot().clockNotificationEnabled) {
                ClockNotificationManager.showAutoClockOutNotice(appContext, triggered)
            }
        }
        return triggered
    }

    suspend fun syncAll(context: Context) {
        val appContext = context.applicationContext
        enforceAutoClockOutIfExpired(appContext)

        val prefs = AppPreferencesRepository(appContext).getSnapshot()
        val entries = ZeitKontoDatabase.getInstance(appContext).timeEntryDao().getAllEntriesOnce()
        val totalBalanceMinutes = entries.sumOf { it.signedMinutes }

        ClockNotificationManager.syncForSession(
            appContext,
            if (prefs.clockNotificationEnabled) prefs.activeSession else null
        )
        if (!prefs.clockNotificationEnabled || prefs.pendingAutoClockOut == null) {
            ClockNotificationManager.cancelAutoClockOutNotice(appContext)
        }

        val active = prefs.activeSession
        if (active != null) {
            AutoClockOutScheduler.schedule(appContext, active.startedAtMillis)
        } else {
            AutoClockOutScheduler.cancel(appContext)
        }

        ZeitKontoClockWidgetProvider.updateAllWidgets(
            context = appContext,
            activeSession = active,
            totalBalanceMinutes = totalBalanceMinutes
        )
    }

    suspend fun updateWidgetsOnly(context: Context, specificIds: IntArray? = null) {
        val appContext = context.applicationContext
        val triggered = enforceAutoClockOutIfExpired(appContext)
        if (triggered != null) {
            syncAll(appContext)
            return
        }

        val prefs = AppPreferencesRepository(appContext).getSnapshot()
        val entries = ZeitKontoDatabase.getInstance(appContext).timeEntryDao().getAllEntriesOnce()
        val totalBalanceMinutes = entries.sumOf { it.signedMinutes }

        ZeitKontoClockWidgetProvider.updateAllWidgets(
            context = appContext,
            activeSession = prefs.activeSession,
            totalBalanceMinutes = totalBalanceMinutes,
            specificIds = specificIds
        )
    }
}
