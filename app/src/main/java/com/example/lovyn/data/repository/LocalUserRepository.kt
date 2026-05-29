package com.example.lovyn.data.repository

import com.example.lovyn.data.local.dao.StatusLogDao
import com.example.lovyn.data.local.entity.StatusLogEntity
import com.example.lovyn.data.model.User
import com.example.lovyn.data.model.UserStatus
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LocalUserRepository(private val statusLogDao: StatusLogDao) : IUserRepository {
    private val client = HttpClient {
        install(ContentNegotiation) {
            json()
        }
    }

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
                timestamp = status.lastUpdated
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
                    lastUpdated = it.timestamp
                )
            } ?: UserStatus()
        }
    }

    override suspend fun fetchPartnerStatus(ip: String): UserStatus? {
        return try {
            val status: UserStatus = client.get("http://$ip:8080/partner_info").body()
            // Salva no banco local para o Widget/Home observarem
            updateStatus("partner", status)
            status
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    override suspend fun sendSaudade(ip: String, myName: String): Boolean {
        return try {
            client.post("http://$ip:8080/saudade") {
                setBody(mapOf("senderName" to myName))
                contentType(io.ktor.http.ContentType.Application.Json)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
