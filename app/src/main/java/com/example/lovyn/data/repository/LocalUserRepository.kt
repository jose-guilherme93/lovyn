package com.example.lovyn.data.repository

import com.example.lovyn.data.local.dao.SettingsDao
import com.example.lovyn.data.local.dao.StatusLogDao
import com.example.lovyn.data.local.entity.SettingsEntity
import com.example.lovyn.data.local.entity.StatusLogEntity
import com.example.lovyn.data.model.User
import com.example.lovyn.data.model.UserStatus
import com.example.lovyn.network.HttpClientProvider
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class LocalUserRepository(
    private val statusLogDao: StatusLogDao,
    private val settingsDao: SettingsDao,
    private val context: android.content.Context,
    private val widgetUpdater: IWidgetUpdater
) : IUserRepository {
    private val _partnerBatchVersion = MutableStateFlow(0)
    private val client by lazy { HttpClientProvider.getClient(context) }

    override suspend fun getUser(userId: String): User? {
        return User(id = userId, name = "Parceiro")
    }

    override suspend fun updateStatus(userId: String, status: UserStatus) {
        statusLogDao.insertLog(
            StatusLogEntity(
                userId = userId,
                batteryLevel = status.batteryLevel,
                latitude = status.latitude,
                longitude = status.longitude,
                timestamp = status.lastUpdated,
                mood = status.mood,
                onlineStatus = status.onlineStatus
            )
        )
    }

    override fun observePartnerStatus(partnerId: String): Flow<UserStatus> {
        return statusLogDao.getLatestStatus("partner").map { log ->
            log?.let {
                UserStatus(
                    latitude = it.latitude,
                    longitude = it.longitude,
                    batteryLevel = it.batteryLevel,
                    lastUpdated = it.timestamp,
                    mood = it.mood ?: "😊",
                    onlineStatus = it.onlineStatus ?: "offline",
                    blueskyHandle = "" // We'll update this from Settings when available
                )
            } ?: UserStatus()
        }
    }

    override suspend fun fetchPartnerStatus(ip: String): UserStatus? = withContext(Dispatchers.IO) {
        try {
            val settings = settingsDao.getSettings().firstOrNull()
            val tokenToUse = settings?.pairingToken ?: "NO_TOKEN"
            val status: UserStatus = client.get("https://$ip:8443/partner_info") {
                header("X-Pairing-Token", tokenToUse)
            }.body()
            _partnerBatchVersion.value = status.batchVersion
            updateStatus("partner", status)
            
            // Atualiza também as configurações com o nome/humor/frase do parceiro
            val currentSettings = settingsDao.getSettings().firstOrNull() ?: SettingsEntity()
            
            var partnerPhotoPath = currentSettings.partnerProfilePhotoPath
            if (status.profilePhotoBase64 != null) {
                try {
                    val bytes = android.util.Base64.decode(status.profilePhotoBase64, android.util.Base64.DEFAULT)
                    val file = java.io.File(context.filesDir, "partner_profile.jpg")
                    file.writeBytes(bytes)
                    partnerPhotoPath = file.absolutePath
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            settingsDao.updateSettings(currentSettings.copy(
                partnerName = status.deviceName,
                partnerMood = status.mood,
                partnerPhrase = status.phrase,
                partnerProfilePhotoPath = partnerPhotoPath,
                partnerBlueskyHandle = if (status.blueskyHandle.isNotBlank()) status.blueskyHandle else currentSettings.partnerBlueskyHandle,
                partnerUuid = if (status.userUuid.isNotBlank()) status.userUuid else currentSettings.partnerUuid
            ))
            
            widgetUpdater.updateAllWidgets()

            status
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    override suspend fun fetchPartnerLocationHistory(ip: String, since: Long): List<UserStatus> = withContext(Dispatchers.IO) {
        try {
            val settings = settingsDao.getSettings().firstOrNull()
            val tokenToUse = settings?.pairingToken ?: "NO_TOKEN"
            val history: List<UserStatus> = client.get("https://$ip:8443/sync/location_history") {
                header("X-Pairing-Token", tokenToUse)
                parameter("since", since)
            }.body()

            // Merge into local database
            history.forEach { status ->
                updateStatus("partner", status)
            }
            history
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    override suspend fun sendSaudade(ip: String, myName: String, customMessage: String?): Boolean = withContext(Dispatchers.IO) {
        try {
            val settings = settingsDao.getSettings().firstOrNull()
            val tokenToUse = settings?.pairingToken ?: "NO_TOKEN"
            client.post("https://$ip:8443/saudade") {
                header("X-Pairing-Token", tokenToUse)
                setBody(mapOf(
                    "senderName" to myName,
                    "message" to (customMessage ?: "")
                ))
                contentType(ContentType.Application.Json)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    override suspend fun updateStatusBatch(ip: String, statuses: List<UserStatus>): Boolean = withContext(Dispatchers.IO) {
        try {
            val settings = settingsDao.getSettings().firstOrNull()
            val tokenToUse = settings?.pairingToken ?: "NO_TOKEN"
            client.post("https://$ip:8443/sync/location_batch") {
                header("X-Pairing-Token", tokenToUse)
                setBody(statuses)
                contentType(ContentType.Application.Json)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    override fun observePartnerBatchVersion(): Flow<Int> = _partnerBatchVersion.asStateFlow()
}
