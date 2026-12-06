package com.scrapmetal.pro.data.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.scrapmetal.pro.data.local.dao.MaterialPriceDao
import com.scrapmetal.pro.data.local.dao.MaterialWithHistory
import com.scrapmetal.pro.data.local.entity.MaterialPriceEntity
import com.scrapmetal.pro.data.local.entity.PriceHistoryEntity
import com.scrapmetal.pro.data.local.entity.SyncStatus
import com.scrapmetal.pro.domain.repository.MaterialPriceRepository
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject

class MaterialPriceRepositoryImpl @Inject constructor(
    private val materialPriceDao: MaterialPriceDao,
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) : MaterialPriceRepository {

    companion object {
        private const val TAG = "SyncDebug"
    }

    private fun getMaterialCollection() = auth.currentUser?.uid?.let {
        firestore.collection("users").document(it).collection("material_prices")
    }

    override suspend fun insertMaterialPrice(material: MaterialPriceEntity): Resource<Unit> {
        val uid = auth.currentUser?.uid
        Log.d(TAG, "=== insertMaterialPrice START ===")
        Log.d(TAG, "UID: ${uid?.take(8) ?: "NULL"}")

        return try {
            val pendingMaterial = material.copy(syncStatus = SyncStatus.PENDING)
            materialPriceDao.insert(pendingMaterial)
            Log.d(TAG, "Room INSERT material: OK")

            val history = PriceHistoryEntity(
                materialId = pendingMaterial.id,
                price = pendingMaterial.currentPrice,
                recordedAt = pendingMaterial.updatedAt
            )
            materialPriceDao.insertPriceHistory(history)
            Log.d(TAG, "Room INSERT price history: OK")

            pushMaterialToFirestore(pendingMaterial)
            Resource.Success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "insertMaterialPrice GAGAL: ${e.message}")
            Resource.Error(e.message ?: "Gagal menyimpan harga material")
        }
    }

    override suspend fun updateMaterialPrice(material: MaterialPriceEntity, newPrice: Long?): Resource<Unit> {
        return try {
            var pendingMaterial = material.copy(syncStatus = SyncStatus.PENDING, updatedAt = System.currentTimeMillis())

            if (newPrice != null) {
                pendingMaterial = pendingMaterial.copy(currentPrice = newPrice)
                val history = PriceHistoryEntity(
                    materialId = pendingMaterial.id,
                    price = newPrice,
                    recordedAt = pendingMaterial.updatedAt
                )
                materialPriceDao.insertPriceHistory(history)
            }

            materialPriceDao.update(pendingMaterial)
            pushMaterialToFirestore(pendingMaterial)
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal memperbarui harga material")
        }
    }

    override suspend fun updatePrice(materialId: String, newPrice: Long): Resource<Unit> {
        return try {
            val material = materialPriceDao.getById(materialId)
                ?: return Resource.Error("Material dengan ID $materialId tidak ditemukan")
            updateMaterialPrice(material, newPrice)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal memperbarui harga material")
        }
    }

    override suspend fun deleteMaterialPrice(material: MaterialPriceEntity): Resource<Unit> {
        return try {
            materialPriceDao.delete(material)
            getMaterialCollection()?.document(material.id)?.delete()?.await()
            Log.d(TAG, "FIRESTORE delete material: OK")
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal menghapus material")
        }
    }

    override fun getAllMaterialsWithHistory(): Flow<Resource<List<MaterialWithHistory>>> {
        return materialPriceDao.getAllWithHistory()
            .map { Resource.Success(it) as Resource<List<MaterialWithHistory>> }
            .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }
    }

    override fun getAllMaterialsIncludingInactive(): Flow<Resource<List<MaterialPriceEntity>>> {
        return materialPriceDao.getAllIncludingInactive()
            .map { Resource.Success(it) as Resource<List<MaterialPriceEntity>> }
            .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }
    }

    override fun searchMaterial(query: String): Flow<Resource<List<MaterialPriceEntity>>> {
        return materialPriceDao.searchMaterial(query)
            .map { Resource.Success(it) as Resource<List<MaterialPriceEntity>> }
            .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }
    }

    override fun getPriceHistory(materialId: String, limit: Int): Flow<Resource<List<PriceHistoryEntity>>> {
        return materialPriceDao.getPriceHistory(materialId, limit)
            .map { Resource.Success(it) as Resource<List<PriceHistoryEntity>> }
            .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }
    }

    override suspend fun getMaterialById(id: String): Resource<MaterialPriceEntity> {
        return try {
            val result = materialPriceDao.getById(id)
            if (result != null) Resource.Success(result)
            else Resource.Error("Material tidak ditemukan")
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Terjadi kesalahan")
        }
    }

    override suspend fun syncPendingMaterials() {
        val collection = getMaterialCollection() ?: return
        try {
            val pendingMaterials = materialPriceDao.getPendingMaterials()
            for (material in pendingMaterials) {
                try {
                    pushMaterialToFirestore(material)
                } catch (e: Exception) {
                    Log.e(TAG, "syncPendingMaterials GAGAL: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "syncPendingMaterials ERROR: ${e.message}")
        }
    }

    override suspend fun restoreFromCloud(): Resource<Unit> {
        val collection = getMaterialCollection() ?: return Resource.Error("User belum login")
        return try {
            val snapshot = collection.get().await()
            for (document in snapshot.documents) {
                try {
                    val material = document.toObject(MaterialPriceEntity::class.java) ?: continue
                    materialPriceDao.insert(material.copy(syncStatus = SyncStatus.SYNCED))
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal memulihkan data material dari Cloud")
        }
    }

    private suspend fun pushMaterialToFirestore(material: MaterialPriceEntity) {
        withContext(Dispatchers.IO) {
            val uid = auth.currentUser?.uid
            val collection = getMaterialCollection()
            if (collection == null) {
                Log.e(TAG, "pushMaterialToFirestore: collection NULL! uid=${uid?.take(8)}")
                return@withContext
            }
            val docPath = "users/$uid/material_prices/${material.id}"
            try {
                val materialMap = hashMapOf<String, Any>(
                    "id" to material.id,
                    "name" to material.name,
                    "unit" to material.unit,
                    "currentPrice" to material.currentPrice,
                    "updatedAt" to material.updatedAt,
                    "isActive" to material.isActive
                )
                collection.document(material.id).set(materialMap).await()
                Log.d(TAG, "FIRESTORE write material SUKSES: $docPath")
                materialPriceDao.update(material.copy(syncStatus = SyncStatus.SYNCED))
            } catch (e: Exception) {
                Log.e(TAG, "FIRESTORE write material GAGAL: $docPath - ${e.message}")
                throw e
            }
        }
    }
}
