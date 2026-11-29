package dev.toghrul.ember.reminders

import android.Manifest
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import dev.toghrul.ember.MainActivity
import dev.toghrul.ember.R
import dev.toghrul.ember.domain.*
import java.util.Locale

fun formatTimer(ms: Long): String = String.format(Locale.ENGLISH, "%02d:%02d", (ms + 999) / 60_000, ((ms + 999) / 1000) % 60)

class EmberNotifications(private val context: Context) {
    val manager: NotificationManager = context.getSystemService(NotificationManager::class.java)
    init {
        manager.createNotificationChannel(NotificationChannel(TIMER_CHANNEL, "Running timer", NotificationManager.IMPORTANCE_LOW).apply { setSound(null,null) })
        for ((id,name) in listOf(REMINDER_CHANNEL to "Task reminders", END_CHANNEL to "Session finished")) {
            manager.createNotificationChannel(NotificationChannel(id,name,NotificationManager.IMPORTANCE_DEFAULT).apply {
                enableVibration(true); vibrationPattern = longArrayOf(0,180,100,180)
            })
        }
    }
    fun canPost(): Boolean = manager.areNotificationsEnabled() && (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    fun channelEnabled(id: String): Boolean = canPost() && manager.getNotificationChannel(id)?.importance != NotificationManager.IMPORTANCE_NONE
    private fun base(channel: String) = Notification.Builder(context, channel).setSmallIcon(R.drawable.ic_ember_glyph)
        .setVisibility(Notification.VISIBILITY_PRIVATE).setColor(0xFFFF743E.toInt())
    private fun open(sessionId: String? = null, taskId: String? = null, revision: String? = null, day: String? = null): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .setData(Uri.parse("ember://open/${sessionId ?: taskId ?: "home"}/${revision ?: "view"}"))
            .putExtra("sessionId",sessionId).putExtra("taskId",taskId)
        if (revision != null) intent.putExtra("startRevision",revision).putExtra("reminderDay",day)
        return PendingIntent.getActivity(context,0,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
    private fun timerAction(s: SessionRecord): PendingIntent {
        val action = if (s.status == SessionStatus.PAUSED) "RESUME" else "PAUSE"
        val i = Intent(context,EmberActionReceiver::class.java).setAction(action)
            .setData(Uri.parse("ember://action/${s.id}/${s.generation}/$action"))
            .putExtra("sessionId",s.id).putExtra("generation",s.generation)
        return PendingIntent.getBroadcast(context,0,i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
    fun timerNotification(s: SessionRecord, task: TaskRecord, now: ClockReading): Notification {
        val remaining = remainingMillis(s, now)
        val running = s.status == SessionStatus.RUNNING
        val stopwatch = s.timingMode == TimingMode.OPEN_STOPWATCH
        val b = base(TIMER_CHANNEL).setContentTitle(task.name)
            .setContentText("${if (s.kind == SessionKind.BREAK) "Break" else "Focus"} · ${if (running) "In progress" else "Paused · ${formatTimer(if (stopwatch) elapsedMillis(s, now) else remaining)}"}")
            .setContentIntent(open(sessionId=s.id)).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(Notification.Action.Builder(null, if(running) "Pause" else "Resume",timerAction(s)).build())
        if (running && stopwatch) b.setWhen(now.wallMs - elapsedMillis(s, now)).setUsesChronometer(true)
        else if (running && remaining > 0) b.setWhen(now.wallMs+remaining).setUsesChronometer(true).setChronometerCountDown(true).setTimeoutAfter(remaining)
        return b.build()
    }
    fun showTimer(s: SessionRecord?, task: TaskRecord?, now: ClockReading) {
        if (s == null || task == null) manager.cancel(TIMER_ID)
        else post(null,TIMER_ID,timerNotification(s,task,now))
    }
    fun finished(s: SessionRecord, task: TaskRecord) = post("session:${s.id}",END_ID,base(END_CHANNEL)
        .setContentTitle(if(s.kind == SessionKind.BREAK) "Break finished" else "Focus finished")
        .setContentText("${task.name} · Open to review").setContentIntent(open(sessionId=s.id)).setAutoCancel(true).build())
    fun reminder(task: TaskRecord,p: TaskPreferencesRecord,day: String) {
        val skip=Intent(context,EmberActionReceiver::class.java).setAction("SKIP")
            .setData(Uri.parse("ember://skip/${task.id}/${p.revision}/$day"))
            .putExtra("taskId",task.id).putExtra("revision",p.revision).putExtra("day",day)
        post("reminder:${task.id}",REMINDER_ID,base(REMINDER_CHANNEL).setContentTitle(task.name)
            .setContentText("Ready for ${p.focusMinutes} minutes of focus?").setContentIntent(open(taskId=task.id)).setAutoCancel(true)
            .addAction(Notification.Action.Builder(null,"Start session",open(taskId=task.id,revision=p.revision,day=day)).build())
            .addAction(Notification.Action.Builder(null,"Skip today",PendingIntent.getBroadcast(context,0,skip,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)).build()).build())
    }
    fun sendTestEndAlert(): Boolean = post(null,TEST_ID,base(END_CHANNEL).setContentTitle("Test alert")
        .setContentText("This checks sound and vibration. Test screen-off delivery with a real session.").setAutoCancel(true).build())
    fun post(tag: String?,id: Int,n: Notification): Boolean {
        if (!canPost()) return false
        return try { manager.notify(tag,id,n); true } catch (_: SecurityException) { false }
    }
    companion object {
        const val TIMER_CHANNEL="focus_timer"
        const val REMINDER_CHANNEL="task_reminders"
        const val END_CHANNEL="session_end"
        const val TIMER_ID=1001
        const val END_ID=1002
        const val REMINDER_ID=1003
        const val TEST_ID=1004
    }
}
