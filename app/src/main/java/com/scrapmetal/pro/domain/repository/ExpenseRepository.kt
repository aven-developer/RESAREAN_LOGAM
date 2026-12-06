package com.scrapmetal.pro.domain.repository

import com.scrapmetal.pro.data.local.entity.ExpenseEntity
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow

interface ExpenseRepository {
    suspend fun insertExpense(expense: ExpenseEntity): Resource<Unit>
    suspend fun updateExpense(expense: ExpenseEntity): Resource<Unit>
    suspend fun deleteExpense(expense: ExpenseEntity): Resource<Unit>
    
    fun getAllExpenses(): Flow<Resource<List<ExpenseEntity>>>
    fun getTotalExpenseByDateRange(start: Long, end: Long): Flow<Resource<Long>>
    
    suspend fun syncPendingExpenses()
    suspend fun restoreFromCloud(): Resource<Unit>
}
