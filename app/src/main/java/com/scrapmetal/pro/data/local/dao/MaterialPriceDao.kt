package com.scrapmetal.pro.data.local.dao

import androidx.room.*
import com.scrapmetal.pro.data.local.entity.MaterialPriceEntity
import com.scrapmetal.pro.data.local.entity.PriceHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MaterialPriceDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(material: MaterialPriceEntity)

    @Update
    suspend fun update(material: MaterialPriceEntity)

    @Delete
    suspend fun delete(material: MaterialPriceEntity)

    @Query("SELECT * FROM material_prices WHERE isActive = 1 ORDER BY name ASC")
    fun getAll(): Flow<List<MaterialPriceEntity>>

    @Query("SELECT * FROM material_prices")
    fun getAllIncludingInactive(): Flow<List<MaterialPriceEntity>>

    @Query("SELECT * FROM material_prices WHERE id = :id")
    suspend fun getById(id: String): MaterialPriceEntity?

    @Transaction
    @Query("SELECT * FROM material_prices WHERE isActive = 1 ORDER BY name ASC")
    fun getAllWithHistory(): Flow<List<MaterialWithHistory>>

    @Query("SELECT * FROM price_history WHERE materialId = :materialId ORDER BY recordedAt DESC LIMIT :limit")
    fun getPriceHistory(materialId: String, limit: Int): Flow<List<PriceHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPriceHistory(history: PriceHistoryEntity)

    @Query("SELECT * FROM material_prices WHERE name LIKE '%' || :query || '%' AND isActive = 1 ORDER BY name ASC")
    fun searchMaterial(query: String): Flow<List<MaterialPriceEntity>>

    @Query("SELECT * FROM material_prices WHERE syncStatus = :status")
    suspend fun getPendingMaterials(status: String = "PENDING"): List<MaterialPriceEntity>
}
