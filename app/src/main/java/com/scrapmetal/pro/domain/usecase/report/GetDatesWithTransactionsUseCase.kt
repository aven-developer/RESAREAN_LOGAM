package com.scrapmetal.pro.domain.usecase.report

import com.scrapmetal.pro.domain.repository.TransactionRepository
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

class GetDatesWithTransactionsUseCase @Inject constructor(
    private val repository: TransactionRepository
) {
    operator fun invoke(): Flow<Resource<List<LocalDate>>> {
        return repository.getTransactionDates().map { resource ->
            when (resource) {
                is Resource.Loading -> Resource.Loading
                is Resource.Error -> Resource.Error(resource.message ?: "Gagal memuat tanggal transaksi")
                is Resource.Success -> {
                    val dates = resource.data?.map { millis ->
                        Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                    }?.distinct() ?: emptyList()
                    Resource.Success(dates)
                }
            }
        }
    }
}
