package com.scrapmetal.pro.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import com.scrapmetal.pro.domain.model.UserThemePreference
import com.scrapmetal.pro.domain.repository.ThemeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext

@Singleton
class ThemeRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dataStore: DataStore<Preferences>
) : ThemeRepository {

    companion object {
        private val KEY_THEME_COLOR = longPreferencesKey("theme_seed_color")
    }

    override fun getThemePreference(): Flow<UserThemePreference> {
        return dataStore.data.map { preferences ->
            val color = preferences[KEY_THEME_COLOR]
            UserThemePreference(seedColor = color)
        }
    }

    override suspend fun saveThemeColor(color: Long?) {
        // Simpan ke SharedPreferences untuk akses sinkron (synchronous) di MainActivity.onCreate()
        val prefs = context.getSharedPreferences("theme_prefs", Context.MODE_PRIVATE)
        if (color == null) {
            prefs.edit().remove("theme_seed_color").apply()
        } else {
            prefs.edit().putLong("theme_seed_color", color).apply()
        }

        // Tetap simpan di DataStore untuk kompatibilitas reaktif
        dataStore.edit { preferences ->
            if (color == null) {
                preferences.remove(KEY_THEME_COLOR)
            } else {
                preferences[KEY_THEME_COLOR] = color
            }
        }
    }
}
