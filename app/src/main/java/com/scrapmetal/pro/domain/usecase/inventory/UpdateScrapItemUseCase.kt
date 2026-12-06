package com.scrapmetal.pro.domain.usecase.inventory

import com.scrapmetal.pro.domain.model.ScrapItem
import com.scrapmetal.pro.domain.repository.ScrapItemRepository
import com.scrapmetal.pro.utils.Resource
import javax.inject.Inject

/**
 * Use Case: Update item besi tua
 */
class UpdateScrapItemUseCase @Inject constructor(
    private val repository: ScrapItemRepository
) {
    suspend operator fun invoke(item: ScrapItem): Resource<ScrapItem> {
        if (item.name.isBlank()) return Resource.Error("Nama item tidak boleh kosong")
        if (item.pricePerKg <= 0) return Resource.Error("Harga per kg harus lebih dari 0")
        if (item.stockKg < 0) return Resource.Error("Stok tidak boleh negatif")
        return repository.updateItem(item)
    }
}
