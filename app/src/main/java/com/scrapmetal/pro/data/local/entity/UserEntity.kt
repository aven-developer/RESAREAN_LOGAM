package com.scrapmetal.pro.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val role: String, // OWNER or OPERATOR
    val hashedPin: String,
    val createdAt: Long
)
