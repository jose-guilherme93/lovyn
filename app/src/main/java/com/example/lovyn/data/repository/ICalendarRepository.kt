package com.example.lovyn.data.repository

import com.example.lovyn.data.model.CalendarTask
import kotlinx.coroutines.flow.Flow

interface ICalendarRepository {
    fun getAllTasks(): Flow<List<CalendarTask>>
    suspend fun addTask(task: CalendarTask)
    suspend fun updateTaskStatus(uuid: String, isCompleted: Boolean)
    suspend fun updateTask(task: CalendarTask)
    suspend fun deleteTask(uuid: String)
}
