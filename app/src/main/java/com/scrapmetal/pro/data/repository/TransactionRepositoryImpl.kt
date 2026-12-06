package com.scrapmetal.pro.data.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.scrapmetal.pro.data.local.dao.DailyIncome
import com.scrapmetal.pro.data.local.dao.MaterialIncomeSummary
import com.scrapmetal.pro.data.local.dao.SupplierDao
import com.scrapmetal.pro.data.local.dao.TransactionDao
import com.scrapmetal.pro.data.local.dao.TransactionWithItems
import com.scrapmetal.pro.data.local.dao.MaterialPriceDao
import com.scrapmetal.pro.data.local.dao.ScrapItemDao
import com.scrapmetal.pro.data.local.entity.ScrapItemEntity
import com.scrapmetal.pro.data.local.entity.SyncStatus
import com.scrapmetal.pro.data.local.entity.TransactionEntity
import com.scrapmetal.pro.data.local.entity.TransactionItemEntity
import com.scrapmetal.pro.domain.repository.TransactionRepository
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class TransactionRepositoryImpl @Inject constructor(
    private val transactionDao: TransactionDao,
    private val supplierDao: SupplierDao,
    private val materialPriceDao: MaterialPriceDao,
    private val scrapItemDao: ScrapItemDao,
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) : TransactionRepository {

    companion object {
        private const val TAG = "SyncDebug"
    }

    private fun getTransactionCollection() = auth.currentUser?.uid?.let {
        firestore.collection("users").document(it).collection("transactions")
    }

    private fun getSupplierCollection() = auth.currentUser?.uid?.let {
        firestore.collection("users").document(it).collection("suppliers")
    }

    private fun getScrapItemsCollection() = auth.currentUser?.uid?.let {
        firestore.collection("users").document(it).collection("scrap_items")
    }

    override suspend fun createTransaction(transaction: TransactionEntity, items: List<TransactionItemEntity>): Resource<Unit> {
        val uid = auth.currentUser?.uid
        Log.d(TAG, "=== createTransaction START ===")
        Log.d(TAG, "UID: ${uid?.take(8) ?: "NULL"}")

        return try {
            val pendingTx = transaction.copy(syncStatus = SyncStatus.PENDING)

            // 1. Simpan ke Room
            transactionDao.insert(pendingTx)
            transactionDao.insertItems(items)
            Log.d(TAG, "Room INSERT tx+items: OK")

            // 2. Push transaksi ke Firestore (AWAIT)
            pushTransactionToFirestore(pendingTx, items)

            // 3. Update supplier stats + push ke Firestore (AWAIT)
            val supplier = supplierDao.getById(transaction.supplierId)
            if (supplier != null) {
                val updatedSupplier = supplier.copy(
                    totalTransactions = supplier.totalTransactions + 1,
                    totalValue = supplier.totalValue + transaction.totalPrice
                )
                supplierDao.update(updatedSupplier)
                pushSupplierToFirestore(updatedSupplier)
            }

            // 4. Update stok + push ke Firestore (AWAIT)
            val scrapItemsCol = getScrapItemsCollection()
            for (item in items) {
                val material = materialPriceDao.getById(item.materialId)
                if (material == null || !material.isActive) continue

                val materialName = material.name.trim()
                val scrapItem = scrapItemDao.getItemByName(materialName)
                if (scrapItem != null) {
                    val newStock = if (transaction.type == "SALE") {
                        if (scrapItem.stockKg < item.weight) {
                            return Resource.Error("Stok ${material.name} tidak mencukupi (tersedia: ${String.format("%.2f", scrapItem.stockKg).trimEnd('0').trimEnd('.')} kg, dibutuhkan: ${String.format("%.2f", item.weight).trimEnd('0').trimEnd('.')} kg)")
                        }
                        scrapItem.stockKg - item.weight
                    } else {
                        scrapItem.stockKg + item.weight
                    }
                    scrapItemDao.updateStock(scrapItem.id, newStock, System.currentTimeMillis())
                    // Push stok ke Firestore
                    val updated = scrapItemDao.getItemById(scrapItem.id)
                    if (updated != null) {
                        val updatedScrapMap = hashMapOf<String, Any>(
                            "id" to updated.id,
                            "name" to updated.name,
                            "category" to updated.category,
                            "weightKg" to updated.weightKg,
                            "pricePerKg" to updated.pricePerKg,
                            "stockKg" to updated.stockKg,
                            "imageUrl" to (updated.imageUrl ?: ""),
                            "description" to (updated.description ?: ""),
                            "warehouseId" to updated.warehouseId,
                            "createdAt" to updated.createdAt,
                            "updatedAt" to updated.updatedAt
                        )
                        scrapItemsCol?.document(updated.id)?.set(updatedScrapMap)?.await()
                        Log.d(TAG, "FIRESTORE stok ${updated.name}: OK")
                    }
                } else {
                    val initialStock = if (transaction.type == "SALE") 0.0 else item.weight
                    val newItem = ScrapItemEntity(
                        id = "item_${System.currentTimeMillis()}_${(0..9999).random()}",
                        name = materialName,
                        category = mapMaterialToCategory(materialName),
                        weightKg = 0.0,
                        pricePerKg = item.pricePerKg.toDouble(),
                        stockKg = initialStock,
                        imageUrl = null,
                        description = "Material standar",
                        warehouseId = "warehouse_main_01",
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis(),
                        isSynced = false
                    )
                    scrapItemDao.insertItem(newItem)
                    val newScrapMap = hashMapOf<String, Any>(
                        "id" to newItem.id,
                        "name" to newItem.name,
                        "category" to newItem.category,
                        "weightKg" to newItem.weightKg,
                        "pricePerKg" to newItem.pricePerKg,
                        "stockKg" to newItem.stockKg,
                        "imageUrl" to (newItem.imageUrl ?: ""),
                        "description" to (newItem.description ?: ""),
                        "warehouseId" to newItem.warehouseId,
                        "createdAt" to newItem.createdAt,
                        "updatedAt" to newItem.updatedAt
                    )
                    scrapItemsCol?.document(newItem.id)?.set(newScrapMap)?.await()
                    scrapItemDao.markAsSynced(newItem.id)
                    Log.d(TAG, "FIRESTORE scrap_item baru ${newItem.name}: OK")
                }
            }

            Log.d(TAG, "=== createTransaction SELESAI ===")
            Resource.Success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "createTransaction GAGAL: ${e.message}")
            Resource.Error(e.message ?: "Gagal membuat transaksi")
        }
    }

    override suspend fun updateTransaction(transaction: TransactionEntity): Resource<Unit> {
        return try {
            val pendingTx = transaction.copy(syncStatus = SyncStatus.PENDING)
            transactionDao.update(pendingTx)
            pushTransactionToFirestore(pendingTx, emptyList())
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal memperbarui transaksi")
        }
    }

    override suspend fun deleteTransaction(transaction: TransactionEntity): Resource<Unit> {
        return try {
            val transactionWithItems = transactionDao.getById(transaction.id)

            transactionDao.delete(transaction)
            getTransactionCollection()?.document(transaction.id)?.delete()?.await()
            Log.d(TAG, "FIRESTORE delete transaksi: OK")

            val supplier = supplierDao.getById(transaction.supplierId)
            if (supplier != null) {
                val updatedSupplier = supplier.copy(
                    totalTransactions = maxOf(0, supplier.totalTransactions - 1),
                    totalValue = maxOf(0L, supplier.totalValue - transaction.totalPrice)
                )
                supplierDao.update(updatedSupplier)
                pushSupplierToFirestore(updatedSupplier)
            }

            if (transactionWithItems != null) {
                val scrapItemsCol = getScrapItemsCollection()
                for (item in transactionWithItems.items) {
                    val material = materialPriceDao.getById(item.materialId)
                    if (material == null || !material.isActive) continue

                    val materialName = material.name.trim()
                    val scrapItem = scrapItemDao.getItemByName(materialName)
                    if (scrapItem != null) {
                        val newStock = if (transaction.type == "SALE") {
                            scrapItem.stockKg + item.weight
                        } else {
                            maxOf(0.0, scrapItem.stockKg - item.weight)
                        }
                        scrapItemDao.updateStock(scrapItem.id, newStock, System.currentTimeMillis())
                        val updated = scrapItemDao.getItemById(scrapItem.id)
                        if (updated != null) {
                            val updatedScrapMap = hashMapOf<String, Any>(
                                "id" to updated.id,
                                "name" to updated.name,
                                "category" to updated.category,
                                "weightKg" to updated.weightKg,
                                "pricePerKg" to updated.pricePerKg,
                                "stockKg" to updated.stockKg,
                                "imageUrl" to (updated.imageUrl ?: ""),
                                "description" to (updated.description ?: ""),
                                "warehouseId" to updated.warehouseId,
                                "createdAt" to updated.createdAt,
                                "updatedAt" to updated.updatedAt
                            )
                            scrapItemsCol?.document(updated.id)?.set(updatedScrapMap)?.await()
                            Log.d(TAG, "FIRESTORE stok ${updated.name} (after delete): OK")
                        }
                    }
                }
            }

            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal menghapus transaksi")
        }
    }

    override fun getAllTransactions(): Flow<Resource<List<TransactionWithItems>>> {
        return transactionDao.getAll()
            .map { Resource.Success(it) as Resource<List<TransactionWithItems>> }
            .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }
    }

    override suspend fun getTransactionById(id: String): Resource<TransactionWithItems> {
        return try {
            val result = transactionDao.getById(id)
            if (result != null) Resource.Success(result)
            else Resource.Error("Transaksi tidak ditemukan")
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Terjadi kesalahan")
        }
    }

    override fun getTransactionsByDateRange(start: Long, end: Long): Flow<Resource<List<TransactionWithItems>>> {
        return transactionDao.getByDateRange(start, end)
            .map { Resource.Success(it) as Resource<List<TransactionWithItems>> }
            .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }
    }

    override fun getTransactionsBySupplier(supplierId: String): Flow<Resource<List<TransactionWithItems>>> {
        return transactionDao.getBySupplierId(supplierId)
            .map { Resource.Success(it) as Resource<List<TransactionWithItems>> }
            .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }
    }

    override fun getTotalIncomeToday(): Flow<Resource<Long>> = transactionDao.getTotalIncomeToday()
        .map { Resource.Success(it) as Resource<Long> }
        .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }

    override fun getTotalIncomeThisWeek(): Flow<Resource<Long>> = transactionDao.getTotalIncomeThisWeek()
        .map { Resource.Success(it) as Resource<Long> }
        .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }

    override fun getTotalIncomeThisMonth(): Flow<Resource<Long>> = transactionDao.getTotalIncomeThisMonth()
        .map { Resource.Success(it) as Resource<Long> }
        .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }

    override fun getTotalIncomeByMaterial(): Flow<Resource<List<MaterialIncomeSummary>>> = transactionDao.getTotalIncomeByMaterial()
        .map { Resource.Success(it) as Resource<List<MaterialIncomeSummary>> }
        .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }

    override fun getDailyIncomeLast7Days(): Flow<Resource<List<DailyIncome>>> = transactionDao.getDailyIncomeLast7Days()
        .map { Resource.Success(it) as Resource<List<DailyIncome>> }
        .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }

    override fun getDailyIncomeLast30Days(): Flow<Resource<List<DailyIncome>>> = transactionDao.getDailyIncomeLast30Days()
        .map { Resource.Success(it) as Resource<List<DailyIncome>> }
        .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }

    override fun getTotalIncomeByMaterialInRange(start: Long, end: Long): Flow<Resource<List<MaterialIncomeSummary>>> =
        transactionDao.getTotalIncomeByMaterialInRange(start, end)
            .map { Resource.Success(it) as Resource<List<MaterialIncomeSummary>> }
            .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }

    override fun getDailyIncomeInRange(start: Long, end: Long): Flow<Resource<List<DailyIncome>>> =
        transactionDao.getDailyIncomeInRange(start, end)
            .map { Resource.Success(it) as Resource<List<DailyIncome>> }
            .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }

    override fun getTransactionDates(): Flow<Resource<List<Long>>> = transactionDao.getTransactionDates()
        .map { Resource.Success(it) as Resource<List<Long>> }
        .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }

    override suspend fun syncPendingTransactions() {
        val collection = getTransactionCollection() ?: return
        try {
            val pendingTransactions = transactionDao.getPendingTransactions()
            for (txWithItems in pendingTransactions) {
                try {
                    pushTransactionToFirestore(txWithItems.transaction, txWithItems.items)
                } catch (e: Exception) {
                    Log.e(TAG, "syncPendingTransactions GAGAL: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "syncPendingTransactions ERROR: ${e.message}")
        }
    }

    override suspend fun restoreFromCloud(): Resource<Unit> {
        val collection = getTransactionCollection() ?: return Resource.Error("User belum login")
        return try {
            val snapshot = collection.get().await()
            for (document in snapshot.documents) {
                try {
                    val data = document.data ?: continue

                    @Suppress("UNCHECKED_CAST")
                    val txMap = data["transaction"] as? Map<String, Any> ?: continue
                    @Suppress("UNCHECKED_CAST")
                    val itemsList = data["items"] as? List<Map<String, Any>> ?: emptyList()

                    val txDate = (txMap["date"] as? com.google.firebase.Timestamp)?.toDate()?.time
                        ?: (txMap["date"] as? Number)?.toLong() ?: 0L
                    val txCreatedAt = (txMap["createdAt"] as? com.google.firebase.Timestamp)?.toDate()?.time
                        ?: (txMap["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()

                    val transaction = TransactionEntity(
                        id = txMap["id"] as? String ?: continue,
                        supplierId = txMap["supplierId"] as? String ?: "",
                        type = txMap["type"] as? String ?: "PURCHASE",
                        receiptNumber = txMap["receiptNumber"] as? String ?: "",
                        date = txDate,
                        totalWeight = (txMap["totalWeight"] as? Number)?.toDouble() ?: 0.0,
                        totalPrice = (txMap["totalPrice"] as? Number)?.toLong() ?: 0L,
                        notes = txMap["notes"] as? String,
                        paymentMethod = txMap["paymentMethod"] as? String ?: "TUNAI",
                        createdAt = txCreatedAt,
                        syncStatus = SyncStatus.SYNCED,
                        photoPath = txMap["photoPath"] as? String
                    )

                    val items = itemsList.mapNotNull { itemMap ->
                        val txId = itemMap["transactionId"] as? String ?: transaction.id
                        val matId = itemMap["materialId"] as? String ?: return@mapNotNull null
                        TransactionItemEntity(
                            id = itemMap["id"] as? String ?: java.util.UUID.randomUUID().toString(),
                            transactionId = txId,
                            materialId = matId,
                            weight = (itemMap["weight"] as? Number)?.toDouble() ?: 0.0,
                            pricePerKg = (itemMap["pricePerKg"] as? Number)?.toLong() ?: 0L,
                            subtotal = (itemMap["subtotal"] as? Number)?.toLong() ?: 0L
                        )
                    }

                    transactionDao.insert(transaction)
                    if (items.isNotEmpty()) {
                        transactionDao.insertItems(items)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            try {
                scrapItemDao.recalculateAllStock()
            } catch (e: Exception) {
                e.printStackTrace()
            }

            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal memulihkan data transaksi dari Cloud")
        }
    }

    override suspend fun isMaterialUsedInTransaction(materialId: String): Boolean {
        return try {
            transactionDao.isMaterialUsedInTransaction(materialId)
        } catch (e: Exception) {
            false
        }
    }

    private suspend fun pushTransactionToFirestore(transaction: TransactionEntity, items: List<TransactionItemEntity>) {
        withContext(Dispatchers.IO) {
            val uid = auth.currentUser?.uid
            val collection = getTransactionCollection()
            if (collection == null) {
                Log.e(TAG, "pushTransactionToFirestore: collection NULL! uid=${uid?.take(8)}")
                throw Exception("Auth gagal: UID=$uid. Silakan login ulang.")
            }
            val docPath = "users/$uid/transactions/${transaction.id}"
            Log.d(TAG, "pushTransactionToFirestore: $docPath")

            try {
                val txMap = hashMapOf<String, Any>(
                    "id" to transaction.id,
                    "supplierId" to transaction.supplierId,
                    "type" to transaction.type,
                    "receiptNumber" to transaction.receiptNumber,
                    "date" to transaction.date,
                    "totalWeight" to transaction.totalWeight,
                    "totalPrice" to transaction.totalPrice,
                    "notes" to (transaction.notes ?: ""),
                    "paymentMethod" to transaction.paymentMethod,
                    "createdAt" to transaction.createdAt,
                    "photoPath" to (transaction.photoPath ?: "")
                )
                val itemsMaps = items.map { item ->
                    hashMapOf<String, Any>(
                        "id" to item.id,
                        "transactionId" to item.transactionId,
                        "materialId" to item.materialId,
                        "weight" to item.weight,
                        "pricePerKg" to item.pricePerKg,
                        "subtotal" to item.subtotal
                    )
                }
                val firestoreData = hashMapOf<String, Any>(
                    "transaction" to txMap,
                    "items" to itemsMaps
                )
                collection.document(transaction.id).set(firestoreData).await()
                Log.d(TAG, "FIRESTORE write transaksi SUKSES: $docPath")

                // VERIFIKASI: baca ulang langsung dari SERVER (bukan cache)
                val readBack = collection.document(transaction.id)
                    .get(com.google.firebase.firestore.Source.SERVER)
                    .await()
                if (!readBack.exists()) {
                    Log.e(TAG, "VERIFIKASI GAGAL: dokumen tidak ada di server!")
                    throw Exception("Ditulis tapi TIDAK ADA di server! Path: $docPath")
                }
                Log.d(TAG, "VERIFIKASI SERVER OK: dokumen ADA di $docPath, keys=${readBack.data?.keys}")

                transactionDao.update(transaction.copy(syncStatus = SyncStatus.SYNCED))
            } catch (e: Exception) {
                Log.e(TAG, "FIRESTORE write transaksi GAGAL: $docPath")
                Log.e(TAG, "Error: ${e.message}")
                throw e
            }
        }
    }

    private suspend fun pushSupplierToFirestore(supplier: com.scrapmetal.pro.data.local.entity.SupplierEntity) {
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
            }
        }
    }

    private fun mapMaterialToCategory(materialName: String): String {
        val nameLower = materialName.lowercase()
        return when {
            nameLower.contains("tembaga") -> "TEMBAGA"
            nameLower.contains("kuningan") -> "KUNINGAN"
            nameLower.contains("aluminium") || nameLower.contains("almunium") -> "ALUMINIUM"
            nameLower.contains("timah") -> "TIMAH"
            nameLower.contains("stainless") -> "STAINLESS_STEEL"
            nameLower.contains("zinc") || nameLower.contains("seng") -> "ZINC"
            nameLower.contains("beton") -> "BESI_BETON"
            nameLower.contains("plat") -> "BESI_PLAT"
            nameLower.contains("besi") || nameLower.contains("super") || nameLower.contains("campur") -> "BESI_TUA"
            else -> "LAINNYA"
        }
    }
}
