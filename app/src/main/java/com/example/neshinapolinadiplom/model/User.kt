package com.example.neshinapolinadiplom.model

import java.sql.Timestamp

data class User(
    val id: Int,
    val login: String,
    val email: String,
    val firstName: String?,
    val lastName: String?,
    val middleName: String?,
    val phone: String?,
    val avatarUrl: String?,
    val roleId: Int,
    val roleName: String,
    val isActive: Boolean,
    val createdAt: Timestamp
) {
    val fullName: String
        get() = listOfNotNull(lastName, firstName, middleName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifEmpty { login }
}