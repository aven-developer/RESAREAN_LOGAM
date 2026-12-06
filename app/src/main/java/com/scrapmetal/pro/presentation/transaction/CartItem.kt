package com.scrapmetal.pro.presentation.transaction

import com.scrapmetal.pro.data.local.entity.MaterialPriceEntity

/**
 * Representasi satu baris item dalam keranjang transaksi baru.
 * FIX: Hapus default value pada `subtotal` yang mengandalkan properti lain — ini tidak aman
 * di Kotlin data class karena urutan inisialisasi tidak selalu terjamin saat copy().
 * Wajib selalu isi subtotal secara eksplisit.
 */
data class CartItem(
    val material: MaterialPriceEntity,
    val weight: Double,
    val pricePerKg: Long,
    val subtotal: Long,
    val isCustom: Boolean = false
)
