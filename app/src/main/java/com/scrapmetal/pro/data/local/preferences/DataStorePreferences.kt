package com.scrapmetal.pro.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.scrapmetal.pro.domain.repository.BusinessProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class DataStorePreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        val NOTIFICATION_ENABLED = booleanPreferencesKey("notification_enabled")
        val BUSINESS_NAME = stringPreferencesKey("business_name")
        val OWNER_NAME = stringPreferencesKey("owner_name")
        val WHATSAPP = stringPreferencesKey("whatsapp_number")
        val PHOTO_PATH = stringPreferencesKey("profile_photo_path")
        val THEME_MODE = intPreferencesKey("theme_mode") // 0=System, 1=Light, 2=Dark
    }

    val notificationEnabledFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[NOTIFICATION_ENABLED] ?: true
    }

    val themeModeFlow: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[THEME_MODE] ?: 0 // Default ke 0 (System)
    }

    suspend fun getBusinessProfileSync(): BusinessProfile {
        val prefs = context.dataStore.data.first()
        return BusinessProfile(
            businessName = prefs[BUSINESS_NAME] ?: "RESAREAN LOGAM",
            ownerName = prefs[OWNER_NAME] ?: "Juragan",
            whatsappNumber = prefs[WHATSAPP] ?: "",
            photoPath = prefs[PHOTO_PATH] ?: ""
        )
    }

    suspend fun saveBusinessProfile(businessName: String, ownerName: String, whatsapp: String) {
        context.dataStore.edit { preferences ->
            preferences[BUSINESS_NAME] = businessName
            preferences[OWNER_NAME] = ownerName
            preferences[WHATSAPP] = whatsapp
        }
    }

    suspend fun savePhotoPath(path: String) {
        context.dataStore.edit { preferences ->
            preferences[PHOTO_PATH] = path
        }
    }

    suspend fun getPhotoPath(): String {
        return context.dataStore.data.first()[PHOTO_PATH] ?: ""
    }

    suspend fun saveNotificationEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[NOTIFICATION_ENABLED] = enabled
        }
    }

    suspend fun saveThemeMode(mode: Int) {
        context.dataStore.edit { preferences ->
            preferences[THEME_MODE] = mode
        }
    }
}
