package com.example.sync

import android.content.Context
import com.example.data.local.ZeitKontoDatabase
import com.example.data.preferences.AppPreferencesRepository
import com.example.notification.ClockNotificationManager
import com.example.widget.ZeitKontoClockWidgetProvider

object ClockSystemSync {

    suspend fun syncAll(context: Context) {
        val appContext = context.applicationContext
        val prefs = AppPreferencesRepository(appContext).getSnapshot()
        val entries = ZeitKontoDatabase.getInstance(appContext).timeEntryDao().getAllEntriesOnce()
        val totalBalanceMinutes = entries.sumOf { it.signedMinutes }

        ClockNotificationManager.syncForSession(appContext, prefs.activeSession)
        ZeitKontoClockWidgetProvider.updateAllWidgets(
            context = appContext,
            activeSession = prefs.activeSession,
            totalBalanceMinutes = totalBalanceMinutes
        )
    }

    suspend fun updateWidgetsOnly(context: Context, specificIds: IntArray? = null) {
        val appContext = context.applicationContext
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
