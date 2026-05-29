package com.example.lovyn.data.repository

import com.example.lovyn.data.model.User
import com.example.lovyn.data.model.UserStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class MockUserRepository : IUserRepository {
    override suspend fun getUser(userId: String): User? {
        return User(id = userId, name = "Parceiro Mock", email = "mock@lovyn.com")
    }

    override suspend fun updateStatus(userId: String, status: UserStatus) {
        // Mock update
    }

    override suspend fun fetchPartnerStatus(ip: String): UserStatus? {
        return UserStatus(
            latitude = -23.5505,
            longitude = -46.6333,
            batteryLevel = 90,
            movementState = "stationary",
            mood = "😊"
        )
    }

    override suspend fun sendSaudade(ip: String, myName: String): Boolean {
        return true
    }

    override fun observePartnerStatus(partnerId: String): Flow<UserStatus> = flow {
        var battery = 85
        while (true) {
            emit(UserStatus(
                latitude = -23.5505 + (Math.random() - 0.5) * 0.01,
                longitude = -46.6333 + (Math.random() - 0.5) * 0.01,
                batteryLevel = battery,
                movementState = if (Math.random() > 0.5) "walking" else "stationary",
                mood = "❤️"
            ))
            battery -= 1
            if (battery < 0) battery = 100
            delay(5000)
        }
    }
}
