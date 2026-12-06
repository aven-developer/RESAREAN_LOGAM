package com.scrapmetal.pro.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * DTO: Harga update dari server API
 */
@Serializable
data class PriceUpdateDto(
    val category: String,
    val pricePerKg: Double,
    val currency: String = "IDR",
    val updatedAt: String,
    val source: String? = null
)
