package com.scrapmetal.pro.domain.usecase.inventory

import com.scrapmetal.pro.domain.model.ScrapItem
import com.scrapmetal.pro.domain.repository.ScrapItemRepository
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Use Case: Ambil semua item inventori
 */
class GetScrapItemsUseCase @Inject constructor(
    private val repository: ScrapItemRepository
) {
    operator fun invoke(warehouseId: String): Flow<Resource<List<ScrapItem>>> {
        return repository.getAllItems(warehouseId)
    }
}
