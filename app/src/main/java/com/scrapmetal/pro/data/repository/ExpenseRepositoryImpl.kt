package com.scrapmetal.pro.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.scrapmetal.pro.data.local.dao.ExpenseDao
import com.scrapmetal.pro.data.local.entity.ExpenseEntity
import com.scrapmetal.pro.data.local.entity.SyncStatus
import com.scrapmetal.pro.domain.repository.ExpenseRepository
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class ExpenseRepositoryImpl @Inject constructor(
    private val expenseDao: ExpenseDao,
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) : ExpenseRepository {

    /** Koleksi Firestore di-scope per user: users/{uid}/expenses */
    private fun getExpenseCollection() = auth.currentUser?.uid?.let {
        firestore.collection("users").document(it).collection("expenses")
    }

    override suspend fun insertExpense(expense: ExpenseEntity): Resource<Unit> {
        val uid = auth.currentUser?.uid
        android.util.Log.d("SyncDebug", "=== insertExpense START ===")
        android.util.Log.d("SyncDebug", "UID: ${uid?.take(8) ?: "NULL"}")
        android.util.Log.d("SyncDebug", "Expense ID: ${expense.id}")
        android.util.Log.d("SyncDebug", "Amount: ${expense.amount}")

        return try {
            val pendingExpense = expense.copy(syncStatus = SyncStatus.PENDING)
            expenseDao.insert(pendingExpense)
            android.util.Log.d("SyncDebug", "Room INSERT expense: OK")
            syncSingleExpense(pendingExpense)
            Resource.Success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("SyncDebug", "insertExpense GAGAL: ${e.message}")
            Resource.Error(e.message ?: "Gagal menyimpan pengeluaran")
        }
    }

    override suspend fun updateExpense(expense: ExpenseEntity): Resource<Unit> {
        return try {
            val pendingExpense = expense.copy(syncStatus = SyncStatus.PENDING)
            expenseDao.update(pendingExpense)
            syncSingleExpense(pendingExpense)
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal memperbarui pengeluaran")
        }
    }

    override suspend fun deleteExpense(expense: ExpenseEntity): Resource<Unit> {
        return try {
            expenseDao.delete(expense)
            getExpenseCollection()?.document(expense.id)?.delete()?.await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal menghapus pengeluaran")
        }
    }

    override fun getAllExpenses(): Flow<Resource<List<ExpenseEntity>>> {
        return expenseDao.getAll()
            .map { Resource.Success(it) as Resource<List<ExpenseEntity>> }
            .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }
    }

    override fun getTotalExpenseByDateRange(start: Long, end: Long): Flow<Resource<Long>> {
        return expenseDao.getTotalExpenseByDateRange(start, end)
            .map { Resource.Success(it) as Resource<Long> }
            .catch { emit(Resource.Error(it.message ?: "Terjadi kesalahan")) }
    }

    override suspend fun syncPendingExpenses() {
        val collection = getExpenseCollection() ?: return
        try {
            val pendingExpenses = expenseDao.getPendingExpenses()
            for (expense in pendingExpenses) {
                try {
                    val expenseMap = hashMapOf<String, Any>(
                        "id" to expense.id,
                        "category" to expense.category,
                        "amount" to expense.amount,
                        "description" to (expense.description ?: ""),
                        "date" to expense.date,
                        "createdAt" to expense.createdAt
                    )
                    collection.document(expense.id).set(expenseMap).await()
                    expenseDao.update(expense.copy(syncStatus = SyncStatus.SYNCED))
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override suspend fun restoreFromCloud(): Resource<Unit> {
        val collection = getExpenseCollection() ?: return Resource.Error("User belum login")
        return try {
            val snapshot = collection.get().await()
            for (document in snapshot.documents) {
                try {
                    val expense = document.toObject(ExpenseEntity::class.java) ?: continue
                    expenseDao.insert(expense.copy(syncStatus = SyncStatus.SYNCED))
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal memulihkan data pengeluaran dari Cloud")
        }
    }

    private suspend fun syncSingleExpense(expense: ExpenseEntity) {
        val uid = auth.currentUser?.uid
        val collection = getExpenseCollection()
        if (collection == null) {
            android.util.Log.e("SyncDebug", "syncSingleExpense: collection NULL! uid=${uid?.take(8)}")
            throw Exception("Auth gagal: UID=$uid. Silakan login ulang.")
        }
        val docPath = "users/$uid/expenses/${expense.id}"
        android.util.Log.d("SyncDebug", "syncSingleExpense: $docPath")
        try {
            val expenseMap = hashMapOf<String, Any>(
                "id" to expense.id,
                "category" to expense.category,
                "amount" to expense.amount,
                "description" to (expense.description ?: ""),
                "date" to expense.date,
                "createdAt" to expense.createdAt
            )
            collection.document(expense.id).set(expenseMap).await()
            android.util.Log.d("SyncDebug", "FIRESTORE write expense SUKSES: $docPath")
            expenseDao.update(expense.copy(syncStatus = SyncStatus.SYNCED))
        } catch (e: Exception) {
            android.util.Log.e("SyncDebug", "FIRESTORE write expense GAGAL: $docPath - ${e.message}")
            throw e
        }
    }
}
