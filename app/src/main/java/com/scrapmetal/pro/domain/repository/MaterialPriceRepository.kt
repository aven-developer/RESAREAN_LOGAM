package com.scrapmetal.pro.domain.repository

import com.scrapmetal.pro.data.local.dao.MaterialWithHistory
import com.scrapmetal.pro.data.local.entity.MaterialPriceEntity
import com.scrapmetal.pro.data.local.entity.PriceHistoryEntity
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow

interface MaterialPriceRepository {
    suspend fun insertMaterialPrice(material: MaterialPriceEntity): Resource<Unit>
    suspend fun updateMaterialPrice(material: MaterialPriceEntity, newPrice: Long? = null): Resource<Unit>
    suspend fun updatePrice(materialId: String, newPrice: Long): Resource<Unit>
    suspend fun deleteMaterialPrice(material: MaterialPriceEntity): Resource<Unit>
    
    fun getAllMaterialsWithHistory(): Flow<Resource<List<MaterialWithHistory>>>
    fun getAllMaterialsIncludingInactive(): Flow<Resource<List<MaterialPriceEntity>>>
    fun searchMaterial(query: String): Flow<Resource<List<MaterialPriceEntity>>>
    fun getPriceHistory(materialId: String, limit: Int): Flow<Resource<List<PriceHistoryEntity>>>
    suspend fun getMaterialById(id: String): Resource<MaterialPriceEntity>
    
    suspend fun syncPendingMaterials()
    suspend fun restoreFromCloud(): Resource<Unit>
}
