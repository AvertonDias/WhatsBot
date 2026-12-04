package com.example.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.entity.AutomationLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AutomationLogDao {

    @Query("SELECT * FROM automation_logs ORDER BY timestamp DESC")
    fun getAllLogs(): Flow<List<AutomationLogEntity>>

    @Query("SELECT * FROM automation_logs ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentLogs(limit: Int): Flow<List<AutomationLogEntity>>

    @Query("SELECT * FROM automation_logs WHERE action = :action ORDER BY timestamp DESC")
    fun getLogsByAction(action: String): Flow<List<AutomationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: AutomationLogEntity): Long

    @Query("SELECT COUNT(*) FROM automation_logs WHERE action = :action AND timestamp >= :startOfDay")
    fun getTodayLogsCount(startOfDay: Long, action: String): Flow<Int>

    @Query("DELETE FROM automation_logs")
    suspend fun clearAllLogs()

    @Query("DELETE FROM automation_logs WHERE timestamp < :cutoffTimestamp")
    suspend fun deleteLogsOlderThan(cutoffTimestamp: Long)
}
