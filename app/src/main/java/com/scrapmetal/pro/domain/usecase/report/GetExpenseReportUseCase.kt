package com.scrapmetal.pro.domain.usecase.report

import com.scrapmetal.pro.domain.repository.ExpenseRepository
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetExpenseReportUseCase @Inject constructor(
    private val repository: ExpenseRepository
) {
    operator fun invoke(startDate: Long, endDate: Long): Flow<Resource<Long>> {
        return repository.getTotalExpenseByDateRange(startDate, endDate)
    }
}
