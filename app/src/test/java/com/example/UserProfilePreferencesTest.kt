package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ThemeMode
import com.example.data.preferences.AppPreferencesRepository
import com.example.data.preferences.UserProfile
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UserProfilePreferencesTest {

    @Test
    fun userProfile_optionalSkipSaveClearAndRestoreFlowWorks() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = AppPreferencesRepository(context)

        val initial = repo.getSnapshot()
        assertFalse(initial.profilePromptShown)
        assertFalse(initial.userProfile.hasAnyData)

        // Skipping marks prompt as shown without requiring any input
        repo.markProfilePromptShown()
        val afterSkip = repo.getSnapshot()
        assertTrue(afterSkip.profilePromptShown)
        assertFalse(afterSkip.userProfile.hasAnyData)

        // Saving trims fields and keeps prompt dismissed
        repo.setUserProfile(
            name = "  Max Mustermann  ",
            company = " Muster GmbH ",
            department = " Entwicklung "
        )
        val afterSave = repo.getSnapshot()
        assertTrue(afterSave.profilePromptShown)
        assertTrue(afterSave.userProfile.hasAnyData)
        assertEquals("Max Mustermann", afterSave.userProfile.name)
        assertEquals("Muster GmbH", afterSave.userProfile.company)
        assertEquals("Entwicklung", afterSave.userProfile.department)
        assertEquals("Max Mustermann · Muster GmbH · Entwicklung", afterSave.userProfile.summaryLine())

        // Clearing removes all optional values cleanly
        repo.setUserProfile("", "", "")
        val afterClear = repo.getSnapshot()
        assertTrue(afterClear.profilePromptShown)
        assertFalse(afterClear.userProfile.hasAnyData)

        // Restoring settings from backup restores optional profile
        repo.applyRestoredSettings(
            defaultSdMinutes = 480,
            defaultBreakMinutes = 30,
            themeMode = ThemeMode.DARK,
            activeSession = null,
            userProfile = UserProfile(name = "Erika Musterfrau", company = "Beispiel AG", department = "")
        )
        val afterRestore = repo.getSnapshot()
        assertEquals("Erika Musterfrau", afterRestore.userProfile.name)
        assertEquals("Beispiel AG", afterRestore.userProfile.company)
        assertEquals("", afterRestore.userProfile.department)
        assertEquals("Erika Musterfrau · Beispiel AG", afterRestore.userProfile.summaryLine())
    }
}
