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
import java.io.File

class LocalCalendarRepository(
    private val calendarTaskDao: CalendarTaskDao,
    private val settingsDao: SettingsDao,
    private val context: android.content.Context
) : ICalendarRepository {
    private val client by lazy { com.example.lovyn.network.HttpClientProvider.getClient(context) }

    override fun getAllTasks(): Flow<List<CalendarTask>> {
        return calendarTaskDao.getAllTasks().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun addTask(task: CalendarTask) = withContext(Dispatchers.IO) {
        calendarTaskDao.insertTask(task.toEntity(isSynced = false))
        syncTask(task)
    }

    override suspend fun updateTask(task: CalendarTask) = withContext(Dispatchers.IO) {
        calendarTaskDao.insertTask(task.toEntity(isSynced = false)) // REPLACE will update it
        syncTask(task)
    }

    override suspend fun updateTaskStatus(uuid: String, isCompleted: Boolean) = withContext(Dispatchers.IO) {
        val completedAt = if (isCompleted) System.currentTimeMillis() else null
        calendarTaskDao.updateTaskStatus(uuid, isCompleted, completedAt, false)
        syncTaskStatus(uuid, isCompleted, completedAt)
    }

    override suspend fun deleteTask(uuid: String) = withContext(Dispatchers.IO) {
        calendarTaskDao.deleteTask(uuid)
        syncTaskDelete(uuid)
    }

    private suspend fun syncTaskDelete(uuid: String) {
        val settings = settingsDao.getSettings().firstOrNull()
        val ip = settings?.let { it.partnerAddress.ifBlank { it.partnerIp } }
        val token = settings?.pairingToken ?: ""
        
        if (!ip.isNullOrBlank()) {
            try {
                client.post("https://$ip:8443/calendar_task_delete") {
                    header("X-Pairing-Token", token)
                    contentType(ContentType.Application.Json)
                    setBody(mapOf("uuid" to uuid))
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private suspend fun syncTask(task: CalendarTask) {
        val settings = settingsDao.getSettings().firstOrNull()
        val ip = settings?.let { it.partnerAddress.ifBlank { it.partnerIp } }
        val token = settings?.pairingToken ?: ""

        if (!ip.isNullOrBlank()) {
            try {
                val mediaBase64 = task.mediaPath?.let { path ->
                    try {
                        val file = File(path)
                        if (file.exists()) {
                            val bytes = file.readBytes()
                            android.util.Base64.encodeToString(bytes, android.util.Base64.DEFAULT)
                        } else null
                    } catch (e: Exception) { null }
                }

                client.post("https://$ip:8443/calendar_task") {
                    header("X-Pairing-Token", token)
                    contentType(ContentType.Application.Json)
                    setBody(mapOf(
                        "uuid" to task.uuid,
                        "title" to task.title,
                        "description" to task.description,
                        "creatorName" to task.creatorName,
                        "creatorPhotoPath" to (task.creatorPhotoPath ?: ""),
                        "timestamp" to task.timestamp.toString(),
                        "dueDate" to task.dueDate.toString(),
                        "isCompleted" to task.isCompleted.toString(),
                        "completedAt" to (task.completedAt?.toString() ?: ""),
                        "assignedTo" to (task.assignedTo ?: ""),
                        "mediaUrl" to (task.mediaPath ?: ""),
                        "mediaBase64" to (mediaBase64 ?: ""),
                        "linkUrl" to (task.linkUrl ?: "")
                    ))
                }
                calendarTaskDao.updateTaskStatus(task.uuid, task.isCompleted, task.completedAt, true)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private suspend fun syncTaskStatus(uuid: String, isCompleted: Boolean, completedAt: Long?) {
        val settings = settingsDao.getSettings().firstOrNull()
        val ip = settings?.let { it.partnerAddress.ifBlank { it.partnerIp } }
        val token = settings?.pairingToken ?: ""

        if (!ip.isNullOrBlank()) {
            try {
                client.post("https://$ip:8443/calendar_task_check") {
                    header("X-Pairing-Token", token)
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
        completedAt = completedAt,
        assignedTo = assignedTo,
        mediaPath = mediaPath,
        linkUrl = linkUrl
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
        assignedTo = assignedTo,
        isSynced = isSynced,
        mediaPath = mediaPath,
        linkUrl = linkUrl
    )
}
