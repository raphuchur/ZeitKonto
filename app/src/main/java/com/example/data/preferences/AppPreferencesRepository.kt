package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.ThemeMode
import com.example.data.update.AppUpdateManager
import com.example.util.AutoClockOutPolicy
import com.example.util.BreakPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.zeitKontoDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "zeitkonto_prefs"
)

data class ActiveClockSession(
    val startedAtMillis: Long,
    val note: String = ""
)

data class PendingAutoClockOut(
    val startedAtMillis: Long,
    val autoEndedAtMillis: Long,
    val note: String = ""
)

data class UserProfile(
    val name: String = "",
    val company: String = "",
    val department: String = ""
) {
    val hasAnyData: Boolean
        get() = name.isNotBlank() || company.isNotBlank() || department.isNotBlank()

    fun summaryLine(): String = listOf(name, company, department)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString(" · ")
}

data class AppPreferences(
    val activeSession: ActiveClockSession? = null,
    val pendingAutoClockOut: PendingAutoClockOut? = null,
    val defaultSdMinutes: Int = 450, // 7,5 Stunden
    val defaultBreakMinutes: Int = BreakPolicy.AUTO_STATUTORY_BREAK,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val clockNotificationEnabled: Boolean = true,
    val lastBackupMillis: Long? = null,
    val autoUpdateCheckEnabled: Boolean = true,
    val autoUpdateIntervalMinutes: Int = AppUpdateManager.DEFAULT_AUTO_UPDATE_INTERVAL_MINUTES,
    val lastUpdateCheckMillis: Long? = null,
    val dismissedUpdateVersion: String? = null,
    val autoBackupEnabled: Boolean = false,
    val autoBackupTreeUri: String? = null,
    val autoBackupFolderLabel: String? = null,
    val lastAutoBackupMillis: Long? = null,
    val lastAutoBackupCount: Int = 0,
    val userProfile: UserProfile = UserProfile(),
    val profilePromptShown: Boolean = false
)

class AppPreferencesRepository(private val context: Context) {

    private object Keys {
        val ACTIVE_START_MILLIS = longPreferencesKey("active_session_start_millis")
        val ACTIVE_NOTE = stringPreferencesKey("active_session_note")
        val PENDING_AUTO_CLOCK_OUT_START_MILLIS = longPreferencesKey("pending_auto_clock_out_start_millis")
        val PENDING_AUTO_CLOCK_OUT_END_MILLIS = longPreferencesKey("pending_auto_clock_out_end_millis")
        val PENDING_AUTO_CLOCK_OUT_NOTE = stringPreferencesKey("pending_auto_clock_out_note")
        val DEFAULT_SD_MINUTES = intPreferencesKey("default_sd_minutes")
        val DEFAULT_BREAK_MINUTES = intPreferencesKey("default_break_minutes")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CLOCK_NOTIFICATION_ENABLED = booleanPreferencesKey("clock_notification_enabled")
        val LAST_BACKUP_MILLIS = longPreferencesKey("last_backup_millis")
        val AUTO_UPDATE_CHECK_ENABLED = booleanPreferencesKey("auto_update_check_enabled")
        val AUTO_UPDATE_INTERVAL_MINUTES = intPreferencesKey("auto_update_interval_minutes")
        val LAST_UPDATE_CHECK_MILLIS = longPreferencesKey("last_update_check_millis")
        val DISMISSED_UPDATE_VERSION = stringPreferencesKey("dismissed_update_version")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val AUTO_BACKUP_TREE_URI = stringPreferencesKey("auto_backup_tree_uri")
        val AUTO_BACKUP_FOLDER_LABEL = stringPreferencesKey("auto_backup_folder_label")
        val LAST_AUTO_BACKUP_MILLIS = longPreferencesKey("last_auto_backup_millis")
        val LAST_AUTO_BACKUP_COUNT = intPreferencesKey("last_auto_backup_count")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
        val PROFILE_COMPANY = stringPreferencesKey("profile_company")
        val PROFILE_DEPARTMENT = stringPreferencesKey("profile_department")
        val PROFILE_PROMPT_SHOWN = booleanPreferencesKey("profile_prompt_shown")
    }

    val preferencesFlow: Flow<AppPreferences> = context.zeitKontoDataStore.data.map { prefs ->
        val activeStart = prefs[Keys.ACTIVE_START_MILLIS]
        val pendingAutoStart = prefs[Keys.PENDING_AUTO_CLOCK_OUT_START_MILLIS]
        val pendingAutoEnd = prefs[Keys.PENDING_AUTO_CLOCK_OUT_END_MILLIS]
        AppPreferences(
            activeSession = activeStart?.let {
                ActiveClockSession(
                    startedAtMillis = it,
                    note = prefs[Keys.ACTIVE_NOTE].orEmpty()
                )
            },
            pendingAutoClockOut = if (pendingAutoStart != null && pendingAutoEnd != null) {
                PendingAutoClockOut(
                    startedAtMillis = pendingAutoStart,
                    autoEndedAtMillis = pendingAutoEnd,
                    note = prefs[Keys.PENDING_AUTO_CLOCK_OUT_NOTE].orEmpty()
                )
            } else {
                null
            },
            defaultSdMinutes = (prefs[Keys.DEFAULT_SD_MINUTES] ?: 450).coerceIn(15, 1440),
            defaultBreakMinutes = BreakPolicy.sanitizeSetting(
                prefs[Keys.DEFAULT_BREAK_MINUTES] ?: BreakPolicy.AUTO_STATUTORY_BREAK
            ),
            themeMode = ThemeMode.fromStorage(prefs[Keys.THEME_MODE]),
            clockNotificationEnabled = prefs[Keys.CLOCK_NOTIFICATION_ENABLED] ?: true,
            lastBackupMillis = prefs[Keys.LAST_BACKUP_MILLIS],
            autoUpdateCheckEnabled = prefs[Keys.AUTO_UPDATE_CHECK_ENABLED] ?: true,
            autoUpdateIntervalMinutes = AppUpdateManager.sanitizeUpdateIntervalMinutes(
                prefs[Keys.AUTO_UPDATE_INTERVAL_MINUTES]
                    ?: AppUpdateManager.DEFAULT_AUTO_UPDATE_INTERVAL_MINUTES
            ),
            lastUpdateCheckMillis = prefs[Keys.LAST_UPDATE_CHECK_MILLIS],
            dismissedUpdateVersion = prefs[Keys.DISMISSED_UPDATE_VERSION],
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: false,
            autoBackupTreeUri = prefs[Keys.AUTO_BACKUP_TREE_URI],
            autoBackupFolderLabel = prefs[Keys.AUTO_BACKUP_FOLDER_LABEL],
            lastAutoBackupMillis = prefs[Keys.LAST_AUTO_BACKUP_MILLIS],
            lastAutoBackupCount = (prefs[Keys.LAST_AUTO_BACKUP_COUNT] ?: 0).coerceAtLeast(0),
            userProfile = UserProfile(
                name = prefs[Keys.PROFILE_NAME].orEmpty(),
                company = prefs[Keys.PROFILE_COMPANY].orEmpty(),
                department = prefs[Keys.PROFILE_DEPARTMENT].orEmpty()
            ),
            profilePromptShown = prefs[Keys.PROFILE_PROMPT_SHOWN] ?: false
        )
    }

    suspend fun getSnapshot(): AppPreferences = preferencesFlow.first()

    suspend fun startActiveSession(startedAtMillis: Long, note: String = "") {
        context.zeitKontoDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_START_MILLIS] = startedAtMillis
            prefs[Keys.ACTIVE_NOTE] = note
        }
    }

    suspend fun updateActiveSessionNote(note: String) {
        context.zeitKontoDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_NOTE] = note
        }
    }

    suspend fun clearActiveSession() {
        context.zeitKontoDataStore.edit { prefs ->
            prefs.remove(Keys.ACTIVE_START_MILLIS)
            prefs.remove(Keys.ACTIVE_NOTE)
        }
    }

    /**
     * Atomically transitions an active session that has reached or exceeded 10h 45m into
     * a pending auto-clock-out awaiting user confirmation on next app open.
     * Returns the newly created [PendingAutoClockOut] only when the transition happened here.
     */
    suspend fun completeActiveSessionAsAutoClockOutIfExpired(
        nowMillis: Long = System.currentTimeMillis()
    ): PendingAutoClockOut? {
        var triggered: PendingAutoClockOut? = null
        context.zeitKontoDataStore.edit { prefs ->
            val activeStart = prefs[Keys.ACTIVE_START_MILLIS] ?: return@edit
            if (!AutoClockOutPolicy.isExpired(activeStart, nowMillis)) return@edit
            val autoEnd = AutoClockOutPolicy.computeAutoEndMillis(activeStart)
            val activeNote = prefs[Keys.ACTIVE_NOTE].orEmpty()

            prefs.remove(Keys.ACTIVE_START_MILLIS)
            prefs.remove(Keys.ACTIVE_NOTE)
            prefs[Keys.PENDING_AUTO_CLOCK_OUT_START_MILLIS] = activeStart
            prefs[Keys.PENDING_AUTO_CLOCK_OUT_END_MILLIS] = autoEnd
            prefs[Keys.PENDING_AUTO_CLOCK_OUT_NOTE] = activeNote

            triggered = PendingAutoClockOut(
                startedAtMillis = activeStart,
                autoEndedAtMillis = autoEnd,
                note = activeNote
            )
        }
        return triggered
    }

    suspend fun clearPendingAutoClockOut() {
        context.zeitKontoDataStore.edit { prefs ->
            prefs.remove(Keys.PENDING_AUTO_CLOCK_OUT_START_MILLIS)
            prefs.remove(Keys.PENDING_AUTO_CLOCK_OUT_END_MILLIS)
            prefs.remove(Keys.PENDING_AUTO_CLOCK_OUT_NOTE)
        }
    }

    suspend fun setDefaultSdMinutes(minutes: Int) {
        context.zeitKontoDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_SD_MINUTES] = minutes.coerceIn(15, 1440)
        }
    }

    suspend fun setDefaultBreakMinutes(minutes: Int) {
        context.zeitKontoDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_BREAK_MINUTES] = BreakPolicy.sanitizeSetting(minutes)
        }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        context.zeitKontoDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.storageValue
        }
    }

    suspend fun setClockNotificationEnabled(enabled: Boolean) {
        context.zeitKontoDataStore.edit { prefs ->
            prefs[Keys.CLOCK_NOTIFICATION_ENABLED] = enabled
        }
    }

    suspend fun setLastBackupMillis(millis: Long) {
        context.zeitKontoDataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP_MILLIS] = millis
        }
    }

    suspend fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        context.zeitKontoDataStore.edit { prefs ->
            prefs[Keys.AUTO_UPDATE_CHECK_ENABLED] = enabled
        }
    }

    suspend fun setAutoUpdateIntervalMinutes(minutes: Int) {
        context.zeitKontoDataStore.edit { prefs ->
            prefs[Keys.AUTO_UPDATE_INTERVAL_MINUTES] =
                AppUpdateManager.sanitizeUpdateIntervalMinutes(minutes)
        }
    }

    suspend fun setLastUpdateCheckMillis(millis: Long) {
        context.zeitKontoDataStore.edit { prefs ->
            prefs[Keys.LAST_UPDATE_CHECK_MILLIS] = millis
        }
    }

    suspend fun setDismissedUpdateVersion(version: String?) {
        context.zeitKontoDataStore.edit { prefs ->
            if (version.isNullOrBlank()) {
                prefs.remove(Keys.DISMISSED_UPDATE_VERSION)
            } else {
                prefs[Keys.DISMISSED_UPDATE_VERSION] = version
            }
        }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.zeitKontoDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_ENABLED] = enabled
        }
    }

    suspend fun setAutoBackupFolder(treeUri: String, folderLabel: String, enable: Boolean = true) {
        context.zeitKontoDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_TREE_URI] = treeUri
            prefs[Keys.AUTO_BACKUP_FOLDER_LABEL] = folderLabel
            prefs[Keys.AUTO_BACKUP_ENABLED] = enable
        }
    }

    suspend fun clearAutoBackupFolder() {
        context.zeitKontoDataStore.edit { prefs ->
            prefs.remove(Keys.AUTO_BACKUP_TREE_URI)
            prefs.remove(Keys.AUTO_BACKUP_FOLDER_LABEL)
            prefs[Keys.AUTO_BACKUP_ENABLED] = false
            prefs[Keys.LAST_AUTO_BACKUP_COUNT] = 0
        }
    }

    suspend fun recordAutoBackupResult(timestampMillis: Long, keptCount: Int) {
        context.zeitKontoDataStore.edit { prefs ->
            prefs[Keys.LAST_AUTO_BACKUP_MILLIS] = timestampMillis
            prefs[Keys.LAST_AUTO_BACKUP_COUNT] = keptCount.coerceAtLeast(0)
            prefs[Keys.LAST_BACKUP_MILLIS] = timestampMillis
        }
    }

    suspend fun setUserProfile(name: String, company: String, department: String) {
        context.zeitKontoDataStore.edit { prefs ->
            prefs[Keys.PROFILE_NAME] = name.trim().take(120)
            prefs[Keys.PROFILE_COMPANY] = company.trim().take(120)
            prefs[Keys.PROFILE_DEPARTMENT] = department.trim().take(120)
            prefs[Keys.PROFILE_PROMPT_SHOWN] = true
        }
    }

    suspend fun markProfilePromptShown() {
        context.zeitKontoDataStore.edit { prefs ->
            prefs[Keys.PROFILE_PROMPT_SHOWN] = true
        }
    }

    suspend fun applyRestoredSettings(
        defaultSdMinutes: Int,
        defaultBreakMinutes: Int,
        themeMode: ThemeMode,
        activeSession: ActiveClockSession?,
        userProfile: UserProfile? = null
    ) {
        context.zeitKontoDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_SD_MINUTES] = defaultSdMinutes.coerceIn(15, 1440)
            prefs[Keys.DEFAULT_BREAK_MINUTES] = BreakPolicy.sanitizeSetting(defaultBreakMinutes)
            prefs[Keys.THEME_MODE] = themeMode.storageValue
            if (activeSession != null) {
                prefs[Keys.ACTIVE_START_MILLIS] = activeSession.startedAtMillis
                prefs[Keys.ACTIVE_NOTE] = activeSession.note
            } else {
                prefs.remove(Keys.ACTIVE_START_MILLIS)
                prefs.remove(Keys.ACTIVE_NOTE)
            }
            prefs.remove(Keys.PENDING_AUTO_CLOCK_OUT_START_MILLIS)
            prefs.remove(Keys.PENDING_AUTO_CLOCK_OUT_END_MILLIS)
            prefs.remove(Keys.PENDING_AUTO_CLOCK_OUT_NOTE)
            if (userProfile != null) {
                prefs[Keys.PROFILE_NAME] = userProfile.name.trim().take(120)
                prefs[Keys.PROFILE_COMPANY] = userProfile.company.trim().take(120)
                prefs[Keys.PROFILE_DEPARTMENT] = userProfile.department.trim().take(120)
                if (userProfile.hasAnyData) {
                    prefs[Keys.PROFILE_PROMPT_SHOWN] = true
                }
            }
        }
    }
}
