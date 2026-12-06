package com.scrapmetal.pro.domain.repository

import com.scrapmetal.pro.data.local.entity.SupplierEntity
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow

interface SupplierRepository {
    suspend fun insertSupplier(supplier: SupplierEntity): Resource<Unit>
    suspend fun updateSupplier(supplier: SupplierEntity): Resource<Unit>
    suspend fun deleteSupplier(supplier: SupplierEntity): Resource<Unit>
    
    fun getAllSuppliers(): Flow<Resource<List<SupplierEntity>>>
    fun searchSuppliers(query: String): Flow<Resource<List<SupplierEntity>>>
    fun getTopSuppliers(limit: Int): Flow<Resource<List<SupplierEntity>>>
    suspend fun getSupplierById(id: String): Resource<SupplierEntity>
    
    suspend fun syncPendingSuppliers()
    suspend fun restoreFromCloud(): Resource<Unit>
}
