package dev.toghrul.ember.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class FocusAppearancePreferencesTest {
    @Test fun nightIsDefaultAndAnExplicitChoiceSurvivesReopening() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appearance = FocusAppearancePreferences(context)
        assertTrue(appearance.isNight())
        appearance.setNight(false)
        assertFalse(FocusAppearancePreferences(context).isNight())
        appearance.setNight(true)
        assertTrue(FocusAppearancePreferences(context).isNight())
    }

    @Test fun changingAtmosphereDoesNotChangeTrackingConsentOrSourceIdentity() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val usage = AndroidUsagePreferences(context)
        val before = usage.read().copy(enabled = true, consentStartMs = 1234, collectionEpochId = "consent")
        usage.write(before)
        FocusAppearancePreferences(context).setNight(false)
        assertEquals(before, AndroidUsagePreferences(context).read())
    }
}
