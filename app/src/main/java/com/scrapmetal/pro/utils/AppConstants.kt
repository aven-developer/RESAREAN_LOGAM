package com.scrapmetal.pro.utils

import java.util.UUID

/**
 * Generator ID unik untuk transaksi, item, dll.
 */
object IdGenerator {
    fun generate(): String = UUID.randomUUID().toString()
    fun generateShort(): String = UUID.randomUUID().toString().replace("-", "").take(12).uppercase()
}

/**
 * Konstanta global aplikasi
 */
object AppConstants {
    const val PREF_KEY_WAREHOUSE_ID = "active_warehouse_id"
    const val PREF_KEY_USER_ID = "current_user_id"
    const val PREF_KEY_THEME = "app_theme"
    const val PREF_KEY_ONBOARDED = "has_onboarded"
    const val PREF_KEY_BIOMETRIC = "biometric_enabled"

    // WorkManager tags
    const val WORK_SYNC_DATA = "sync_data_work"
    const val WORK_BACKUP = "backup_work"

    // Stok minimum sebelum alert (kg)
    const val LOW_STOCK_THRESHOLD_KG = 100.0

    // Pagination
    const val PAGE_SIZE = 20

    // Firebase collections
    const val COL_SCRAP_ITEMS = "scrap_items"
    const val COL_TRANSACTIONS = "transactions"
    const val COL_USERS = "users"
    const val COL_WAREHOUSES = "warehouses"
    const val COL_PRICE_HISTORY = "price_history"
}
