package com.scrapmetal.pro.data.local.dao

import androidx.room.*
import com.scrapmetal.pro.data.local.entity.TransactionEntity
import com.scrapmetal.pro.data.local.entity.TransactionItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<TransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<TransactionItemEntity>)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Delete
    suspend fun delete(transaction: TransactionEntity)

    @Transaction
    @Query("SELECT * FROM transactions ORDER BY date DESC")
    fun getAll(): Flow<List<TransactionWithItems>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: String): TransactionWithItems?

    @Transaction
    @Query("SELECT * FROM transactions WHERE date BETWEEN :startDate AND :endDate ORDER BY date DESC")
    fun getByDateRange(startDate: Long, endDate: Long): Flow<List<TransactionWithItems>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE supplierId = :supplierId ORDER BY date DESC")
    fun getBySupplierId(supplierId: String): Flow<List<TransactionWithItems>>

    // ==========================================
    // AGGREGATION & REPORTS
    // ==========================================

    @Query("SELECT COALESCE(SUM(totalPrice), 0) FROM transactions WHERE date >= (strftime('%s', 'now', 'start of day') * 1000)")
    fun getTotalIncomeToday(): Flow<Long>

    @Query("SELECT COALESCE(SUM(totalPrice), 0) FROM transactions WHERE date >= (strftime('%s', 'now', 'weekday 0', '-7 days') * 1000)")
    fun getTotalIncomeThisWeek(): Flow<Long>

    @Query("SELECT COALESCE(SUM(totalPrice), 0) FROM transactions WHERE date >= (strftime('%s', 'now', 'start of month') * 1000)")
    fun getTotalIncomeThisMonth(): Flow<Long>

    @Query("""
        SELECT 
            m.id as materialId, 
            m.name as materialName, 
            SUM(ti.weight) as totalWeight, 
            SUM(ti.subtotal) as totalIncome 
        FROM transaction_items ti 
        JOIN material_prices m ON ti.materialId = m.id 
        GROUP BY m.id
        ORDER BY totalIncome DESC
    """)
    fun getTotalIncomeByMaterial(): Flow<List<MaterialIncomeSummary>>

    @Query("""
        SELECT 
            date(date/1000, 'unixepoch', 'localtime') as date, 
            SUM(totalPrice) as totalIncome 
        FROM transactions 
        WHERE date >= (strftime('%s', 'now', '-30 days') * 1000) 
        GROUP BY date(date/1000, 'unixepoch', 'localtime') 
        ORDER BY date ASC
    """)
    fun getDailyIncomeLast30Days(): Flow<List<DailyIncome>>

    @Query("""
        SELECT 
            m.id as materialId, 
            m.name as materialName, 
            SUM(ti.weight) as totalWeight, 
            SUM(ti.subtotal) as totalIncome 
        FROM transaction_items ti 
        JOIN material_prices m ON ti.materialId = m.id 
        JOIN transactions t ON ti.transactionId = t.id 
        WHERE t.date BETWEEN :startDate AND :endDate
        GROUP BY m.id
        ORDER BY totalIncome DESC
    """)
    fun getTotalIncomeByMaterialInRange(startDate: Long, endDate: Long): Flow<List<MaterialIncomeSummary>>

    @Query("""
        SELECT 
            date(date/1000, 'unixepoch', 'localtime') as date, 
            SUM(totalPrice) as totalIncome 
        FROM transactions 
        WHERE date BETWEEN :startDate AND :endDate
        GROUP BY date(date/1000, 'unixepoch', 'localtime') 
        ORDER BY date ASC
    """)
    fun getDailyIncomeInRange(startDate: Long, endDate: Long): Flow<List<DailyIncome>>

    @Query("SELECT DISTINCT date FROM transactions")
    fun getTransactionDates(): Flow<List<Long>>

    @Query("SELECT EXISTS(SELECT 1 FROM transaction_items WHERE materialId = :materialId LIMIT 1)")
    suspend fun isMaterialUsedInTransaction(materialId: String): Boolean

    @Transaction
    @Query("SELECT * FROM transactions WHERE syncStatus = :status ORDER BY date DESC")
    suspend fun getPendingTransactions(status: String = "PENDING"): List<TransactionWithItems>

    @Query("""
        SELECT 
            date(date/1000, 'unixepoch', 'localtime') as date, 
            SUM(totalPrice) as totalIncome 
        FROM transactions 
        WHERE date >= (strftime('%s', 'now', '-7 days') * 1000) 
        GROUP BY date(date/1000, 'unixepoch', 'localtime') 
        ORDER BY date ASC
    """)
    fun getDailyIncomeLast7Days(): Flow<List<DailyIncome>>
}
