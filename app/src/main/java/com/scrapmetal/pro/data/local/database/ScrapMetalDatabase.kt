package com.scrapmetal.pro.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.scrapmetal.pro.data.local.dao.*
import com.scrapmetal.pro.data.local.entity.*

/**
 * Room Database utama ScrapMetal Pro
 * Version: 2 (Skema Baru)
 */
@Database(
    entities = [
        TransactionEntity::class,
        TransactionItemEntity::class,
        SupplierEntity::class,
        MaterialPriceEntity::class,
        PriceHistoryEntity::class,
        ExpenseEntity::class,
        UserEntity::class,
        ScrapItemEntity::class
    ],
    version = 9,
    exportSchema = true
)
abstract class ScrapMetalDatabase : RoomDatabase() {

    // DAOs
    abstract fun transactionDao(): TransactionDao
    abstract fun supplierDao(): SupplierDao
    abstract fun materialPriceDao(): MaterialPriceDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun scrapItemDao(): ScrapItemDao

    companion object {
        const val DATABASE_NAME = "scrap_metal_db"
        
        val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE transactions ADD COLUMN type TEXT NOT NULL DEFAULT 'PURCHASE'")
            }
        }

        val MIGRATION_7_8 = object : androidx.room.migration.Migration(7, 8) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE material_prices ADD COLUMN isActive INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_8_9 = object : androidx.room.migration.Migration(8, 9) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("UPDATE material_prices SET isActive = 0 WHERE id LIKE 'mat_%' AND id NOT IN ('mat_super', 'mat_campur', 'mat_kuningan', 'mat_tembaga', 'mat_almunium')")
            }
        }
    }
}
