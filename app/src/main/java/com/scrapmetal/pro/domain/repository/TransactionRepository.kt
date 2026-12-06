package com.scrapmetal.pro.domain.repository

import com.scrapmetal.pro.data.local.dao.DailyIncome
import com.scrapmetal.pro.data.local.dao.MaterialIncomeSummary
import com.scrapmetal.pro.data.local.dao.TransactionWithItems
import com.scrapmetal.pro.data.local.entity.TransactionEntity
import com.scrapmetal.pro.data.local.entity.TransactionItemEntity
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow

interface TransactionRepository {
    suspend fun createTransaction(transaction: TransactionEntity, items: List<TransactionItemEntity>): Resource<Unit>
    suspend fun updateTransaction(transaction: TransactionEntity): Resource<Unit>
    suspend fun deleteTransaction(transaction: TransactionEntity): Resource<Unit>
    
    fun getAllTransactions(): Flow<Resource<List<TransactionWithItems>>>
    suspend fun getTransactionById(id: String): Resource<TransactionWithItems>
    fun getTransactionsByDateRange(start: Long, end: Long): Flow<Resource<List<TransactionWithItems>>>
    
    fun getTotalIncomeToday(): Flow<Resource<Long>>
    fun getTotalIncomeThisWeek(): Flow<Resource<Long>>
    fun getTotalIncomeThisMonth(): Flow<Resource<Long>>
    
    fun getTotalIncomeByMaterial(): Flow<Resource<List<MaterialIncomeSummary>>>
    fun getTotalIncomeByMaterialInRange(start: Long, end: Long): Flow<Resource<List<MaterialIncomeSummary>>>
    fun getDailyIncomeLast30Days(): Flow<Resource<List<DailyIncome>>>
    fun getDailyIncomeLast7Days(): Flow<Resource<List<DailyIncome>>>
    fun getDailyIncomeInRange(start: Long, end: Long): Flow<Resource<List<DailyIncome>>>
    fun getTransactionDates(): Flow<Resource<List<Long>>>
    fun getTransactionsBySupplier(supplierId: String): Flow<Resource<List<TransactionWithItems>>>
    
    suspend fun syncPendingTransactions()
    suspend fun restoreFromCloud(): Resource<Unit>
    suspend fun isMaterialUsedInTransaction(materialId: String): Boolean
}
