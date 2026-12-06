package com.scrapmetal.pro.data.local.dao

import androidx.room.*
import com.scrapmetal.pro.data.local.entity.ExpenseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(expense: ExpenseEntity)

    @Update
    suspend fun update(expense: ExpenseEntity)

    @Delete
    suspend fun delete(expense: ExpenseEntity)

    @Query("SELECT * FROM expenses ORDER BY date DESC")
    fun getAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getById(id: String): ExpenseEntity?

    @Query("SELECT COALESCE(SUM(amount), 0) FROM expenses WHERE date BETWEEN :start AND :end")
    fun getTotalExpenseByDateRange(start: Long, end: Long): Flow<Long>

    @Query("SELECT * FROM expenses WHERE syncStatus = :status")
    suspend fun getPendingExpenses(status: String = "PENDING"): List<ExpenseEntity>
}
