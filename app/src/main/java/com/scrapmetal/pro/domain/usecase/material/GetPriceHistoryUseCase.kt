package com.scrapmetal.pro.domain.usecase.material

import com.scrapmetal.pro.data.local.entity.PriceHistoryEntity
import com.scrapmetal.pro.domain.repository.MaterialPriceRepository
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetPriceHistoryUseCase @Inject constructor(
    private val repository: MaterialPriceRepository
) {
    operator fun invoke(materialId: String, limit: Int = 50): Flow<Resource<List<PriceHistoryEntity>>> {
        return repository.getPriceHistory(materialId, limit)
    }
}
