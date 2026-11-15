package dev.toghrul.ember.data

import android.app.Application
import android.content.*
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.toghrul.ember.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID

/** Date/source requests own their jobs; core reads and saved usage can fail independently. */
class DayViewModel(application:Application):AndroidViewModel(application) {
    private val app=application
    private data class Selection(val month:YearMonth,val day:LocalDate,val zone:ZoneId,val device:String?)
    private var selection:Selection?=null
    private var serial=0L
    private var opened=false
    private var resumed=false
    private var monthJob:Job?=null
    private var dayJob:Job?=null
    private var usageJob:Job?=null
    private var sourcesJob:Job?=null
    private val initialZone=ZoneId.systemDefault()
    private val today=LocalDate.now(initialZone)
    private val monthMutable=MutableStateFlow(DayMonthState())
    val month=monthMutable.asStateFlow()
    private val coreMutable=MutableStateFlow(DayCoreState(today,initialZone.id))
    val core=coreMutable.asStateFlow()
    private val usageMutable=MutableStateFlow(DayUsageState(UsageRequest("pending","pending",today,initialZone.id,System.currentTimeMillis())))
    val usage=usageMutable.asStateFlow()

    fun open(month:YearMonth,day:LocalDate,device:String?,force:Boolean=false) {
        val next=Selection(month,day,ZoneId.systemDefault(),device)
        val refreshCore=force || !opened
        val changed=selection!=next || !opened
        if(!changed && !force && monthMutable.value.error==null && coreMutable.value.error==null && usageMutable.value.error==null) return
        selection=next;opened=true;serial++
        val ticket=serial
        monthJob?.cancel();dayJob?.cancel();usageJob?.cancel()
        val cachedMonth=monthMutable.value.data?.takeIf {it.month==month && it.zoneId==next.zone.id}
        if(cachedMonth==null || refreshCore || monthMutable.value.loading || monthMutable.value.error!=null) {
            monthMutable.value=DayMonthState(cachedMonth,true)
            monthJob=viewModelScope.launch {
                try {
                    val data=withContext(Dispatchers.IO){DayRepository(EmberStore.get(app).db).month(month,next.zone)}
                    if(serial==ticket) monthMutable.value=DayMonthState(data,false)
                } catch(e:CancellationException){throw e}
                catch(_:Exception){if(serial==ticket) monthMutable.value=DayMonthState(cachedMonth,false,"Saved activity could not be read. Try again.")}
            }
        } else monthMutable.value=DayMonthState(cachedMonth,false)
        val cachedDay=coreMutable.value.takeIf {it.day==day && it.zoneId==next.zone.id}?.data
        if(cachedDay==null || refreshCore || coreMutable.value.loading || coreMutable.value.error!=null) {
            coreMutable.value=DayCoreState(day,next.zone.id,cachedDay)
            dayJob=viewModelScope.launch {
                try {
                    val data=withContext(Dispatchers.IO){DayRepository(EmberStore.get(app).db).day(day,next.zone)}
                    if(serial==ticket) coreMutable.value=DayCoreState(day,next.zone.id,data,false)
                } catch(e:CancellationException){throw e}
                catch(_:Exception){if(serial==ticket) coreMutable.value=DayCoreState(day,next.zone.id,cachedDay,false,"Saved activity could not be read. Try again.")}
            }
        } else coreMutable.value=DayCoreState(day,next.zone.id,cachedDay,false)
        if(!watchSources()) loadUsage()
    }
    fun close() {opened=false;serial++;monthJob?.cancel();dayJob?.cancel();usageJob?.cancel();sourcesJob?.cancel();sourcesJob=null}
    fun refresh(){selection?.takeIf {opened}?.let {open(it.month,it.day,it.device,true)}}
    fun onResume(){resumed=true;if(opened) refresh()}
    fun onPause(){resumed=false;sourcesJob?.cancel();sourcesJob=null}
    private fun watchSources():Boolean {
        if(!opened || !resumed || sourcesJob?.isActive==true) return false
        sourcesJob=viewModelScope.launch {
            try {
                withContext(Dispatchers.IO){PhoneUsageRuntime.get(app)}
                EmberStore.get(app).db.usageDao().observeSources().collect { loadUsage() }
            } catch(e:CancellationException){throw e}
            catch(_:Exception){usageMutable.value=usageMutable.value.copy(loading=false,error="Saved usage is unavailable. Core activity remains independent.")}
        }
        return true
    }
    private fun loadUsage() {
        val request=selection?.takeIf {opened} ?: return
        val ticket=serial
        usageJob?.cancel()
        val previous=usageMutable.value
        val pending=UsageRequest(UUID.randomUUID().toString(),request.device ?: previous.request.deviceId,request.day,request.zone.id,System.currentTimeMillis())
        val cached=previous.data?.takeIf {previous.request.day==request.day && previous.request.zoneId==request.zone.id &&
            (request.device==null || previous.request.deviceId==request.device)}
        usageMutable.value=DayUsageState(pending,previous.sources,cached)
        usageJob=viewModelScope.launch {
            try {
                val result=withContext(Dispatchers.IO) {
                    val runtime=PhoneUsageRuntime.get(app)
                    val sources=EmberStore.get(app).db.usageDao().sources().map {it.descriptor()}
                    val device=request.device ?: runtime.store.source().deviceId
                    val frozen=pending.copy(deviceId=device)
                    require(sources.any {it.deviceId==device}) {"Selected source is unavailable"}
                    val store=UsageStore(EmberStore.get(app).db,device,runtime.clock)
                    val data=store.readDay(frozen)?.let {data ->
                        if(data.device.kind=="PHONE" && device==runtime.store.source().deviceId)
                            data.copy(apps=data.apps.map {it.copy(label=runtime.reader.label(it.packageName))}) else data
                    }
                    DayUsageState(frozen,sources,data,false)
                }
                if(serial==ticket) usageMutable.value=result
            } catch(e:CancellationException){throw e}
            catch(_:Exception){if(serial==ticket) usageMutable.value=usageMutable.value.copy(loading=false,error="Saved usage could not be read. Refresh to retry.")}
        }
    }
    private val dates=object:BroadcastReceiver(){override fun onReceive(context:Context,intent:Intent){if(resumed && opened) refresh()}}
    init {
        val filter=IntentFilter().apply {addAction(Intent.ACTION_DATE_CHANGED);addAction(Intent.ACTION_TIME_CHANGED);addAction(Intent.ACTION_TIMEZONE_CHANGED)}
        if(Build.VERSION.SDK_INT>=33) app.registerReceiver(dates,filter,Context.RECEIVER_NOT_EXPORTED) else app.registerReceiver(dates,filter)
    }
    override fun onCleared(){close();app.unregisterReceiver(dates);super.onCleared()}
}
