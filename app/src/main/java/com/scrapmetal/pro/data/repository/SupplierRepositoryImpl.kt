package com.scrapmetal.pro.data.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.scrapmetal.pro.data.local.dao.SupplierDao
import com.scrapmetal.pro.data.local.entity.SupplierEntity
import com.scrapmetal.pro.data.local.entity.SyncStatus
import com.scrapmetal.pro.domain.repository.SupplierRepository
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class SupplierRepositoryImpl @Inject constructor(
    private val supplierDao: SupplierDao,
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) : SupplierRepository {

    companion object {
        private const val TAG = "SyncDebug"
    }

    private fun getSupplierCollection() = auth.currentUser?.uid?.let {
        firestore.collection("users").document(it).collection("suppliers")
    }

    override suspend fun insertSupplier(supplier: SupplierEntity): Resource<Unit> {
        val uid = auth.currentUser?.uid
        Log.d(TAG, "=== insertSupplier START ===")
        Log.d(TAG, "UID: ${uid?.take(8) ?: "NULL"}")

        return try {
            val pendingSupplier = supplier.copy(syncStatus = SyncStatus.PENDING)
            supplierDao.insert(pendingSupplier)
            Log.d(TAG, "Room INSERT supplier: OK")
            pushSupplierToFirestore(pendingSupplier)
            Resource.Success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "insertSupplier GAGAL: ${e.message}")
            Resource.Error(e.message ?: "Gagal menyimpan pemasok")
        }
    }

    override suspend fun updateSupplier(supplier: SupplierEntity): Resource<Unit> {
        return try {
            val pendingSupplier = supplier.copy(syncStatus = SyncStatus.PENDING)
            supplierDao.update(pendingSupplier)
            pushSupplierToFirestore(pendingSupplier)
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal memperbarui pemasok")
        }
    }

    override suspend fun deleteSupplier(supplier: SupplierEntity): Resource<Unit> {
        return try {
            supplierDao.delete(supplier)
            getSupplierCollection()?.document(supplier.id)?.delete()?.await()
            Log.d(TAG, "FIRESTORE delete supplier: OK")
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal menghapus pemasok")
        }
    }

    override fun getAllSuppliers(): Flow<Resource<List<SupplierEntity>>> {
        return supplierDao.getAll()
            .map { Resource.Success(it) as Resource<List<SupplierEntity>> }
            .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }
    }

    override fun searchSuppliers(query: String): Flow<Resource<List<SupplierEntity>>> {
        return supplierDao.searchByName(query)
            .map { Resource.Success(it) as Resource<List<SupplierEntity>> }
            .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }
    }

    override fun getTopSuppliers(limit: Int): Flow<Resource<List<SupplierEntity>>> {
        return supplierDao.getTopSuppliers(limit)
            .map { Resource.Success(it) as Resource<List<SupplierEntity>> }
            .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }
    }

    override suspend fun getSupplierById(id: String): Resource<SupplierEntity> {
        return try {
            val result = supplierDao.getById(id)
            if (result != null) Resource.Success(result)
            else Resource.Error("Pemasok tidak ditemukan")
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Terjadi kesalahan")
        }
    }

    override suspend fun syncPendingSuppliers() {
        val collection = getSupplierCollection() ?: return
        try {
            val pendingSuppliers = supplierDao.getPendingSuppliers()
            for (supplier in pendingSuppliers) {
                try {
                    pushSupplierToFirestore(supplier)
                } catch (e: Exception) {
                    Log.e(TAG, "syncPendingSuppliers GAGAL: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "syncPendingSuppliers ERROR: ${e.message}")
        }
    }

    override suspend fun restoreFromCloud(): Resource<Unit> {
        val collection = getSupplierCollection() ?: return Resource.Error("User belum login")
        return try {
            val snapshot = collection.get().await()
            for (document in snapshot.documents) {
                try {
                    val supplier = document.toObject(SupplierEntity::class.java) ?: continue
                    supplierDao.insert(supplier.copy(syncStatus = SyncStatus.SYNCED))
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal memulihkan data pemasok dari Cloud")
        }
    }

    private suspend fun pushSupplierToFirestore(supplier: SupplierEntity) {
        withContext(Dispatchers.IO) {
            val uid = auth.currentUser?.uid
            val collection = getSupplierCollection()
            if (collection == null) {
                Log.e(TAG, "pushSupplierToFirestore: collection NULL! uid=${uid?.take(8)}")
                throw Exception("Auth gagal: UID=$uid. Silakan login ulang.")
            }
            val docPath = "users/$uid/suppliers/${supplier.id}"
            try {
                val supplierMap = hashMapOf<String, Any>(
                    "id" to supplier.id,
                    "name" to supplier.name,
                    "phone" to supplier.phone,
                    "address" to supplier.address,
                    "totalTransactions" to supplier.totalTransactions,
                    "totalValue" to supplier.totalValue,
                    "createdAt" to supplier.createdAt
                )
                collection.document(supplier.id).set(supplierMap).await()
                Log.d(TAG, "FIRESTORE write supplier SUKSES: $docPath")
                supplierDao.update(supplier.copy(syncStatus = SyncStatus.SYNCED))
            } catch (e: Exception) {
                Log.e(TAG, "FIRESTORE write supplier GAGAL: $docPath - ${e.message}")
                throw e
            }
        }
    }
}
