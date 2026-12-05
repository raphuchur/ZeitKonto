package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.ZeitKontoDatabase
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.repository.TimeTrackerRepository
import com.example.ui.TimeTrackerViewModel
import com.example.ui.ZeitKontoApp
import com.example.ui.backup.AutoBackupViewModel
import com.example.ui.update.AppUpdateViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContext = applicationContext
        val database = ZeitKontoDatabase.getInstance(appContext)
        val preferences = AppPreferencesRepository(appContext)
        val repository = TimeTrackerRepository(
            dao = database.timeEntryDao(),
            preferences = preferences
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
                autoBackupViewModel = autoBackupViewModel
            )
        }
    }
}
