package dev.toghrul.ember.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import dev.toghrul.ember.domain.ClockReading

enum class AlarmMode { EXACT, INEXACT }
enum class ReconcileReason { MUTATION, ALARM, LAUNCH, BOOT, TIME_CHANGED, CAPABILITY_CHANGED }
fun alarmMode(sdk: Int, granted: Boolean) = if (sdk < 31 || granted) AlarmMode.EXACT else AlarmMode.INEXACT
fun shouldAlert(reason: ReconcileReason, dueMs: Long, nowMs: Long): Boolean =
    reason in listOf(ReconcileReason.ALARM, ReconcileReason.MUTATION) && nowMs - dueMs in 0..3_600_000L

class AlarmScheduler(private val context: Context) {
    private val manager = context.getSystemService(AlarmManager::class.java)
    fun exactAllowed(): Boolean = Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()
    fun reconcile(nextDeadlineWallMs: Long?, now: ClockReading) {
        val pending = PendingIntent.getBroadcast(context, 40, Intent(context, EmberAlarmReceiver::class.java).setAction(ACTION_ALARM), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        manager.cancel(pending)
        if (nextDeadlineWallMs == null) return
        val at = nextDeadlineWallMs.coerceAtLeast(now.wallMs + 50)
        try {
            if (alarmMode(Build.VERSION.SDK_INT, exactAllowed()) == AlarmMode.EXACT) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } catch (_: SecurityException) { manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending) }
    }
    companion object { const val ACTION_ALARM = "dev.toghrul.ember.ALARM" }
}
