package com.scrapmetal.pro.data.local.dao

import androidx.room.*
import com.scrapmetal.pro.data.local.entity.ScrapItemEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO untuk operasi CRUD ScrapItem di Room
 */
@Dao
abstract class ScrapItemDao {

    @Query("SELECT * FROM scrap_items WHERE warehouseId = :warehouseId ORDER BY name ASC")
    abstract fun getAllItems(warehouseId: String): Flow<List<ScrapItemEntity>>

    @Query("SELECT * FROM scrap_items WHERE warehouseId = :warehouseId ORDER BY name ASC")
    abstract suspend fun getAllItemsSync(warehouseId: String): List<ScrapItemEntity>

    @Query("SELECT * FROM scrap_items WHERE warehouseId = :warehouseId AND category = :category ORDER BY name ASC")
    abstract fun getItemsByCategory(warehouseId: String, category: String): Flow<List<ScrapItemEntity>>

    @Query("SELECT * FROM scrap_items WHERE id = :id")
    abstract suspend fun getItemById(id: String): ScrapItemEntity?

    @Query("SELECT * FROM scrap_items WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    abstract suspend fun getItemByName(name: String): ScrapItemEntity?

    @Query("SELECT * FROM scrap_items WHERE warehouseId = :warehouseId AND name LIKE '%' || :query || '%' ORDER BY name ASC")
    abstract fun searchItems(query: String, warehouseId: String): Flow<List<ScrapItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertItem(item: ScrapItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertItems(items: List<ScrapItemEntity>)

    @Update
    abstract suspend fun updateItem(item: ScrapItemEntity)

    @Query("UPDATE scrap_items SET stockKg = :newStock, updatedAt = :updatedAt, isSynced = 0 WHERE id = :id")
    abstract suspend fun updateStock(id: String, newStock: Double, updatedAt: Long)

    @Query("DELETE FROM scrap_items WHERE id = :id")
    abstract suspend fun deleteItem(id: String)

    @Query("DELETE FROM scrap_items WHERE warehouseId = :warehouseId")
    abstract suspend fun deleteAllByWarehouse(warehouseId: String)

    @Query("SELECT * FROM scrap_items WHERE isSynced = 0")
    abstract suspend fun getUnsyncedItems(): List<ScrapItemEntity>

    @Query("UPDATE scrap_items SET isSynced = 1 WHERE id = :id")
    abstract suspend fun markAsSynced(id: String)

    @Query("SELECT SUM(stockKg * pricePerKg) FROM scrap_items WHERE warehouseId = :warehouseId")
    abstract suspend fun getTotalInventoryValue(warehouseId: String): Double?

    @Query("SELECT COUNT(*) FROM scrap_items WHERE warehouseId = :warehouseId AND stockKg <= :threshold")
    abstract fun getLowStockCount(warehouseId: String, threshold: Double = 100.0): Flow<Int>

    @Transaction
    open suspend fun recalculateAllStock() {
        // Hapus item "Lainnya" dari inventori secara paksa jika ada
        deleteLainnyaFromInventory()
        // Jalankan perhitungan ulang
        internalRecalculateAllStock()
    }

    @Query("""
        DELETE FROM scrap_items WHERE LOWER(TRIM(name)) = 'lainnya'
        OR LOWER(TRIM(name)) IN (
            SELECT LOWER(TRIM(mp.name)) FROM material_prices mp WHERE mp.isActive = 0
        )
        OR NOT EXISTS (
            SELECT 1 FROM material_prices mp 
            WHERE LOWER(TRIM(mp.name)) = LOWER(TRIM(scrap_items.name)) AND mp.isActive = 1
        )
    """)
    abstract suspend fun deleteLainnyaFromInventory()

    @Query("""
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
    """)
    abstract suspend fun internalRecalculateAllStock()
}

