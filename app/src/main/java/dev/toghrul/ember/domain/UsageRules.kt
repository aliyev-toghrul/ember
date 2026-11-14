package dev.toghrul.ember.domain

fun intersectUsage(a:UsageRange,b:UsageRange):UsageRange? {
    val start=maxOf(a.startMs,b.startMs);val end=minOf(a.endMs,b.endMs)
    return if(end>start) UsageRange(start,end) else null
}
fun mergeUsageRanges(intervals:List<UsageRange>):List<UsageRange> {
    val merged=mutableListOf<UsageRange>()
    for (range in intervals.sortedBy { it.startMs }) {
        val previous=merged.lastOrNull()
        if(previous!=null && range.startMs<=previous.endMs) merged[merged.lastIndex]=UsageRange(previous.startMs,maxOf(previous.endMs,range.endMs))
        else merged+=range
    }
    return merged
}
fun unionDuration(intervals:List<UsageRange>,range:UsageRange):Long =
    mergeUsageRanges(intervals.mapNotNull { intersectUsage(it,range) }).sumOf { it.endMs-it.startMs }

/** Public lifecycle evidence is an estimate: unknown seed and multi-resume never imply exclusive attention. */
fun replayUsage(events:List<UsageEvent>,range:UsageRange,seed:ReplayFrontier=ReplayFrontier()):ReplayResult {
    val open=seed.open.associateBy { it.packageName to it.className }.toMutableMap()
    val intervals=mutableListOf<UsageInterval>()
    val uncertainty=mutableListOf<CoverageUncertainty>()
    var unknownFrom:Long?=if(seed.known) null else range.startMs
    fun qualify(start:Long,end:Long,reason:CoverageReason,app:String?=null) {
        if(end>start) intersectUsage(UsageRange(start,end),range)?.let { uncertainty+=CoverageUncertainty(it,reason,app) }
    }
    fun close(activity:OpenUsageActivity,end:Long,provisional:Boolean=false) {
        if(end>activity.startMs) intersectUsage(UsageRange(activity.startMs,end),range)?.let { intervals+=UsageInterval(activity.packageName,it,provisional) }
    }
    for(event in events.sortedWith(compareBy<UsageEvent> { it.timestampMs }.thenBy { it.sourceOrder })) {
        val at=event.timestampMs
        if(at<range.startMs || at>=range.endMs) continue
        if(event.type==UsageEventType.STARTUP) {
            if(open.isNotEmpty()) qualify(range.startMs,at,CoverageReason.REBOOT_UNKNOWN)
            open.clear();unknownFrom?.let{qualify(it,at,CoverageReason.SEED_UNKNOWN)};unknownFrom=null
            continue
        }
        if(event.type==UsageEventType.SHUTDOWN) {
            open.values.forEach {qualify(it.startMs,at,CoverageReason.REBOOT_UNKNOWN,it.packageName)}
            open.clear();unknownFrom=unknownFrom ?: at
            continue
        }
        val name=event.packageName?.takeIf {it.isNotBlank()} ?: continue
        val key=name to event.className
        when(event.type) {
            UsageEventType.RESUME -> {
                val existing=open[key]
                if(existing!=null || event.className==null) qualify(existing?.startMs ?: at,range.endMs,CoverageReason.INSTANCE_AMBIGUITY,name)
                if(existing==null) open[key]=OpenUsageActivity(name,event.className,at)
            }
            UsageEventType.PAUSE -> {
                val activity=open.remove(key)
                if(activity!=null) close(activity,at)
                else { qualify(range.startMs,at,CoverageReason.SEED_UNKNOWN,name);unknownFrom=unknownFrom ?: at }
            }
            UsageEventType.STOP -> open.remove(key)?.let{close(it,at)}
            else -> Unit
        }
    }
    open.values.forEach { close(it,range.endMs,true);qualify(it.startMs,range.endMs,CoverageReason.OPEN_INTERVAL,it.packageName) }
    unknownFrom?.let {qualify(it,range.endMs,CoverageReason.SEED_UNKNOWN)}
    return ReplayResult(intervals,uncertainty.distinct(),unknownFrom==null)
}
