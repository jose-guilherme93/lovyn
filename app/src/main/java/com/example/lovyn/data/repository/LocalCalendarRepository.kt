package com.example.lovyn.data.repository

import com.example.lovyn.data.local.dao.CalendarTaskDao
import com.example.lovyn.data.local.dao.SettingsDao
import com.example.lovyn.data.local.entity.CalendarTaskEntity
import com.example.lovyn.data.model.CalendarTask
import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class LocalCalendarRepository(
    private val calendarTaskDao: CalendarTaskDao,
    private val settingsDao: SettingsDao
) : ICalendarRepository {
    private val client = HttpClient {
        install(ContentNegotiation) {
            json()
        }
    }

    override fun getAllTasks(): Flow<List<CalendarTask>> {
        return calendarTaskDao.getAllTasks().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun addTask(task: CalendarTask) = withContext(Dispatchers.IO) {
        calendarTaskDao.insertTask(task.toEntity(isSynced = false))
        syncTask(task)
    }

    override suspend fun updateTaskStatus(uuid: String, isCompleted: Boolean) = withContext(Dispatchers.IO) {
        val completedAt = if (isCompleted) System.currentTimeMillis() else null
        calendarTaskDao.updateTaskStatus(uuid, isCompleted, completedAt, false)
        syncTaskStatus(uuid, isCompleted, completedAt)
    }

    override suspend fun deleteTask(uuid: String) = withContext(Dispatchers.IO) {
        calendarTaskDao.deleteTask(uuid)
    }

    private suspend fun syncTask(task: CalendarTask) {
        val ip = settingsDao.getSettings().firstOrNull()?.let { it.partnerAddress.ifBlank { it.partnerIp } }
        if (!ip.isNullOrBlank()) {
            try {
                client.post("http://$ip:8080/calendar_task") {
                    contentType(ContentType.Application.Json)
                    setBody(task)
                }
                calendarTaskDao.updateTaskStatus(task.uuid, task.isCompleted, task.completedAt, true)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private suspend fun syncTaskStatus(uuid: String, isCompleted: Boolean, completedAt: Long?) {
        val ip = settingsDao.getSettings().firstOrNull()?.let { it.partnerAddress.ifBlank { it.partnerIp } }
        if (!ip.isNullOrBlank()) {
            try {
                client.post("http://$ip:8080/calendar_task_check") {
                    contentType(ContentType.Application.Json)
                    setBody(mapOf(
                        "uuid" to uuid,
                        "isCompleted" to isCompleted.toString(),
                        "completedAt" to (completedAt?.toString() ?: "")
                    ))
                }
                calendarTaskDao.updateTaskStatus(uuid, isCompleted, completedAt, true)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun CalendarTaskEntity.toDomain() = CalendarTask(
        uuid = uuid,
        title = title,
        description = description,
        creatorName = creatorName,
        creatorPhotoPath = creatorPhotoPath,
        timestamp = timestamp,
        dueDate = dueDate,
        isCompleted = isCompleted,
        completedAt = completedAt
    )

    private fun CalendarTask.toEntity(isSynced: Boolean) = CalendarTaskEntity(
        uuid = uuid,
        title = title,
        description = description,
        creatorName = creatorName,
        creatorPhotoPath = creatorPhotoPath,
        timestamp = timestamp,
        dueDate = dueDate,
        isCompleted = isCompleted,
        completedAt = completedAt,
        isSynced = isSynced
    )
}
