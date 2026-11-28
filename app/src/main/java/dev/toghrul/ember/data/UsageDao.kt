package dev.toghrul.ember.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UsageDao {
    @Query("SELECT * FROM usage_sources WHERE deviceId=:device") suspend fun source(device: String): UsageSourceRecord?
    @Query("SELECT * FROM usage_sources WHERE deviceId=:device") fun observeSource(device:String):Flow<UsageSourceRecord?>
    @Query("SELECT * FROM usage_sources WHERE localSlot=1") suspend fun localSource(): UsageSourceRecord?
    @Query("SELECT * FROM usage_sources") suspend fun sources(): List<UsageSourceRecord>
    @Query("SELECT * FROM usage_sources ORDER BY localSlot DESC,displayName,deviceId") fun observeSources():Flow<List<UsageSourceRecord>>
    @Upsert suspend fun saveSource(value: UsageSourceRecord)
    @Upsert suspend fun saveWindow(value: UsageWindowRecord)
    @Insert suspend fun insertIntervals(value: List<UsageIntervalRecord>)
    @Query("SELECT * FROM usage_windows WHERE deviceId=:device AND effectiveEndMs>:start AND effectiveStartMs<:end ORDER BY effectiveStartMs,windowStartMs,collectionEpochId")
    suspend fun windows(device: String,start: Long,end: Long): List<UsageWindowRecord>
    @Query("SELECT deviceId,collectionEpochId,windowStartMs,effectiveStartMs,effectiveEndMs FROM usage_windows WHERE deviceId=:device AND effectiveEndMs>:start AND effectiveStartMs<:end ORDER BY effectiveStartMs,windowStartMs,collectionEpochId")
    suspend fun windowSpans(device:String,start:Long,end:Long):List<UsageWindowSpan>
    @Query("SELECT * FROM usage_windows WHERE deviceId=:device AND collectionEpochId=:epoch AND windowStartMs=:window")
    suspend fun window(device:String,epoch:String,window:Long):UsageWindowRecord?
    @Query("SELECT * FROM usage_intervals WHERE deviceId=:device AND endMs>:start AND startMs<:end ORDER BY startMs,endMs")
    suspend fun intervals(device: String,start: Long,end: Long): List<UsageIntervalRecord>
    @Query("SELECT * FROM usage_intervals WHERE deviceId=:device AND collectionEpochId=:epoch AND windowStartMs=:window")
    suspend fun windowIntervals(device: String,epoch: String,window: Long): List<UsageIntervalRecord>
    @Query("DELETE FROM usage_intervals WHERE deviceId=:device AND collectionEpochId=:epoch AND windowStartMs=:window")
    suspend fun clearWindowIntervals(device: String,epoch: String,window: Long)
    @Query("DELETE FROM usage_windows WHERE deviceId=:device") suspend fun clearWindows(device: String)
    @Query("DELETE FROM usage_windows WHERE deviceId=:device AND collectionEpochId=:epoch AND windowStartMs=:window")
    suspend fun deleteWindow(device: String,epoch: String,window: Long)
    @Query("SELECT COUNT(*) FROM usage_windows WHERE deviceId=:device") suspend fun windowCount(device: String): Int
    @Query("SELECT COUNT(*) FROM usage_intervals WHERE deviceId=:device") suspend fun intervalCount(device: String): Int
    @Query("SELECT COUNT(*) FROM usage_windows") suspend fun totalWindowCount(): Int
    @Query("SELECT deviceId,collectionEpochId,windowStartMs,effectiveEndMs FROM usage_windows WHERE effectiveEndMs<=:before ORDER BY effectiveEndMs,deviceId,collectionEpochId")
    suspend fun completedWindows(before: Long): List<UsageWindowKey>
    @Query("SELECT deviceId,COUNT(*) AS count FROM usage_intervals GROUP BY deviceId") suspend fun intervalCounts(): List<UsageSourceCount>
    @Query("SELECT COUNT(*) FROM usage_intervals WHERE deviceId=:device AND collectionEpochId=:epoch AND windowStartMs=:window")
    suspend fun windowIntervalCount(device: String,epoch: String,window: Long): Long
    @Query("SELECT MIN(effectiveStartMs) FROM usage_windows WHERE deviceId=:device") suspend fun firstRetained(device: String): Long?
    @Query("SELECT * FROM usage_intervals WHERE deviceId=:device AND provisional=1") suspend fun provisionalIntervals(device: String): List<UsageIntervalRecord>
    @Query("DELETE FROM usage_intervals WHERE deviceId=:device AND collectionEpochId=:epoch AND episodeId=:episode AND provisional=1")
    suspend fun deleteProvisionalEpisode(device: String,epoch: String,episode: String)
    @Upsert suspend fun saveIntervals(values: List<UsageIntervalRecord>)
    @Query("SELECT * FROM usage_windows ORDER BY deviceId, windowStartMs") suspend fun allWindows(): List<UsageWindowRecord>
    @Query("SELECT * FROM usage_intervals ORDER BY deviceId, startMs, endMs") suspend fun allIntervals(): List<UsageIntervalRecord>
    @Query("DELETE FROM usage_intervals") suspend fun clearAllIntervals()
    @Query("DELETE FROM usage_windows") suspend fun clearAllWindows()
}
