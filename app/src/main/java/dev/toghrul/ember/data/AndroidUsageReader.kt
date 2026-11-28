package dev.toghrul.ember.data

import dev.toghrul.ember.domain.*

data class UsageReadRequest(val range:UsageRange,val deviceId:String,val consentFloorMs:Long,val collectionEpochId:String,val generation:Long)
sealed interface UsageReadResult {
    data class Events(val events:List<UsageEvent>,val checkedAtMs:Long):UsageReadResult
    data object AccessRequired:UsageReadResult
    data object UserStorageLocked:UsageReadResult
    data object Unavailable:UsageReadResult
    data class Failed(val code:UsageProblemCode):UsageReadResult
}
interface UsageReader {
    fun access():UsageAccess
    suspend fun read(request:UsageReadRequest):UsageReadResult
    fun label(packageName:String):String?
}
interface UsagePlatform {
    fun hasAccess():Boolean
    fun isUserUnlocked():Boolean
    fun events(beginMs:Long,endMs:Long):List<UsageEvent>?
    fun label(packageName:String):String?
}
class AndroidUsageReader(private val platform:UsagePlatform,private val clock:()->Long=System::currentTimeMillis):UsageReader {
    override fun access():UsageAccess = try {
        when { !platform.hasAccess()->UsageAccess.NEEDS_ACCESS; !platform.isUserUnlocked()->UsageAccess.USER_STORAGE_LOCKED; else->UsageAccess.GRANTED }
    } catch (_:RuntimeException) { UsageAccess.UNSUPPORTED }
    override suspend fun read(request:UsageReadRequest):UsageReadResult {
        return try {
            when(access()) {
                UsageAccess.NEEDS_ACCESS -> UsageReadResult.AccessRequired
                UsageAccess.USER_STORAGE_LOCKED -> UsageReadResult.UserStorageLocked
                UsageAccess.GRANTED -> {
                    val events=platform.events(request.range.startMs,request.range.endMs)
                    if(!platform.hasAccess()) UsageReadResult.AccessRequired
                    else if(!platform.isUserUnlocked()) UsageReadResult.UserStorageLocked
                    else if(events==null) UsageReadResult.Unavailable
                    else UsageReadResult.Events(events,clock())
                }
                else -> UsageReadResult.Unavailable
            }
        } catch (_:SecurityException) { UsageReadResult.AccessRequired }
        catch (e:kotlinx.coroutines.CancellationException) { throw e }
        catch (_:RuntimeException) { UsageReadResult.Failed(UsageProblemCode.QUERY_FAILED) }
    }
    override fun label(packageName:String):String? = try {platform.label(packageName)} catch (_:RuntimeException) {null}
}

class AndroidUsagePlatform(context:android.content.Context):UsagePlatform {
    private val context=context.applicationContext
    override fun hasAccess():Boolean = context.getSystemService(android.app.AppOpsManager::class.java)
        ?.checkOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),context.packageName)==android.app.AppOpsManager.MODE_ALLOWED
    override fun isUserUnlocked():Boolean = context.getSystemService(android.os.UserManager::class.java)?.isUserUnlocked==true
    override fun events(beginMs:Long,endMs:Long):List<UsageEvent>? {
        val source=context.getSystemService(android.app.usage.UsageStatsManager::class.java)?.queryEvents(beginMs,endMs) ?: return null
        val event=android.app.usage.UsageEvents.Event();val result=mutableListOf<UsageEvent>()
        while(source.hasNextEvent()) {
            check(result.size<100_000) { "Usage event processing limit exceeded" }
            source.getNextEvent(event)
            result+=UsageEvent(event.timeStamp,event.packageName,event.className,eventType(event.eventType),result.size)
        }
        return result
    }
    @Suppress("DEPRECATION")
    private fun eventType(type:Int):UsageEventType {
        if(android.os.Build.VERSION.SDK_INT>=29) return when(type) {
            android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED -> UsageEventType.RESUME
            android.app.usage.UsageEvents.Event.ACTIVITY_PAUSED -> UsageEventType.PAUSE
            android.app.usage.UsageEvents.Event.ACTIVITY_STOPPED -> UsageEventType.STOP
            android.app.usage.UsageEvents.Event.DEVICE_STARTUP -> UsageEventType.STARTUP
            android.app.usage.UsageEvents.Event.DEVICE_SHUTDOWN -> UsageEventType.SHUTDOWN
            android.app.usage.UsageEvents.Event.SCREEN_INTERACTIVE -> UsageEventType.SCREEN_INTERACTIVE
            android.app.usage.UsageEvents.Event.SCREEN_NON_INTERACTIVE -> UsageEventType.SCREEN_NON_INTERACTIVE
            android.app.usage.UsageEvents.Event.KEYGUARD_SHOWN -> UsageEventType.KEYGUARD_SHOWN
            android.app.usage.UsageEvents.Event.KEYGUARD_HIDDEN -> UsageEventType.KEYGUARD_HIDDEN
            else -> UsageEventType.OTHER
        }
        return when(type) {
            android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND -> UsageEventType.RESUME
            android.app.usage.UsageEvents.Event.MOVE_TO_BACKGROUND -> UsageEventType.PAUSE
            android.app.usage.UsageEvents.Event.SCREEN_INTERACTIVE -> UsageEventType.SCREEN_INTERACTIVE
            android.app.usage.UsageEvents.Event.SCREEN_NON_INTERACTIVE -> UsageEventType.SCREEN_NON_INTERACTIVE
            android.app.usage.UsageEvents.Event.KEYGUARD_SHOWN -> UsageEventType.KEYGUARD_SHOWN
            android.app.usage.UsageEvents.Event.KEYGUARD_HIDDEN -> UsageEventType.KEYGUARD_HIDDEN
            else -> UsageEventType.OTHER
        }
    }
    override fun label(packageName:String):String? = try {
        context.packageManager.getApplicationInfo(packageName,0).loadLabel(context.packageManager).toString()
    } catch (_:android.content.pm.PackageManager.NameNotFoundException) {null}
}
