package com.example.lovyn.data.model

import kotlinx.serialization.Serializable

data class User(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val profilePictureUrl: String = "",
    val partnerId: String? = null,
    val coupleId: String? = null,
    val status: UserStatus = UserStatus()
)
