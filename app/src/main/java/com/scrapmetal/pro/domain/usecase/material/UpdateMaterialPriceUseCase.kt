package com.scrapmetal.pro.domain.usecase.material

import com.scrapmetal.pro.domain.repository.MaterialPriceRepository
import com.scrapmetal.pro.utils.Resource
import javax.inject.Inject

/**
 * FIX: Ubah signature dari `invoke(material, newPrice)` menjadi `invoke(materialId, newPrice)`.
 * Sebelumnya test memanggil updateMaterialPriceUseCase("m1", 0L) tapi signature menuntut MaterialPriceEntity.
 * Menggunakan ID lebih bersih dan sesuai dengan pola repository lainnya.
 */
class UpdateMaterialPriceUseCase @Inject constructor(
    private val repository: MaterialPriceRepository
) {
    suspend operator fun invoke(materialId: String, newPrice: Long): Resource<Unit> {
        if (materialId.isBlank()) {
            return Resource.Error("ID material tidak boleh kosong")
        }
        if (newPrice <= 0) {
            return Resource.Error("Harga harus lebih dari Rp 0")
        }
        return repository.updatePrice(materialId, newPrice)
    }
}
