package com.scrapmetal.pro.domain.model

import java.time.LocalDateTime

/**
 * Domain Model: Item besi tua / scrap metal
 */
data class ScrapItem(
    var id: String = "",
    var name: String = "",
    var category: ScrapCategory = ScrapCategory.LAINNYA,
    var weightKg: Double = 0.0,
    var pricePerKg: Double = 0.0,
    var totalValue: Double = 0.0,
    var stockKg: Double = 0.0,
    var imageUrl: String? = null,
    var description: String? = null,
    var warehouseId: String = "",
    var createdAt: LocalDateTime = LocalDateTime.now(),
    var updatedAt: LocalDateTime = LocalDateTime.now()
)

enum class ScrapCategory(val displayName: String) {
    BESI_TUA("Besi Tua"),
    BESI_BETON("Besi Beton"),
    ALUMINIUM("Aluminium"),
    TEMBAGA("Tembaga"),
    KUNINGAN("Kuningan"),
    TIMAH("Timah"),
    BESI_PLAT("Besi Plat"),
    STAINLESS_STEEL("Stainless Steel"),
    ZINC("Zinc"),
    LAINNYA("Lainnya")
}
