package dev.toghrul.ember.data

import androidx.room.withTransaction
import dev.toghrul.ember.domain.*
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Literal completion dates stay pinned; recorded instants project into the requested view zone. */
class DayRepository(private val db:EmberDatabase) {
    private val dao get()=db.dao()
    suspend fun month(month:YearMonth,zone:ZoneId):DayMonthData=db.withTransaction {
        val first=month.atDay(1);val next=month.plusMonths(1).atDay(1)
        val start=first.atStartOfDay(zone).toInstant().toEpochMilli();val end=next.atStartOfDay(zone).toInstant().toEpochMilli()
        val markers=mutableMapOf<LocalDate,DayMarker>()
        for(item in dao.dayCompletionCounts(first.toString(),next.toString())) markers[LocalDate.parse(item.date)]=DayMarker(completions=item.count)
        fun add(values:List<Long>,kind:Int) {
            require(values.size<=100_000) { "Too much activity to display this month." }
            for(at in values) {
                val day=Instant.ofEpochMilli(at).atZone(zone).toLocalDate();val old=markers[day] ?: DayMarker()
                markers[day]=when(kind) {0->old.copy(sessions=old.sessions+1);1->old.copy(work=old.work+1);else->old.copy(recall=old.recall+1)}
            }
        }
        add(dao.daySessionTimes(start,end),0);add(dao.dayWorkTimes(start,end),1);add(dao.dayRecallTimes(start,end),2)
        DayMonthData(month,zone.id,markers)
    }
    suspend fun day(day:LocalDate,zone:ZoneId):DayCoreData=db.withTransaction {
        val start=day.atStartOfDay(zone).toInstant().toEpochMilli()
        val end=day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val names=dao.dayTaskNames().associate {it.id to it.name}
        val completions=dao.dayCompletions(day.toString());val sessions=dao.daySessions(start,end)
        val work=dao.dayWork(start,end);val recall=dao.dayRecall(start,end)
        require(listOf(completions.size,sessions.size,work.size,recall.size).all {it<=10_000}) { "Too much activity to display this day." }
        fun time(at:Long)=DateTimeFormatter.ofPattern("HH:mm").format(Instant.ofEpochMilli(at).atZone(zone))
        DayCoreData(
            completions.map {DayEntry(it.taskId,names[it.taskId] ?: "Saved habit",it.note)},
            sessions.map {row ->
                val duration=row.endedAtMs?.takeIf {it>=row.startedAtMs}?.let {" · ${(it-row.startedAtMs)/60_000}m elapsed"}.orEmpty()
                DayEntry(row.id,row.title.ifBlank {names[row.taskId] ?: "Focus session"},
                    "${time(row.startedAtMs)} · ${row.status.name.lowercase().replaceFirstChar {it.uppercase()}}$duration"+
                        if(row.note.isNotBlank()) "\n${row.note}" else "")
            },
            work.map {DayEntry(it.sessionId,it.firstStep.ifBlank {"Work reflection"},
                "${time(requireNotNull(it.savedAtMs))} · ${it.assistance.label()}"+
                    if(it.independentWork.isNotBlank()) "\n${it.independentWork}" else "")},
            recall.map {DayEntry(it.id,it.question,"${time(it.reviewedAtMs)} · ${it.assessment.label()}")})
    }
}
