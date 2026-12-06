package com.scrapmetal.pro.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import androidx.room.RoomDatabase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.storage.FirebaseStorage
import com.scrapmetal.pro.data.local.database.ScrapMetalDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

// Extension property untuk DataStore
val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "scrap_metal_prefs")

/**
 * Hilt Module: Menyediakan core instances (Database, Firebase, DataStore)
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    // ==========================================
    // ROOM DATABASE
    // ==========================================
    @Provides
    @Singleton
    fun provideScrapMetalDatabase(
        @ApplicationContext context: Context
    ): ScrapMetalDatabase {
        return Room.databaseBuilder(
            context,
            ScrapMetalDatabase::class.java,
            ScrapMetalDatabase.DATABASE_NAME
        )
            .addMigrations(ScrapMetalDatabase.MIGRATION_6_7, ScrapMetalDatabase.MIGRATION_7_8, ScrapMetalDatabase.MIGRATION_8_9)
            .fallbackToDestructiveMigration() // Gunakan Migration saat production
            .addCallback(object : RoomDatabase.Callback() {
                override fun onOpen(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    super.onOpen(db)
                    val time = System.currentTimeMillis()
                    // 1. Insert default material prices safely (only if not exists)
                    db.execSQL("INSERT OR IGNORE INTO material_prices (id, name, unit, currentPrice, updatedAt, syncStatus, isActive) VALUES ('mat_super', 'Besi Super', 'kg', 6500, $time, 'SYNCED', 1)")
                    db.execSQL("INSERT OR IGNORE INTO material_prices (id, name, unit, currentPrice, updatedAt, syncStatus, isActive) VALUES ('mat_campur', 'Besi Campur', 'kg', 5000, $time, 'SYNCED', 1)")
                    db.execSQL("INSERT OR IGNORE INTO material_prices (id, name, unit, currentPrice, updatedAt, syncStatus, isActive) VALUES ('mat_kuningan', 'Kuningan', 'kg', 65000, $time, 'SYNCED', 1)")
                    db.execSQL("INSERT OR IGNORE INTO material_prices (id, name, unit, currentPrice, updatedAt, syncStatus, isActive) VALUES ('mat_tembaga', 'Tembaga', 'kg', 105000, $time, 'SYNCED', 1)")
                    db.execSQL("INSERT OR IGNORE INTO material_prices (id, name, unit, currentPrice, updatedAt, syncStatus, isActive) VALUES ('mat_almunium', 'Aluminium', 'kg', 18000, $time, 'SYNCED', 1)")

                    // 2. Insert default standard items into inventory (scrap_items)
                    db.execSQL("INSERT OR IGNORE INTO scrap_items (id, name, category, weightKg, pricePerKg, stockKg, warehouseId, createdAt, updatedAt, isSynced, description) VALUES ('item_super', 'Besi Super', 'BESI_TUA', 0.0, 6500.0, 0.0, 'warehouse_main_01', $time, $time, 1, 'Standar')")
                    db.execSQL("INSERT OR IGNORE INTO scrap_items (id, name, category, weightKg, pricePerKg, stockKg, warehouseId, createdAt, updatedAt, isSynced, description) VALUES ('item_campur', 'Besi Campur', 'BESI_TUA', 0.0, 5000.0, 0.0, 'warehouse_main_01', $time, $time, 1, 'Standar')")
                    db.execSQL("INSERT OR IGNORE INTO scrap_items (id, name, category, weightKg, pricePerKg, stockKg, warehouseId, createdAt, updatedAt, isSynced, description) VALUES ('item_kuningan', 'Kuningan', 'KUNINGAN', 0.0, 65000.0, 0.0, 'warehouse_main_01', $time, $time, 1, 'Standar')")
                    db.execSQL("INSERT OR IGNORE INTO scrap_items (id, name, category, weightKg, pricePerKg, stockKg, warehouseId, createdAt, updatedAt, isSynced, description) VALUES ('item_tembaga', 'Tembaga', 'TEMBAGA', 0.0, 105000.0, 0.0, 'warehouse_main_01', $time, $time, 1, 'Standar')")
                    db.execSQL("INSERT OR IGNORE INTO scrap_items (id, name, category, weightKg, pricePerKg, stockKg, warehouseId, createdAt, updatedAt, isSynced, description) VALUES ('item_almunium', 'Aluminium', 'ALUMINIUM', 0.0, 18000.0, 0.0, 'warehouse_main_01', $time, $time, 1, 'Standar')")

                    // 3. Hapus duplikat di material_prices (menyimpan 1 saja per nama)
                    db.execSQL("""
                        DELETE FROM material_prices 
                        WHERE id NOT IN (
                            SELECT MIN(id) 
                            FROM material_prices 
                            GROUP BY LOWER(TRIM(name))
                        )
                    """.trimIndent())

                    // 4. Hapus duplikat di scrap_items (menyimpan 1 saja per nama)
                    db.execSQL("""
                        DELETE FROM scrap_items 
                        WHERE id NOT IN (
                            SELECT MIN(id) 
                            FROM scrap_items 
                            GROUP BY LOWER(TRIM(name))
                        )
                    """.trimIndent())

                    // 5. Hitung ulang total stok otomatis dari riwayat transaksi yang sudah tersimpan
                    db.execSQL("""
                        UPDATE scrap_items 
                        SET stockKg = (
                            SELECT COALESCE(
                                SUM(
                                    CASE 
                                        WHEN t.type = 'SALE' THEN -ti.weight 
                                        ELSE ti.weight 
                                    END
                                ), 0.0
                            )
                            FROM transaction_items ti
                            JOIN transactions t ON ti.transactionId = t.id
                            JOIN material_prices mp ON ti.materialId = mp.id
                            WHERE LOWER(TRIM(mp.name)) = LOWER(TRIM(scrap_items.name))
                        )
                        WHERE EXISTS (
                            SELECT 1 FROM material_prices mp 
                            WHERE LOWER(TRIM(mp.name)) = LOWER(TRIM(scrap_items.name)) AND mp.isActive = 1
                        )
                    """.trimIndent())
                }
            })
            .build()
    }

    // ==========================================
    // FIREBASE
    // ==========================================
    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun provideFirebaseFirestore(): FirebaseFirestore {
        return FirebaseFirestore.getInstance().apply {
            // Aktifkan offline persistence
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setPersistenceEnabled(true)
                .setCacheSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                .build()
        }
    }

    @Provides
    @Singleton
    fun provideFirebaseStorage(): FirebaseStorage = FirebaseStorage.getInstance()

    // ==========================================
    // DATASTORE / PREFERENCES
    // ==========================================
    @Provides
    @Singleton
    fun provideDataStore(
        @ApplicationContext context: Context
    ): DataStore<Preferences> {
        return context.dataStore
    }
}
