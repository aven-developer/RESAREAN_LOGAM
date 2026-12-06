package com.scrapmetal.pro.domain.repository

import com.scrapmetal.pro.domain.model.UserThemePreference
import kotlinx.coroutines.flow.Flow

interface ThemeRepository {
    fun getThemePreference(): Flow<UserThemePreference>
    suspend fun saveThemeColor(color: Long?) // null = reset ke default
}
