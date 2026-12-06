package com.scrapmetal.pro.domain.usecase.inventory

import com.scrapmetal.pro.domain.model.ScrapItem
import com.scrapmetal.pro.domain.repository.ScrapItemRepository
import com.scrapmetal.pro.utils.Resource
import javax.inject.Inject

/**
 * Use Case: Tambah item besi tua baru ke inventori
 */
class AddScrapItemUseCase @Inject constructor(
    private val repository: ScrapItemRepository
) {
    suspend operator fun invoke(item: ScrapItem): Resource<ScrapItem> {
        // Validasi business rules
        if (item.name.isBlank()) {
            return Resource.Error("Nama item tidak boleh kosong")
        }
        if (item.weightKg <= 0) {
            return Resource.Error("Berat harus lebih dari 0 kg")
        }
        if (item.pricePerKg <= 0) {
            return Resource.Error("Harga per kg harus lebih dari 0")
        }
        if (item.stockKg < 0) {
            return Resource.Error("Stok tidak boleh negatif")
        }
        return repository.addItem(item)
    }
}
