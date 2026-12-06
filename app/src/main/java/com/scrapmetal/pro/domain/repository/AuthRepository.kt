package com.scrapmetal.pro.domain.repository

import com.scrapmetal.pro.data.local.entity.UserEntity
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    suspend fun login(email: String, password: String): Resource<com.scrapmetal.pro.domain.model.User>
    suspend fun register(name: String, email: String, password: String, phone: String): Resource<com.scrapmetal.pro.domain.model.User>
    suspend fun logout(): Resource<Unit>
    suspend fun verifyPin(pin: String): Boolean
    fun getCurrentUser(): Flow<com.scrapmetal.pro.domain.model.User?>
    suspend fun sendPasswordResetEmail(email: String): Resource<Unit>
    suspend fun updateProfile(user: com.scrapmetal.pro.domain.model.User): Resource<com.scrapmetal.pro.domain.model.User>
    fun isLoggedIn(): Boolean
    suspend fun refreshToken(): Resource<String>
}
