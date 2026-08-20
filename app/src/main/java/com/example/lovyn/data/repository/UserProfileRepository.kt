package com.example.lovyn.data.repository

import android.content.Context
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.UserProfileEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class UserProfileRepository(context: Context) {
    private val db = DatabaseProvider.getDatabase(context)
    private val userProfileDao = db.userProfileDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun getProfile(): StateFlow<UserProfileEntity?> {
        return userProfileDao.getProfile()
            .stateIn(scope, SharingStarted.WhileSubscribed(5000), null)
    }

    suspend fun getProfileSync(): UserProfileEntity? {
        return userProfileDao.getProfileSync()
    }

    suspend fun saveProfile(profile: UserProfileEntity): Long {
        return userProfileDao.upsert(profile)
    }

    suspend fun updateHostname(id: Long, hostname: String) {
        userProfileDao.updateHostname(id, hostname)
    }

    suspend fun saveOrCreateProfile(
        displayName: String,
        email: String = "",
        dateOfBirth: String = "",
        deviceHostname: String = ""
    ): Long {
        val existing = getProfileSync()
        return if (existing != null) {
            saveProfile(existing.copy(
                displayName = displayName,
                email = email,
                dateOfBirth = dateOfBirth,
                deviceHostname = deviceHostname,
                updatedAt = System.currentTimeMillis()
            ))
        } else {
            saveProfile(UserProfileEntity(
                displayName = displayName,
                email = email,
                dateOfBirth = dateOfBirth,
                deviceHostname = deviceHostname
            ))
        }
    }
}
