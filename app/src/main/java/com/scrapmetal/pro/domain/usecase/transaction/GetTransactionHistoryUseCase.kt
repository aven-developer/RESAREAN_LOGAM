package com.scrapmetal.pro.domain.usecase.transaction

import com.scrapmetal.pro.data.local.dao.TransactionWithItems
import com.scrapmetal.pro.domain.repository.TransactionRepository
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Use Case: Ambil riwayat transaksi dengan filter tanggal.
 * startDate dan endDate berupa epoch millis (Long).
 */
class GetTransactionHistoryUseCase @Inject constructor(
    private val repository: TransactionRepository
) {
    operator fun invoke(
        startDate: Long,
        endDate: Long
    ): Flow<Resource<List<TransactionWithItems>>> {
        return repository.getTransactionsByDateRange(startDate, endDate)
    }
}
