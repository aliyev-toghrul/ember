package dev.toghrul.ember.reminders

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.toghrul.ember.domain.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28])
class NotificationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    @Test fun countdownUsesNativeChronometerAndTimeoutWithoutLeakingNotes() {
        val s=SessionRecord("s","t",startedAtMs=1000,segmentElapsedMs=0,bootCount=1,deadlineWallMs=3001000,note="Private notebook text")
        val n=EmberNotifications(context).timerNotification(s,TaskRecord("t","ML"),ClockReading(1000,0,1))
        assertTrue(n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertEquals(3_000_000L,n.timeoutAfter)
        assertEquals(Notification.VISIBILITY_PRIVATE,n.visibility)
        assertFalse(n.extras.toString().contains("Private notebook text"))
        assertEquals(1,n.actions.size)
    }
    @Test fun pausedTimerHasNoRunningChronometer() {
        val s=SessionRecord("s","t",status=SessionStatus.PAUSED,startedAtMs=1000)
        val n=EmberNotifications(context).timerNotification(s,TaskRecord("t","ML"),ClockReading(1000,0,1))
        assertFalse(n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertEquals(0L,n.timeoutAfter)
    }
    @Test fun testAlertUsesRealEndChannel() {
        val service=EmberNotifications(context)
        service.sendTestEndAlert()
        val mgr=context.getSystemService(NotificationManager::class.java)
        val n=mgr.activeNotifications.first { it.id==EmberNotifications.TEST_ID }.notification
        assertEquals(EmberNotifications.END_CHANNEL,n.channelId)
        assertEquals("Test alert",n.extras.getString(Notification.EXTRA_TITLE))
    }
}
