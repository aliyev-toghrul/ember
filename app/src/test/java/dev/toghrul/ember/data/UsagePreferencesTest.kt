package dev.toghrul.ember.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class UsagePreferencesTest {
    @Test fun sourceAndConsentSurviveReopeningWithoutPersistingUsageReadings() {
        val app=ApplicationProvider.getApplicationContext<Context>()
        val first=AndroidUsagePreferences(app);val original=first.read()
        assertFalse(original.enabled);assertTrue(original.deviceId.isNotBlank())
        first.write(original.copy(enabled=true,consentStartMs=12000,collectionEpochId="epoch",generation=3,readFloorMs=4000,awaitingAccess=true))
        val restored=AndroidUsagePreferences(app).read()
        assertEquals(original.deviceId,restored.deviceId);assertTrue(restored.enabled)
        assertEquals(12000L,restored.consentStartMs);assertEquals(4000L,restored.readFloorMs)
        assertEquals("epoch",restored.collectionEpochId);assertEquals(3L,restored.generation);assertTrue(restored.awaitingAccess)
    }
}
