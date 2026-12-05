package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.ZeitKontoDatabase
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.repository.TimeTrackerRepository
import com.example.notification.ClockNotificationManager
import com.example.sync.ClockSystemSync
import com.example.ui.TimeTrackerViewModel
import com.example.ui.ZeitKontoApp
import com.example.ui.backup.AutoBackupViewModel
import com.example.ui.update.AppUpdateViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainActivity : ComponentActivity() {

    private val externalClockOutTriggerFlow = MutableStateFlow<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContext = applicationContext
        ClockNotificationManager.ensureChannel(appContext)

        if (savedInstanceState == null) {
            handleLaunchIntent(intent)
        }

        val database = ZeitKontoDatabase.getInstance(appContext)
        val preferences = AppPreferencesRepository(appContext)
        val repository = TimeTrackerRepository(
            dao = database.timeEntryDao(),
            preferences = preferences,
            onClockDataMutated = { ClockSystemSync.syncAll(appContext) }
        )

        setContent {
            val viewModel: TimeTrackerViewModel = viewModel(
                factory = TimeTrackerViewModel.Factory(repository)
            )
            val updateViewModel: AppUpdateViewModel = viewModel(
                factory = AppUpdateViewModel.Factory(repository)
            )
            val autoBackupViewModel: AutoBackupViewModel = viewModel(
                factory = AutoBackupViewModel.Factory(appContext, repository)
            )
            ZeitKontoApp(
                viewModel = viewModel,
                updateViewModel = updateViewModel,
                autoBackupViewModel = autoBackupViewModel,
                externalClockOutTrigger = externalClockOutTriggerFlow.asStateFlow(),
                onConsumeExternalClockOutTrigger = { externalClockOutTriggerFlow.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        val shouldOpenClockOut = intent.action == ACTION_OPEN_CLOCK_OUT ||
            intent.getBooleanExtra(EXTRA_OPEN_CLOCK_OUT, false)
        if (shouldOpenClockOut) {
            externalClockOutTriggerFlow.value = System.currentTimeMillis()
            intent.removeExtra(EXTRA_OPEN_CLOCK_OUT)
            intent.action = ACTION_OPEN_APP
        }
    }

    companion object {
        const val ACTION_OPEN_APP = "com.example.action.OPEN_APP"
        const val ACTION_OPEN_CLOCK_OUT = "com.example.action.OPEN_CLOCK_OUT"
        const val EXTRA_OPEN_CLOCK_OUT = "com.example.extra.OPEN_CLOCK_OUT"

        fun buildLaunchIntent(context: Context, openClockOut: Boolean): Intent {
            return Intent(context, MainActivity::class.java).apply {
                action = if (openClockOut) ACTION_OPEN_CLOCK_OUT else ACTION_OPEN_APP
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_CLOCK_OUT, openClockOut)
            }
        }
    }
}
