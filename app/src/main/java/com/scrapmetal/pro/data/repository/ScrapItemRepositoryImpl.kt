package com.scrapmetal.pro.data.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.scrapmetal.pro.data.local.dao.ScrapItemDao
import com.scrapmetal.pro.data.mapper.toDomain
import com.scrapmetal.pro.data.mapper.toDomainList
import com.scrapmetal.pro.data.mapper.toEntity
import com.scrapmetal.pro.domain.model.ScrapCategory
import com.scrapmetal.pro.domain.model.ScrapItem
import com.scrapmetal.pro.domain.repository.ScrapItemRepository
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScrapItemRepositoryImpl @Inject constructor(
    private val scrapItemDao: ScrapItemDao,
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) : ScrapItemRepository {

    companion object {
        private const val TAG = "SyncDebug"
    }

    private fun getScrapItemsCollection() = auth.currentUser?.uid?.let {
        firestore.collection("users").document(it).collection("scrap_items")
    }

    override fun getAllItems(warehouseId: String): Flow<Resource<List<ScrapItem>>> {
        return scrapItemDao.getAllItems(warehouseId)
            .map<_, Resource<List<ScrapItem>>> { entities ->
                Resource.Success(entities.toDomainList())
            }
            .catch { e ->
                emit(Resource.Error(e.message ?: "Gagal memuat data inventori"))
            }
    }

    override suspend fun getAllItemsSync(warehouseId: String): Resource<List<ScrapItem>> = withContext(Dispatchers.IO) {
        return@withContext try {
            val entities = scrapItemDao.getAllItemsSync(warehouseId)
            Resource.Success(entities.toDomainList())
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal memuat data inventori")
        }
    }

    override fun getItemsByCategory(
        warehouseId: String,
        category: ScrapCategory
    ): Flow<Resource<List<ScrapItem>>> {
        return scrapItemDao.getItemsByCategory(warehouseId, category.name)
            .map<_, Resource<List<ScrapItem>>> { entities ->
                Resource.Success(entities.toDomainList())
            }
            .catch { e ->
                emit(Resource.Error(e.message ?: "Gagal memuat kategori"))
            }
    }

    override suspend fun getItemById(id: String): Resource<ScrapItem> = withContext(Dispatchers.IO) {
        return@withContext try {
            val entity = scrapItemDao.getItemById(id)
                ?: return@withContext Resource.Error("Item tidak ditemukan")
            Resource.Success(entity.toDomain())
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal memuat item")
        }
    }

    override suspend fun addItem(item: ScrapItem): Resource<ScrapItem> = withContext(Dispatchers.IO) {
        val uid = auth.currentUser?.uid
        Log.d("SyncDebug", "=== addItem START ===")
        Log.d("SyncDebug", "UID: ${uid?.take(8) ?: "NULL"}")
        Log.d("SyncDebug", "Item: ${item.name} (ID: ${item.id})")

        return@withContext try {
            val entity = item.toEntity(isSynced = false)
            scrapItemDao.insertItem(entity)
            Log.d("SyncDebug", "Room INSERT item: OK")

            try {
                val docPath = "users/$uid/scrap_items/${item.id}"
                Log.d("SyncDebug", "Menulis ke Firestore: $docPath")
                val itemMap = hashMapOf<String, Any>(
                    "id" to item.id,
                    "name" to item.name,
                    "category" to item.category.name,
                    "weightKg" to item.weightKg,
                    "pricePerKg" to item.pricePerKg,
                    "stockKg" to item.stockKg,
                    "imageUrl" to (item.imageUrl ?: ""),
                    "description" to (item.description ?: ""),
                    "warehouseId" to item.warehouseId,
                    "createdAt" to item.createdAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    "updatedAt" to item.updatedAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                )
                getScrapItemsCollection()?.document(item.id)?.set(itemMap)?.await()
                Log.d("SyncDebug", "FIRESTORE write item SUKSES: $docPath")
                scrapItemDao.markAsSynced(item.id)
            } catch (e: Exception) {
                Log.e("SyncDebug", "FIRESTORE write item GAGAL: ${e.message}")
            }

            Resource.Success(item)
        } catch (e: Exception) {
            Log.e("SyncDebug", "addItem GAGAL: ${e.message}")
            Resource.Error(e.message ?: "Gagal menambah item")
        }
    }

    override suspend fun updateItem(item: ScrapItem): Resource<ScrapItem> = withContext(Dispatchers.IO) {
        val uid = auth.currentUser?.uid
        Log.d("SyncDebug", "=== updateItem START ===")
        Log.d("SyncDebug", "Item: ${item.name} (ID: ${item.id})")

        return@withContext try {
            val updatedItem = item.copy(updatedAt = java.time.LocalDateTime.now())
            scrapItemDao.updateItem(updatedItem.toEntity(isSynced = false))
            Log.d("SyncDebug", "Room UPDATE item: OK")

            try {
                val docPath = "users/$uid/scrap_items/${item.id}"
                Log.d("SyncDebug", "Menulis ke Firestore: $docPath")
                val itemMap = hashMapOf<String, Any>(
                    "id" to updatedItem.id,
                    "name" to updatedItem.name,
                    "category" to updatedItem.category.name,
                    "weightKg" to updatedItem.weightKg,
                    "pricePerKg" to updatedItem.pricePerKg,
                    "stockKg" to updatedItem.stockKg,
                    "imageUrl" to (updatedItem.imageUrl ?: ""),
                    "description" to (updatedItem.description ?: ""),
                    "warehouseId" to updatedItem.warehouseId,
                    "createdAt" to updatedItem.createdAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    "updatedAt" to updatedItem.updatedAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                )
                getScrapItemsCollection()?.document(updatedItem.id)?.set(itemMap)?.await()
                Log.d("SyncDebug", "FIRESTORE write item SUKSES: $docPath")
                scrapItemDao.markAsSynced(updatedItem.id)
            } catch (e: Exception) {
                Log.e("SyncDebug", "FIRESTORE write item GAGAL: ${e.message}")
            }

            Resource.Success(updatedItem)
        } catch (e: Exception) {
            Log.e("SyncDebug", "updateItem GAGAL: ${e.message}")
            Resource.Error(e.message ?: "Gagal mengupdate item")
        }
    }

    override suspend fun deleteItem(id: String): Resource<Unit> = withContext(Dispatchers.IO) {
        val uid = auth.currentUser?.uid
        Log.d("SyncDebug", "=== deleteItem START ===")
        Log.d("SyncDebug", "Item ID: $id")

        return@withContext try {
            scrapItemDao.deleteItem(id)
            Log.d("SyncDebug", "Room DELETE item: OK")
            try {
                val docPath = "users/$uid/scrap_items/$id"
                Log.d("SyncDebug", "Menulis ke Firestore: $docPath")
                getScrapItemsCollection()?.document(id)?.delete()?.await()
                Log.d("SyncDebug", "FIRESTORE delete item SUKSES: $docPath")
            } catch (e: Exception) {
                Log.e("SyncDebug", "FIRESTORE delete item GAGAL: ${e.message}")
            }
            Resource.Success(Unit)
        } catch (e: Exception) {
            Log.e("SyncDebug", "deleteItem GAGAL: ${e.message}")
            Resource.Error(e.message ?: "Gagal menghapus item")
        }
    }

    override suspend fun updateStock(id: String, newStockKg: Double): Resource<Unit> =
        withContext(Dispatchers.IO) {
            val uid = auth.currentUser?.uid
            Log.d("SyncDebug", "=== updateStock START ===")
            Log.d("SyncDebug", "Item ID: $id, New stock: $newStockKg kg")

            return@withContext try {
                val now = java.time.LocalDateTime.now()
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
                scrapItemDao.updateStock(id, newStockKg, now)
                Log.d("SyncDebug", "Room UPDATE stock: OK")

                // Sync ke Firestore agar HP lain juga dapat update stok
                try {
                    val updatedItem = scrapItemDao.getItemById(id)
                    if (updatedItem != null) {
                        val docPath = "users/$uid/scrap_items/$id"
                        Log.d("SyncDebug", "Menulis ke Firestore: $docPath")
                        val itemMap = hashMapOf<String, Any>(
                            "id" to updatedItem.id,
                            "name" to updatedItem.name,
                            "category" to updatedItem.category,
                            "weightKg" to updatedItem.weightKg,
                            "pricePerKg" to updatedItem.pricePerKg,
                            "stockKg" to updatedItem.stockKg,
                            "imageUrl" to (updatedItem.imageUrl ?: ""),
                            "description" to (updatedItem.description ?: ""),
                            "warehouseId" to updatedItem.warehouseId,
                            "createdAt" to updatedItem.createdAt,
                            "updatedAt" to updatedItem.updatedAt
                        )
                        getScrapItemsCollection()?.document(id)?.set(itemMap)?.await()
                        Log.d("SyncDebug", "FIRESTORE write stock SUKSES: $docPath")
                        scrapItemDao.markAsSynced(id)
                    }
                } catch (e: Exception) {
                    Log.e("SyncDebug", "FIRESTORE write stock GAGAL: ${e.message}")
                }

                Resource.Success(Unit)
            } catch (e: Exception) {
                Log.e("SyncDebug", "updateStock GAGAL: ${e.message}")
                Resource.Error(e.message ?: "Gagal mengupdate stok")
            }
        }

    override fun searchItems(query: String, warehouseId: String): Flow<Resource<List<ScrapItem>>> {
        return scrapItemDao.searchItems(query, warehouseId)
            .map<_, Resource<List<ScrapItem>>> { entities ->
                Resource.Success(entities.toDomainList())
            }
            .catch { e ->
                emit(Resource.Error(e.message ?: "Gagal mencari item"))
            }
    }

    override suspend fun syncFromRemote(warehouseId: String): Resource<Unit> =
        withContext(Dispatchers.IO) {
            val collection = getScrapItemsCollection() ?: return@withContext Resource.Error("User belum login")
            return@withContext try {
                val snapshot = collection
                    .whereEqualTo("warehouseId", warehouseId)
                    .get()
                    .await()

                val items = snapshot.toObjects(ScrapItem::class.java)
                val entities = items.map { it.toEntity(isSynced = true) }
                scrapItemDao.insertItems(entities)

                Resource.Success(Unit)
            } catch (e: Exception) {
                Resource.Error(e.message ?: "Gagal sinkronisasi data")
            }
        }
}
