package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.preferences.ActiveClockSession
import com.example.data.preferences.AppPreferencesRepository
import com.example.sync.ClockSystemSync
import com.example.util.DateTimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

enum class WidgetSizeTier {
    COMPACT,
    MEDIUM,
    LARGE
}

class ZeitKontoClockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                ClockSystemSync.updateWidgetsOnly(appContext, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                ClockSystemSync.updateWidgetsOnly(appContext, intArrayOf(appWidgetId))
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_WIDGET_CLOCK_IN) {
            val appContext = context.applicationContext
            val pendingResult = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val prefsRepo = AppPreferencesRepository(appContext)
                    val snapshot = prefsRepo.getSnapshot()
                    if (snapshot.activeSession == null) {
                        prefsRepo.startActiveSession(System.currentTimeMillis())
                    }
                    ClockSystemSync.syncAll(appContext)
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_WIDGET_CLOCK_IN = "com.example.action.WIDGET_CLOCK_IN"

        private const val REQ_WIDGET_OPEN_APP = 4001
        private const val REQ_WIDGET_CLOCK_IN = 4002
        private const val REQ_WIDGET_CLOCK_OUT = 4003

        fun selectWidgetSizeTier(minWidthDp: Int, minHeightDp: Int): WidgetSizeTier {
            return when {
                minWidthDp >= 250 && minHeightDp >= 150 -> WidgetSizeTier.LARGE
                minWidthDp < 185 || minHeightDp < 96 -> WidgetSizeTier.COMPACT
                else -> WidgetSizeTier.MEDIUM
            }
        }

        fun calculateChronometerBase(
            startedAtMillis: Long,
            nowWallMillis: Long = System.currentTimeMillis(),
            nowElapsedRealtime: Long = SystemClock.elapsedRealtime()
        ): Long {
            val elapsedSinceStart = (nowWallMillis - startedAtMillis).coerceAtLeast(0L)
            return nowElapsedRealtime - elapsedSinceStart
        }

        fun updateAllWidgets(
            context: Context,
            activeSession: ActiveClockSession?,
            totalBalanceMinutes: Int,
            specificIds: IntArray? = null
        ) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val widgetIds = specificIds ?: manager.getAppWidgetIds(
                ComponentName(context, ZeitKontoClockWidgetProvider::class.java)
            )
            if (widgetIds.isEmpty()) return

            val compactViews = buildRemoteViews(
                context = context,
                tier = WidgetSizeTier.COMPACT,
                activeSession = activeSession,
                totalBalanceMinutes = totalBalanceMinutes
            )
            val mediumViews = buildRemoteViews(
                context = context,
                tier = WidgetSizeTier.MEDIUM,
                activeSession = activeSession,
                totalBalanceMinutes = totalBalanceMinutes
            )
            val largeViews = buildRemoteViews(
                context = context,
                tier = WidgetSizeTier.LARGE,
                activeSession = activeSession,
                totalBalanceMinutes = totalBalanceMinutes
            )

            widgetIds.forEach { widgetId ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val sizeMap = mapOf(
                        SizeF(110f, 56f) to compactViews,
                        SizeF(200f, 110f) to mediumViews,
                        SizeF(260f, 160f) to largeViews
                    )
                    manager.updateAppWidget(widgetId, RemoteViews(sizeMap))
                } else {
                    val options = manager.getAppWidgetOptions(widgetId)
                    val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 200)
                    val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
                    val chosen = when (selectWidgetSizeTier(minW, minH)) {
                        WidgetSizeTier.COMPACT -> compactViews
                        WidgetSizeTier.MEDIUM -> mediumViews
                        WidgetSizeTier.LARGE -> largeViews
                    }
                    manager.updateAppWidget(widgetId, chosen)
                }
            }
        }

        private fun buildRemoteViews(
            context: Context,
            tier: WidgetSizeTier,
            activeSession: ActiveClockSession?,
            totalBalanceMinutes: Int
        ): RemoteViews {
            val layoutId = when (tier) {
                WidgetSizeTier.COMPACT -> R.layout.widget_clock_compact
                WidgetSizeTier.MEDIUM -> R.layout.widget_clock_medium
                WidgetSizeTier.LARGE -> R.layout.widget_clock_large
            }
            val views = RemoteViews(context.packageName, layoutId)
            val isActive = activeSession != null
            val balanceText = DateTimeUtils.formatSignedHoursMinutes(totalBalanceMinutes)

            val activeAccent = ContextCompat.getColor(context, R.color.widget_active_accent)
            val primaryText = ContextCompat.getColor(context, R.color.widget_text_primary)
            val secondaryText = ContextCompat.getColor(context, R.color.widget_text_secondary)
            val onPrimaryColor = ContextCompat.getColor(context, R.color.widget_on_primary)
            val clockOutTextColor = ContextCompat.getColor(context, R.color.widget_clock_out_text)

            val openAppIntent = PendingIntent.getActivity(
                context,
                REQ_WIDGET_OPEN_APP,
                MainActivity.buildLaunchIntent(context, openClockOut = false),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppIntent)

            val actionPendingIntent = if (isActive) {
                PendingIntent.getActivity(
                    context,
                    REQ_WIDGET_CLOCK_OUT,
                    MainActivity.buildLaunchIntent(context, openClockOut = true),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                PendingIntent.getBroadcast(
                    context,
                    REQ_WIDGET_CLOCK_IN,
                    Intent(context, ZeitKontoClockWidgetProvider::class.java).apply {
                        action = ACTION_WIDGET_CLOCK_IN
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            views.setOnClickPendingIntent(R.id.widget_action_button, actionPendingIntent)

            // Action button styling & label
            val buttonBg = if (isActive) R.drawable.widget_btn_clock_out else R.drawable.widget_btn_clock_in
            views.setInt(R.id.widget_action_button, "setBackgroundResource", buttonBg)
            views.setTextColor(
                R.id.widget_action_button,
                if (isActive) clockOutTextColor else onPrimaryColor
            )
            val buttonLabel = when {
                tier == WidgetSizeTier.COMPACT && isActive ->
                    context.getString(R.string.widget_action_clock_out_short)
                tier == WidgetSizeTier.COMPACT ->
                    context.getString(R.string.widget_action_clock_in_short)
                isActive ->
                    context.getString(R.string.action_clock_out)
                else ->
                    context.getString(R.string.action_clock_in)
            }
            views.setTextViewText(R.id.widget_action_button, buttonLabel)

            // Status dot & label
            views.setImageViewResource(
                R.id.widget_status_dot,
                if (isActive) R.drawable.widget_dot_active else R.drawable.widget_dot_idle
            )
            val statusText = if (activeSession != null) {
                context.getString(
                    R.string.widget_status_running_since,
                    DateTimeUtils.formatClockTimeMillis(activeSession.startedAtMillis)
                )
            } else if (tier == WidgetSizeTier.COMPACT) {
                context.getString(R.string.widget_balance_caption)
            } else {
                context.getString(R.string.widget_status_ready)
            }
            views.setTextViewText(R.id.widget_status_label, statusText)
            views.setTextColor(
                R.id.widget_status_label,
                if (isActive) activeAccent else secondaryText
            )

            // Chronometer & balance per size tier
            if (activeSession != null) {
                val base = calculateChronometerBase(activeSession.startedAtMillis)
                views.setChronometer(R.id.widget_chronometer, base, null, true)
                views.setViewVisibility(R.id.widget_chronometer, View.VISIBLE)
            } else {
                views.setChronometer(R.id.widget_chronometer, SystemClock.elapsedRealtime(), null, false)
                views.setViewVisibility(R.id.widget_chronometer, View.GONE)
            }

            when (tier) {
                WidgetSizeTier.COMPACT -> {
                    views.setTextViewText(R.id.widget_balance_value, balanceText)
                    views.setViewVisibility(
                        R.id.widget_balance_value,
                        if (isActive) View.GONE else View.VISIBLE
                    )
                }

                WidgetSizeTier.MEDIUM -> {
                    views.setViewVisibility(
                        R.id.widget_idle_label,
                        if (isActive) View.GONE else View.VISIBLE
                    )
                    if (isActive) {
                        views.setTextViewText(
                            R.id.widget_balance_value,
                            "${context.getString(R.string.widget_balance_caption)}: $balanceText"
                        )
                        views.setTextViewTextSize(R.id.widget_balance_value, TypedValue.COMPLEX_UNIT_SP, 12.5f)
                        views.setTextColor(R.id.widget_balance_value, secondaryText)
                    } else {
                        views.setTextViewText(R.id.widget_balance_value, balanceText)
                        views.setTextViewTextSize(R.id.widget_balance_value, TypedValue.COMPLEX_UNIT_SP, 19f)
                        views.setTextColor(R.id.widget_balance_value, primaryText)
                    }
                }

                WidgetSizeTier.LARGE -> {
                    views.setInt(
                        R.id.widget_status_badge,
                        "setBackgroundResource",
                        if (isActive) R.drawable.widget_badge_active else R.drawable.widget_badge_idle
                    )
                    views.setViewVisibility(
                        R.id.widget_idle_timer,
                        if (isActive) View.GONE else View.VISIBLE
                    )
                    views.setTextViewText(R.id.widget_balance_value, balanceText)
                }
            }

            return views
        }
    }
}
