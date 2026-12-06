package com.scrapmetal.pro.core.worker

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.scrapmetal.pro.data.local.dao.ExpenseDao
import com.scrapmetal.pro.data.local.dao.MaterialPriceDao
import com.scrapmetal.pro.data.local.dao.ScrapItemDao
import com.scrapmetal.pro.data.local.dao.SupplierDao
import com.scrapmetal.pro.data.local.dao.TransactionDao
import com.scrapmetal.pro.data.local.entity.ExpenseEntity
import com.scrapmetal.pro.data.local.entity.MaterialPriceEntity
import com.scrapmetal.pro.data.local.entity.ScrapItemEntity
import com.scrapmetal.pro.data.local.entity.SupplierEntity
import com.scrapmetal.pro.data.local.entity.SyncStatus
import com.scrapmetal.pro.data.local.entity.TransactionEntity
import com.scrapmetal.pro.data.local.entity.TransactionItemEntity
import com.scrapmetal.pro.domain.repository.ExpenseRepository
import com.scrapmetal.pro.domain.repository.MaterialPriceRepository
import com.scrapmetal.pro.domain.repository.ScrapItemRepository
import com.scrapmetal.pro.domain.repository.SupplierRepository
import com.scrapmetal.pro.domain.repository.TransactionRepository
import com.scrapmetal.pro.utils.Resource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val transactionRepository: TransactionRepository,
    private val supplierRepository: SupplierRepository,
    private val materialPriceRepository: MaterialPriceRepository,
    private val expenseRepository: ExpenseRepository,
    private val scrapItemRepository: ScrapItemRepository,
    private val transactionDao: TransactionDao,
    private val supplierDao: SupplierDao,
    private val materialPriceDao: MaterialPriceDao,
    private val expenseDao: ExpenseDao,
    private val scrapItemDao: ScrapItemDao
) {

    private val workManager = WorkManager.getInstance(context)
    private val listeners = mutableListOf<ListenerRegistration>()

    companion object {
        private const val TAG = "SyncManager"
        private const val SYNC_WORK_NAME = "PeriodicSyncWork"
    }

    fun startRealtimeSync() {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            Log.e(TAG, "startRealtimeSync GAGAL: user belum login!")
            notify("Sync Gagal", "User belum login")
            return
        }
        val usersDoc = firestore.collection("users").document(uid)
        Log.d(TAG, "startRealtimeSync: UID=${uid.take(8)}...")

        stopRealtimeSync()

        // 1. Pantau Transaksi
        val txListener = usersDoc.collection("transactions").addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "TX Listener ERROR: ${error.message}")
                notify("TX Error", error.message ?: "Unknown error")
                return@addSnapshotListener
            }
            if (snapshot == null) {
                Log.w(TAG, "TX Listener: snapshot null")
                return@addSnapshotListener
            }

            val changeCount = snapshot.documentChanges.size
            Log.d(TAG, "TX Listener: $changeCount perubahan diterima")

            CoroutineScope(Dispatchers.IO).launch {
                val transactionsToInsert = mutableListOf<TransactionEntity>()
                val itemsToInsert = mutableListOf<TransactionItemEntity>()
                val transactionsToDelete = mutableListOf<TransactionEntity>()

                for (change in snapshot.documentChanges) {
                    try {
                        val doc = change.document
                        val data = doc.data
                        if (data != null) {
                            @Suppress("UNCHECKED_CAST")
                            val txMap = data["transaction"] as? Map<String, Any>
                            if (txMap != null) {
                                val txId = txMap["id"] as? String ?: continue
                                val txDate = (txMap["date"] as? com.google.firebase.Timestamp)?.toDate()?.time
                                    ?: (txMap["date"] as? Number)?.toLong() ?: 0L
                                val txCreatedAt = (txMap["createdAt"] as? com.google.firebase.Timestamp)?.toDate()?.time
                                    ?: (txMap["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()

                                val tx = TransactionEntity(
                                    id = txId,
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

                                if (change.type == com.google.firebase.firestore.DocumentChange.Type.REMOVED) {
                                    transactionsToDelete.add(tx)
                                    Log.d(TAG, "  TX HAPUS: ${tx.receiptNumber}")
                                } else {
                                    transactionsToInsert.add(tx)
                                    @Suppress("UNCHECKED_CAST")
                                    val itemsList = data["items"] as? List<Map<String, Any>> ?: emptyList()
                                    Log.d(TAG, "  TX TAMBAH: ${tx.receiptNumber} (${itemsList.size} item)")
                                    itemsList.forEach { map ->
                                        val item = TransactionItemEntity(
                                            id = map["id"] as? String ?: java.util.UUID.randomUUID().toString(),
                                            transactionId = txId,
                                            materialId = map["materialId"] as? String ?: "",
                                            weight = (map["weight"] as? Number)?.toDouble() ?: 0.0,
                                            pricePerKg = (map["pricePerKg"] as? Number)?.toLong() ?: 0L,
                                            subtotal = (map["subtotal"] as? Number)?.toLong() ?: 0L
                                        )
                                        itemsToInsert.add(item)
                                    }
                                }
                            } else {
                                Log.w(TAG, "  SKIP: 'transaction' key tidak ditemukan di ${doc.id}")
                            }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "  TX parse ERROR: ${e.message}")
                    }
                }

                try {
                    if (transactionsToInsert.isNotEmpty()) {
                        transactionDao.insertTransactions(transactionsToInsert)
                        transactionDao.insertItems(itemsToInsert)
                        Log.d(TAG, "Room INSERT: ${transactionsToInsert.size} tx, ${itemsToInsert.size} items")

                        for (item in itemsToInsert) {
                            try {
                                val material = materialPriceDao.getById(item.materialId)
                                if (material != null && material.isActive) {
                                    val materialName = material.name.trim()
                                    val existing = scrapItemDao.getItemByName(materialName)
                                    if (existing == null) {
                                        val newItem = ScrapItemEntity(
                                            id = "item_${System.currentTimeMillis()}_${(0..9999).random()}",
                                            name = materialName,
                                            category = mapMaterialToCategory(materialName),
                                            weightKg = 0.0,
                                            pricePerKg = item.pricePerKg.toDouble(),
                                            stockKg = 0.0,
                                            imageUrl = null,
                                            description = "Material standar",
                                            warehouseId = "warehouse_main_01",
                                            createdAt = System.currentTimeMillis(),
                                            updatedAt = System.currentTimeMillis(),
                                            isSynced = true
                                        )
                                        scrapItemDao.insertItem(newItem)
                                        Log.d(TAG, "  Inventori baru dibuat: $materialName")
                                    }
                                } else {
                                    Log.w(TAG, "  Material ${item.materialId} tidak ditemukan atau inactive, skip scrap_item")
                                }
                            } catch (e: Exception) {
                                Log.e(TAG, "  Inventori ERROR: ${e.message}")
                            }
                        }
                    }
                    if (transactionsToDelete.isNotEmpty()) {
                        transactionsToDelete.forEach { transactionDao.delete(it) }
                        Log.d(TAG, "Room DELETE: ${transactionsToDelete.size} tx")
                    }
                    if (transactionsToInsert.isNotEmpty() || transactionsToDelete.isNotEmpty()) {
                        scrapItemDao.recalculateAllStock()
                        Log.d(TAG, "Stok dihitung ulang setelah perubahan transaksi")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Room INSERT/DELETE ERROR: ${e.message}")
                }

                val summary = "TX: ${transactionsToInsert.size} tambah, ${transactionsToDelete.size} hapus"
                notify("Sync Transaksi", summary)
            }
        }
        listeners.add(txListener)
        Log.d(TAG, "TX listener registered")

        // 2. Pantau Pemasok
        val supplierListener = usersDoc.collection("suppliers").addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Supplier Listener ERROR: ${error.message}")
                return@addSnapshotListener
            }
            if (snapshot == null) return@addSnapshotListener
            Log.d(TAG, "Supplier Listener: ${snapshot.documentChanges.size} perubahan")
            CoroutineScope(Dispatchers.IO).launch {
                for (change in snapshot.documentChanges) {
                    try {
                        val supplier = change.document.toObject(SupplierEntity::class.java)
                        if (supplier == null) {
                            Log.w(TAG, "  Supplier parse GAGAL: ${change.document.id}")
                            continue
                        }
                        if (change.type == com.google.firebase.firestore.DocumentChange.Type.REMOVED) {
                            supplierDao.delete(supplier)
                            Log.d(TAG, "  Supplier HAPUS: ${supplier.name}")
                        } else {
                            supplierDao.insert(supplier.copy(syncStatus = SyncStatus.SYNCED))
                            Log.d(TAG, "  Supplier UPSERT: ${supplier.name}")
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "  Supplier ERROR: ${e.message}")
                    }
                }
            }
        }
        listeners.add(supplierListener)
        Log.d(TAG, "Supplier listener registered")

        // 3. Pantau Harga Material
        val materialListener = usersDoc.collection("material_prices").addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Material Listener ERROR: ${error.message}")
                return@addSnapshotListener
            }
            if (snapshot == null) return@addSnapshotListener
            Log.d(TAG, "Material Listener: ${snapshot.documentChanges.size} perubahan")
            CoroutineScope(Dispatchers.IO).launch {
                var changed = false
                for (change in snapshot.documentChanges) {
                    try {
                        val material = change.document.toObject(MaterialPriceEntity::class.java)
                        if (material == null) {
                            Log.w(TAG, "  Material parse GAGAL: ${change.document.id}")
                            continue
                        }
                        if (change.type == com.google.firebase.firestore.DocumentChange.Type.REMOVED) {
                            materialPriceDao.delete(material)
                            Log.d(TAG, "  Material HAPUS: ${material.name}")
                        } else {
                            materialPriceDao.insert(material.copy(syncStatus = SyncStatus.SYNCED))
                            Log.d(TAG, "  Material UPSERT: ${material.name} (active=${material.isActive})")

                            val materialName = material.name.trim()
                            val existing = scrapItemDao.getItemByName(materialName)
                            if (existing == null && material.isActive) {
                                val newItem = ScrapItemEntity(
                                    id = "item_${System.currentTimeMillis()}_${(0..9999).random()}",
                                    name = materialName,
                                    category = mapMaterialToCategory(materialName),
                                    weightKg = 0.0,
                                    pricePerKg = material.currentPrice.toDouble(),
                                    stockKg = 0.0,
                                    imageUrl = null,
                                    description = "Material standar",
                                    warehouseId = "warehouse_main_01",
                                    createdAt = System.currentTimeMillis(),
                                    updatedAt = System.currentTimeMillis(),
                                    isSynced = true
                                )
                                scrapItemDao.insertItem(newItem)
                                Log.d(TAG, "  Inventori baru dari material: $materialName")
                            }
                        }
                        changed = true
                    } catch (e: Exception) {
                        Log.e(TAG, "  Material ERROR: ${e.message}")
                    }
                }
                if (changed) {
                    scrapItemDao.recalculateAllStock()
                    Log.d(TAG, "Stok dihitung ulang setelah perubahan material")
                }
            }
        }
        listeners.add(materialListener)
        Log.d(TAG, "Material listener registered")

        // 4. Pantau Pengeluaran
        val expenseListener = usersDoc.collection("expenses").addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Expense Listener ERROR: ${error.message}")
                return@addSnapshotListener
            }
            if (snapshot == null) return@addSnapshotListener
            Log.d(TAG, "Expense Listener: ${snapshot.documentChanges.size} perubahan")
            CoroutineScope(Dispatchers.IO).launch {
                for (change in snapshot.documentChanges) {
                    try {
                        val expense = change.document.toObject(ExpenseEntity::class.java)
                        if (expense == null) {
                            Log.w(TAG, "  Expense parse GAGAL: ${change.document.id}")
                            continue
                        }
                        if (change.type == com.google.firebase.firestore.DocumentChange.Type.REMOVED) {
                            expenseDao.delete(expense)
                            Log.d(TAG, "  Expense HAPUS: ${expense.id}")
                        } else {
                            expenseDao.insert(expense.copy(syncStatus = SyncStatus.SYNCED))
                            Log.d(TAG, "  Expense UPSERT: ${expense.id}")
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "  Expense ERROR: ${e.message}")
                    }
                }
            }
        }
        listeners.add(expenseListener)
        Log.d(TAG, "Expense listener registered")

        // 5. Pantau Scrap Items (Inventori)
        val scrapItemListener = usersDoc.collection("scrap_items").addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "ScrapItem Listener ERROR: ${error.message}")
                return@addSnapshotListener
            }
            if (snapshot == null) return@addSnapshotListener
            Log.d(TAG, "ScrapItem Listener: ${snapshot.documentChanges.size} perubahan")
            CoroutineScope(Dispatchers.IO).launch {
                var changed = false
                for (change in snapshot.documentChanges) {
                    try {
                        val item = change.document.toObject(ScrapItemEntity::class.java)
                        if (item == null) {
                            Log.w(TAG, "  ScrapItem parse GAGAL: ${change.document.id}")
                            continue
                        }
                        if (change.type == com.google.firebase.firestore.DocumentChange.Type.REMOVED) {
                            scrapItemDao.deleteItem(item.id)
                            Log.d(TAG, "  ScrapItem HAPUS: ${item.name}")
                            changed = true
                        } else {
                            val existing = scrapItemDao.getItemById(item.id)
                            if (existing != null) {
                                scrapItemDao.updateItem(existing.copy(
                                    name = item.name,
                                    category = item.category,
                                    pricePerKg = item.pricePerKg,
                                    imageUrl = item.imageUrl,
                                    description = item.description,
                                    isSynced = true
                                ))
                                Log.d(TAG, "  ScrapItem UPDATE metadata: ${item.name}")
                            } else {
                                scrapItemDao.insertItem(item.copy(isSynced = true, stockKg = 0.0))
                                Log.d(TAG, "  ScrapItem BARU: ${item.name}")
                            }
                            changed = true
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "  ScrapItem ERROR: ${e.message}")
                    }
                }
                if (changed) {
                    scrapItemDao.recalculateAllStock()
                    Log.d(TAG, "Stok dihitung ulang setelah perubahan scrap_item")
                }
            }
        }
        listeners.add(scrapItemListener)
        Log.d(TAG, "ScrapItem listener registered")

        Log.d(TAG, "=== Semua 5 listener aktif ===")
        notify("Sync Aktif", "Semua 5 listener aktif untuk UID: ${uid.take(8)}...")
    }

    fun   stopRealtimeSync() {
        for (listener in listeners) {
            listener.remove()
        }
        listeners.clear()
        Log.d(TAG, "stopRealtimeSync: semua listener dihentikan")
    }

    fun isSyncActive(): Boolean = listeners.isNotEmpty()

    suspend fun syncNow(): Resource<Unit> = withContext(Dispatchers.IO) {
        try {
            val restoreTasks = listOf(
                async { supplierRepository.restoreFromCloud() },
                async { materialPriceRepository.restoreFromCloud() },
                async { scrapItemRepository.syncFromRemote("warehouse_main_01") }
            )
            restoreTasks.awaitAll()

            transactionRepository.restoreFromCloud()
            expenseRepository.restoreFromCloud()

            val uploadTasks = listOf(
                async { transactionRepository.syncPendingTransactions() },
                async { supplierRepository.syncPendingSuppliers() },
                async { materialPriceRepository.syncPendingMaterials() },
                async { expenseRepository.syncPendingExpenses() }
            )
            uploadTasks.awaitAll()

            try {
                scrapItemDao.recalculateAllStock()
            } catch (e: Exception) {
                Log.e(TAG, "recalculateAllStock ERROR: ${e.message}")
            }

            Resource.Success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "syncNow ERROR: ${e.message}")
            Resource.Error(e.message ?: "Gagal sinkronisasi data dengan cloud")
        }
    }

    fun schedulePeriodicSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val syncRequest = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniquePeriodicWork(
            SYNC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            syncRequest
        )
    }

    fun triggerImmediateSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val syncRequest = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            .build()
        workManager.enqueue(syncRequest)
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

    fun testFirestoreConnection(callback: (String) -> Unit) {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            callback("ERROR: User belum login!")
            return
        }

        val testDoc = firestore.collection("users").document(uid)
            .collection("_debug").document("test_connection")

        val testData = hashMapOf(
            "timestamp" to System.currentTimeMillis(),
            "device" to android.os.Build.MODEL,
            "message" to "test dari ${uid.take(8)}..."
        )

        callback("Step 1: Menulis ke Firestore...")

        testDoc.set(testData)
            .addOnSuccessListener {
                callback("Step 1 OK: Tulis berhasil!\nMembaca kembali...")
                testDoc.get()
                    .addOnSuccessListener { doc ->
                        if (doc.exists()) {
                            val ts = doc.getLong("timestamp") ?: 0L
                            val msg = doc.getString("message") ?: "N/A"
                            callback(
                                "SUKSES!\n\n" +
                                "UID: ${uid.take(8)}...\n" +
                                "Path: users/$uid/_debug/test_connection\n" +
                                "Timestamp: $ts\n" +
                                "Pesan: $msg\n\n" +
                                "Firestore connect & read/write OK.\n" +
                                "Listener count: ${listeners.size}\n" +
                                "Status: ${if (listeners.isNotEmpty()) "ACTIVE" else "INACTIVE"}"
                            )
                        } else {
                            callback("ERROR: Dokumen tidak ditemukan setelah ditulis!")
                        }
                    }
                    .addOnFailureListener { e ->
                        callback("Step 2 GAGAL: Tidak bisa baca doc\nError: ${e.message}")
                    }
            }
            .addOnFailureListener { e ->
                callback("Step 1 GAGAL: Tidak bisa tulis ke Firestore\nError: ${e.message}\n\nKemungkinan:\n1. Firestore rules blokir write\n2. Jaringan offline\n3. Project Firestore salah")
            }
    }

    private fun notify(title: String, message: String) {
        try {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            val channelId = "sync_debug_channel"
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                val channel = android.app.NotificationChannel(
                    channelId,
                    "Sync Debug",
                    android.app.NotificationManager.IMPORTANCE_LOW
                )
                notificationManager.createNotificationChannel(channel)
            }
            val notification = androidx.core.app.NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(androidx.core.app.NotificationCompat.PRIORITY_LOW)
                .setAutoCancel(true)
                .build()
            notificationManager.notify((System.currentTimeMillis() % 10000).toInt(), notification)
        } catch (e: Exception) {
            Log.e(TAG, "notify ERROR: ${e.message}")
        }
    }
}
