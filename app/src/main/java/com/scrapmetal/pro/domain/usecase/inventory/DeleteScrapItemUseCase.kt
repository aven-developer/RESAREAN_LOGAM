package com.scrapmetal.pro.domain.usecase.inventory

import com.scrapmetal.pro.domain.repository.ScrapItemRepository
import com.scrapmetal.pro.utils.Resource
import javax.inject.Inject

/**
 * Use Case: Hapus item besi tua
 */
class DeleteScrapItemUseCase @Inject constructor(
    private val repository: ScrapItemRepository
) {
    suspend operator fun invoke(itemId: String): Resource<Unit> {
        if (itemId.isBlank()) return Resource.Error("ID item tidak valid")
        return repository.deleteItem(itemId)
    }
}
