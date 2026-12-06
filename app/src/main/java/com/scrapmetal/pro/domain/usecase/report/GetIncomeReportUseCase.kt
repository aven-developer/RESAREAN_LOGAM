package com.scrapmetal.pro.domain.usecase.report

import com.scrapmetal.pro.data.local.dao.TransactionWithItems
import com.scrapmetal.pro.domain.repository.TransactionRepository
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetIncomeReportUseCase @Inject constructor(
    private val repository: TransactionRepository
) {
    operator fun invoke(startDate: Long, endDate: Long): Flow<Resource<List<TransactionWithItems>>> {
        return repository.getTransactionsByDateRange(startDate, endDate)
    }
}
