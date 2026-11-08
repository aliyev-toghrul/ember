package dev.toghrul.ember.reminders

import dev.toghrul.ember.domain.*
import org.junit.Assert.*
import org.junit.Test

class DeliveryPolicyTest {
    @Test fun exactPermissionDenialAndRevocationUseSafeFallback() {
        assertEquals(AlarmMode.INEXACT, alarmMode(34,false))
        assertEquals(AlarmMode.EXACT, alarmMode(34,true))
        assertEquals(AlarmMode.EXACT, alarmMode(28,false))
    }
    @Test fun recoveryDoesNotReplayMissedAlertsAndAlarmHasSixtyMinuteLimit() {
        assertFalse(shouldAlert(ReconcileReason.BOOT,1000,2000))
        assertFalse(shouldAlert(ReconcileReason.LAUNCH,1000,2000))
        assertTrue(shouldAlert(ReconcileReason.ALARM,1000,3601000))
        assertFalse(shouldAlert(ReconcileReason.ALARM,1000,3601001))
    }
}
