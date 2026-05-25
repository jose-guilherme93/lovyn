package com.example.lovyn.data.repository

import com.example.lovyn.data.local.dao.StatusLogDao
import com.example.lovyn.data.local.entity.StatusLogEntity
import com.example.lovyn.data.model.User
import com.example.lovyn.data.model.UserStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LocalUserRepository(private val statusLogDao: StatusLogDao) : IUserRepository {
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
}
