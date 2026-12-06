package com.scrapmetal.pro.utils

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppPreferencesManager @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        private val KEY_PRICE_REMINDER_ENABLED = booleanPreferencesKey("price_reminder_enabled")
        private val KEY_PRICE_REMINDER_HOUR = intPreferencesKey("price_reminder_hour")
        private val KEY_PRICE_REMINDER_MINUTE = intPreferencesKey("price_reminder_minute")
        private val KEY_BLUETOOTH_PRINTER_ADDRESS = stringPreferencesKey("bluetooth_printer_address")
        private val KEY_BLUETOOTH_PRINTER_NAME = stringPreferencesKey("bluetooth_printer_name")
        private val KEY_TARGET_PENDAPATAN = longPreferencesKey("target_pendapatan")
        private val KEY_DARK_MODE = booleanPreferencesKey("dark_mode")
        private val KEY_FONT_SIZE = stringPreferencesKey("font_size") // "SMALL", "NORMAL", "LARGE"
        private val KEY_PIN_VERIFICATION = booleanPreferencesKey("pin_verification")
        private val KEY_DANA_VIZ = booleanPreferencesKey("dana_viz")
        private val KEY_LOCATION_PERMISSION = booleanPreferencesKey("location_permission")
        private val KEY_BIOMETRIC_LOGIN = booleanPreferencesKey("biometric_login")
    }

    val isPriceReminderEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_PRICE_REMINDER_ENABLED] ?: true }
    val priceReminderHour: Flow<Int> = dataStore.data.map { it[KEY_PRICE_REMINDER_HOUR] ?: 8 }
    val priceReminderMinute: Flow<Int> = dataStore.data.map { it[KEY_PRICE_REMINDER_MINUTE] ?: 0 }
    val bluetoothPrinterAddress: Flow<String> = dataStore.data.map { it[KEY_BLUETOOTH_PRINTER_ADDRESS] ?: "" }
    val bluetoothPrinterName: Flow<String> = dataStore.data.map { it[KEY_BLUETOOTH_PRINTER_NAME] ?: "" }
    val targetPendapatan: Flow<Long> = dataStore.data.map { it[KEY_TARGET_PENDAPATAN] ?: 0L }
    val isDarkMode: Flow<Boolean> = dataStore.data.map { it[KEY_DARK_MODE] ?: false }
    val fontSize: Flow<String> = dataStore.data.map { it[KEY_FONT_SIZE] ?: "NORMAL" }

    // Security Settings
    val isPinVerificationEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_PIN_VERIFICATION] ?: true }
    val isDanaVizEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_DANA_VIZ] ?: true }
    val isLocationPermissionEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_LOCATION_PERMISSION] ?: true }
    val isBiometricLoginEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_BIOMETRIC_LOGIN] ?: false }

    suspend fun setPriceReminderEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_PRICE_REMINDER_ENABLED] = enabled }
    }

    suspend fun setPriceReminderTime(hour: Int, minute: Int) {
        dataStore.edit {
            it[KEY_PRICE_REMINDER_HOUR] = hour
            it[KEY_PRICE_REMINDER_MINUTE] = minute
        }
    }

    suspend fun setBluetoothPrinter(address: String, name: String) {
        dataStore.edit {
            it[KEY_BLUETOOTH_PRINTER_ADDRESS] = address
            it[KEY_BLUETOOTH_PRINTER_NAME] = name
        }
    }

    suspend fun setTargetPendapatan(target: Long) {
        dataStore.edit { it[KEY_TARGET_PENDAPATAN] = target }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        dataStore.edit { it[KEY_DARK_MODE] = enabled }
    }

    suspend fun setFontSize(size: String) {
        dataStore.edit { it[KEY_FONT_SIZE] = size }
    }

    suspend fun setPinVerification(enabled: Boolean) {
        dataStore.edit { it[KEY_PIN_VERIFICATION] = enabled }
    }

    suspend fun setDanaViz(enabled: Boolean) {
        dataStore.edit { it[KEY_DANA_VIZ] = enabled }
    }

    suspend fun setLocationPermission(enabled: Boolean) {
        dataStore.edit { it[KEY_LOCATION_PERMISSION] = enabled }
    }

    suspend fun setBiometricLogin(enabled: Boolean) {
        dataStore.edit { it[KEY_BIOMETRIC_LOGIN] = enabled }
    }
}
