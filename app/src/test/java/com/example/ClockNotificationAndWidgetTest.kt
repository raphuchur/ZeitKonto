package com.example

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.ActiveClockSession
import com.example.notification.ClockNotificationManager
import com.example.widget.WidgetSizeTier
import com.example.widget.ZeitKontoClockWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ClockNotificationAndWidgetTest {

    @Test
    fun widgetSizeTier_adaptsToCompactMediumAndLargeBounds() {
        assertEquals(WidgetSizeTier.COMPACT, ZeitKontoClockWidgetProvider.selectWidgetSizeTier(140, 60))
        assertEquals(WidgetSizeTier.COMPACT, ZeitKontoClockWidgetProvider.selectWidgetSizeTier(220, 72))
        assertEquals(WidgetSizeTier.MEDIUM, ZeitKontoClockWidgetProvider.selectWidgetSizeTier(210, 110))
        assertEquals(WidgetSizeTier.LARGE, ZeitKontoClockWidgetProvider.selectWidgetSizeTier(270, 160))
    }

    @Test
    fun widgetChronometerBase_computesElapsedOffsetAccurately() {
        val startedAt = 1_700_000_000_000L
        val nowWall = startedAt + 95_000L // 1m 35s elapsed
        val nowElapsed = 500_000L

        val base = ZeitKontoClockWidgetProvider.calculateChronometerBase(
            startedAtMillis = startedAt,
            nowWallMillis = nowWall,
            nowElapsedRealtime = nowElapsed
        )
        assertEquals(405_000L, base)

        // Future start timestamp should safely clamp elapsed time to 0
        val clampedBase = ZeitKontoClockWidgetProvider.calculateChronometerBase(
            startedAtMillis = nowWall + 10_000L,
            nowWallMillis = nowWall,
            nowElapsedRealtime = nowElapsed
        )
        assertEquals(nowElapsed, clampedBase)
    }

    @Test
    fun launchIntent_distinguishesNormalOpenAndClockOutTrigger() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val normalIntent = MainActivity.buildLaunchIntent(context, openClockOut = false)
        assertEquals(MainActivity.ACTION_OPEN_APP, normalIntent.action)
        assertFalse(normalIntent.getBooleanExtra(MainActivity.EXTRA_OPEN_CLOCK_OUT, true))

        val clockOutIntent = MainActivity.buildLaunchIntent(context, openClockOut = true)
        assertEquals(MainActivity.ACTION_OPEN_CLOCK_OUT, clockOutIntent.action)
        assertTrue(clockOutIntent.getBooleanExtra(MainActivity.EXTRA_OPEN_CLOCK_OUT, false))
    }

    @Test
    fun clockNotificationManager_createsSilentLowImportanceChannelAndHandlesSyncSafely() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ClockNotificationManager.ensureChannel(context)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = nm.getNotificationChannel(ClockNotificationManager.CHANNEL_ID)
        assertNotNull(channel)
        assertEquals(NotificationManager.IMPORTANCE_LOW, channel.importance)

        // Syncing active & idle states and updating widgets executes cleanly without exceptions
        val session = ActiveClockSession(startedAtMillis = System.currentTimeMillis() - 60_000L)
        ClockNotificationManager.syncForSession(context, session)
        ClockNotificationManager.syncForSession(context, null)
        ZeitKontoClockWidgetProvider.updateAllWidgets(context, session, totalBalanceMinutes = 450)
        ZeitKontoClockWidgetProvider.updateAllWidgets(context, null, totalBalanceMinutes = -120)
    }
}
