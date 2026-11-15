package dev.toghrul.ember.domain

import java.time.LocalDate
import java.time.YearMonth

data class DayMarker(val completions:Int=0,val sessions:Int=0,val work:Int=0,val recall:Int=0)
data class DayEntry(val id:String,val title:String,val detail:String)
data class DayCoreData(val completions:List<DayEntry>,val sessions:List<DayEntry>,val work:List<DayEntry>,val recall:List<DayEntry>)
data class DayMonthData(val month:YearMonth,val zoneId:String,val markers:Map<LocalDate,DayMarker>)
data class DayMonthState(val data:DayMonthData?=null,val loading:Boolean=true,val error:String?=null)
data class DayCoreState(val day:LocalDate,val zoneId:String,val data:DayCoreData?=null,val loading:Boolean=true,val error:String?=null)
data class DayUsageState(val request:UsageRequest,val sources:List<DeviceDescriptor> = emptyList(),val data:UsageDayData?=null,
    val loading:Boolean=true,val error:String?=null)
data class DayCompletionCount(val date:String,val count:Int)
data class DayTaskName(val id:String,val name:String)
