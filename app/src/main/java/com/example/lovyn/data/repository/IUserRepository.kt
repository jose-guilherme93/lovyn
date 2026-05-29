package com.example.lovyn.data.repository

import com.example.lovyn.data.model.User
import com.example.lovyn.data.model.UserStatus
import kotlinx.coroutines.flow.Flow

interface IUserRepository {
    suspend fun getUser(userId: String): User?
    suspend fun updateStatus(userId: String, status: UserStatus)
    fun observePartnerStatus(partnerId: String): Flow<UserStatus>
    suspend fun fetchPartnerStatus(ip: String): UserStatus?
    suspend fun sendSaudade(ip: String, myName: String): Boolean
}
