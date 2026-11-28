package dev.toghrul.ember.reminders

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.room.withTransaction
import dev.toghrul.ember.data.*
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.withLock
import java.time.*
import java.util.UUID

object EmberRuntime {
    suspend fun reconcile(context: Context,store: EmberStore = EmberStore.get(context),reason: ReconcileReason) =
        store.mutex.withLock { reconcileLocked(context,store,reason) }

    internal suspend fun reconcileLocked(context: Context,store: EmberStore,reason: ReconcileReason) {
        val now=store.clock()
        val date=store.date(now)
        val zone=ZoneId.systemDefault()
        val notifications=EmberNotifications(context)
        val finished=mutableListOf<SessionRecord>()
        val reminders=mutableListOf<Pair<TaskRecord,TaskPreferencesRecord>>()
        val recovery=reason in listOf(ReconcileReason.BOOT,ReconcileReason.TIME_CHANGED,ReconcileReason.LAUNCH,ReconcileReason.CAPABILITY_CHANGED)
        store.db.withTransaction {
            val dao=store.dao
            for(s in dao.sessions()) {
                if(s.status==SessionStatus.RUNNING) {
                    if(s.timingMode==TimingMode.OPEN_STOPWATCH) {
                        dao.saveSession(s.copy(activeDurationMs=elapsedMillis(s,now),segmentElapsedMs=now.elapsedMs,bootCount=now.bootCount,deadlineWallMs=now.wallMs))
                        continue
                    }
                    val left=remainingMillis(s,now)
                    if(left==0L) store.endSession(s,SessionStatus.FINISHED,now,minOf(now.wallMs,s.deadlineWallMs ?: now.wallMs))
                    else dao.saveSession(s.copy(remainingMs=left,segmentElapsedMs=now.elapsedMs,bootCount=now.bootCount,deadlineWallMs=now.wallMs+left))
                }
            }
            for(s in dao.sessions().filter{it.status==SessionStatus.FINISHED && !it.alertClaimed}) {
                dao.saveSession(s.copy(alertClaimed=true))
                if(shouldAlert(reason,s.deadlineWallMs ?: now.wallMs,now.wallMs)) finished+=s
            }
            val tasks=dao.tasks().associateBy{it.id}
            val completions=dao.completions()
            val focusing=dao.sessions().any{it.activeSlot!=null && it.kind==SessionKind.FOCUS}
            for(original in dao.preferences()) {
                val task=tasks[original.taskId] ?: continue
                var p=original
                if(!p.reminderEnabled || task.archived || p.reminderMinuteOfDay==null) {
                    if(p.nextReminderAtMs!=null || p.followUpAtMs!=null) dao.savePreferences(p.copy(nextReminderAtMs=null,followUpAtMs=null))
                    continue
                }
                fun future()=nextReminder(LocalTime.ofSecondOfDay(p.reminderMinuteOfDay!!.toLong()*60),Instant.ofEpochMilli(now.wallMs),zone).toEpochMilli()
                val primaryDue=p.nextReminderAtMs?.let{it<=now.wallMs}==true
                val followDue=p.followUpAtMs?.let{it<=now.wallMs}==true
                if(p.nextReminderAtMs==null || recovery) {
                    val keepFutureFollowup = reason != ReconcileReason.TIME_CHANGED && p.followUpAtMs?.let { it > now.wallMs } == true && p.deliveryDate == date
                    p=p.copy(nextReminderAtMs=future(),followUpAtMs=if(keepFutureFollowup) p.followUpAtMs else null)
                } else if(primaryDue || followDue) {
                    val due=if(primaryDue) p.nextReminderAtMs!! else p.followUpAtMs!!
                    val completed=completions.any{it.taskId==p.taskId && it.date==date}
                    val originatingDay = if(primaryDue) Instant.ofEpochMilli(due).atZone(zone).toLocalDate().toString() else p.deliveryDate
                    val eligible=originatingDay == date && reminderEligible(p,date,completed,task.archived,focusing) && (primaryDue || p.deliveredCount == 1)
                    p=p.copy(nextReminderAtMs=if(primaryDue) future() else p.nextReminderAtMs,followUpAtMs=null)
                    if(eligible && shouldAlert(reason,due,now.wallMs) && notifications.channelEnabled(EmberNotifications.REMINDER_CHANNEL)) {
                        val count=if(!primaryDue) 2 else if(p.deliveryDate==date) p.deliveredCount+1 else 1
                        p=p.copy(deliveryDate=date,deliveredCount=count,followUpAtMs=if(primaryDue && count==1 && Instant.ofEpochMilli(followUpAt(now.wallMs)).atZone(zone).toLocalDate().toString() == date) followUpAt(now.wallMs) else null)
                        reminders+=task to p
                    }
                }
                dao.savePreferences(p)
            }
        }
        val tasks=store.dao.tasks().associateBy{it.id}
        val sessions=store.dao.sessions()
        val active=sessions.firstOrNull{it.activeSlot!=null}
        notifications.showTimer(active,tasks[active?.taskId],now)
        finished.forEach{s->tasks[s.taskId]?.let{notifications.finished(s,it)}}
        reminders.forEach{(t,p)->notifications.reminder(t,p,date)}
        val preferences=store.dao.preferences()
        val completed=store.dao.completions().filter{it.date==date}.map{it.taskId}.toSet()
        val focusing=active?.kind==SessionKind.FOCUS
        for(n in notifications.manager.activeNotifications) {
            if(n.tag?.startsWith("reminder:")==true) {
                val id=n.tag.removePrefix("reminder:")
                val p=preferences.firstOrNull{it.taskId==id}
                if(p==null || !p.reminderEnabled || tasks[id]?.archived!=false || id in completed || p.suppressedDate==date || focusing) notifications.manager.cancel(n.tag,n.id)
            }
            if(n.tag?.startsWith("session:")==true && sessions.none{ "session:${it.id}"==n.tag && !it.reviewed }) notifications.manager.cancel(n.tag,n.id)
        }
        val deadlines=preferences.flatMap{listOfNotNull(it.nextReminderAtMs,it.followUpAtMs)}.toMutableList()
        if(active?.status==SessionStatus.RUNNING && active.timingMode==TimingMode.COUNTDOWN) deadlines+=now.wallMs+remainingMillis(active,now)
        AlarmScheduler(context).reconcile(deadlines.minOrNull(),now)
    }
}

private fun BroadcastReceiver.work(context: Context, block: suspend () -> Unit) {
    val pending=goAsync()
    CoroutineScope(SupervisorJob()+Dispatchers.IO).launch {
        try { withTimeout(8500) { block() } }
        catch(e: CancellationException) { throw e }
        catch(e: Exception) { android.util.Log.w("Ember", "Background action could not complete",e) }
        finally { pending.finish() }
    }
}
class EmberAlarmReceiver: BroadcastReceiver() {
    override fun onReceive(context: Context,intent: Intent) {
        if(intent.action==AlarmScheduler.ACTION_ALARM) work(context){EmberRuntime.reconcile(context,reason=ReconcileReason.ALARM)}
    }
}
class EmberActionReceiver: BroadcastReceiver() {
    override fun onReceive(context: Context,intent: Intent) {
        if(intent.action !in listOf("PAUSE","RESUME","SKIP")) return
        work(context) {
            val store=EmberStore.get(context)
            when(intent.action) {
                "PAUSE","RESUME" -> {
                    val id=intent.getStringExtra("sessionId") ?: return@work
                    val generation=intent.getStringExtra("generation") ?: return@work
                    store.dispatch(if(intent.action=="PAUSE") SessionCommand.Pause(id,generation) else SessionCommand.Resume(id,generation))
                }
                "SKIP" -> {
                    val id=intent.getStringExtra("taskId") ?: return@work
                    store.mutate {
                        val p=store.dao.preferences().firstOrNull{it.taskId==id} ?: return@mutate
                        if(p.revision==intent.getStringExtra("revision") && store.date(store.clock())==intent.getStringExtra("day")) store.dao.savePreferences(p.copy(suppressedDate=store.date(store.clock()),followUpAtMs=null))
                    }
                }
            }
        }
    }
}
class EmberRecoveryReceiver: BroadcastReceiver() {
    override fun onReceive(context: Context,intent: Intent) {
        val reason=when(intent.action) {
            Intent.ACTION_BOOT_COMPLETED,Intent.ACTION_MY_PACKAGE_REPLACED -> ReconcileReason.BOOT
            Intent.ACTION_TIME_CHANGED,Intent.ACTION_TIMEZONE_CHANGED -> ReconcileReason.TIME_CHANGED
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> ReconcileReason.CAPABILITY_CHANGED
            else -> return
        }
        work(context){EmberRuntime.reconcile(context,reason=reason)}
    }
}
