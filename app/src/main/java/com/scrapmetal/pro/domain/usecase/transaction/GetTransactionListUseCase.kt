package com.scrapmetal.pro.domain.usecase.transaction

import com.scrapmetal.pro.data.local.dao.TransactionWithItems
import com.scrapmetal.pro.domain.repository.TransactionRepository
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetTransactionListUseCase @Inject constructor(
    private val repository: TransactionRepository
) {
    operator fun invoke(startDate: Long? = null, endDate: Long? = null): Flow<Resource<List<TransactionWithItems>>> {
        return if (startDate != null && endDate != null) {
            repository.getTransactionsByDateRange(startDate, endDate)
        } else {
            repository.getAllTransactions()
        }
    }
}
