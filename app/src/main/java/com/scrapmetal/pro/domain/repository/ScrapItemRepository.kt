package com.scrapmetal.pro.domain.repository

import com.scrapmetal.pro.domain.model.ScrapCategory
import com.scrapmetal.pro.domain.model.ScrapItem
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface untuk ScrapItem (domain layer)
 * Implementasi ada di data layer
 */
interface ScrapItemRepository {

    /**
     * Ambil semua item scrap (dari cache lokal, sinkron dengan remote)
     */
    fun getAllItems(warehouseId: String): Flow<Resource<List<ScrapItem>>>
    
    suspend fun getAllItemsSync(warehouseId: String): Resource<List<ScrapItem>>

    /**
     * Ambil item berdasarkan kategori
     */
    fun getItemsByCategory(
        warehouseId: String,
        category: ScrapCategory
    ): Flow<Resource<List<ScrapItem>>>

    /**
     * Ambil satu item by ID
     */
    suspend fun getItemById(id: String): Resource<ScrapItem>

    /**
     * Tambah item baru
     */
    suspend fun addItem(item: ScrapItem): Resource<ScrapItem>

    /**
     * Update item
     */
    suspend fun updateItem(item: ScrapItem): Resource<ScrapItem>

    /**
     * Hapus item
     */
    suspend fun deleteItem(id: String): Resource<Unit>

    /**
     * Update stok item (setelah transaksi)
     */
    suspend fun updateStock(id: String, newStockKg: Double): Resource<Unit>

    /**
     * Cari item berdasarkan nama
     */
    fun searchItems(query: String, warehouseId: String): Flow<Resource<List<ScrapItem>>>

    /**
     * Sinkronisasi data dari Firestore ke Room local
     */
    suspend fun syncFromRemote(warehouseId: String): Resource<Unit>
}
