package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.CalendarTaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CalendarTaskDao {
    @Query("SELECT * FROM calendar_tasks ORDER BY timestamp DESC")
    fun getAllTasks(): Flow<List<CalendarTaskEntity>>

    @Query("SELECT * FROM calendar_tasks WHERE uuid = :uuid")
    suspend fun getTaskByUuid(uuid: String): CalendarTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: CalendarTaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<CalendarTaskEntity>)

    @Update
    suspend fun updateTask(task: CalendarTaskEntity)

    @Query("DELETE FROM calendar_tasks WHERE uuid = :uuid")
    suspend fun deleteTask(uuid: String)

    @Query("UPDATE calendar_tasks SET isCompleted = :isCompleted, completedAt = :completedAt, isSynced = :isSynced WHERE uuid = :uuid")
    suspend fun updateTaskStatus(uuid: String, isCompleted: Boolean, completedAt: Long?, isSynced: Boolean)

    @Query("SELECT * FROM calendar_tasks WHERE isSynced = 0")
    suspend fun getUnsyncedTasks(): List<CalendarTaskEntity>

    @Query("SELECT * FROM calendar_tasks WHERE lastUpdated > :timestamp")
    suspend fun getTasksModifiedAfter(timestamp: Long): List<CalendarTaskEntity>

    @Query("SELECT MAX(lastUpdated) FROM calendar_tasks")
    suspend fun getMaxLastUpdated(): Long?
}
