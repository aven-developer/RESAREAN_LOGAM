package com.scrapmetal.pro.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "material_prices")
data class MaterialPriceEntity(
    @PrimaryKey
    var id: String = UUID.randomUUID().toString(),
    var name: String = "",
    var unit: String = "KG", // e.g. "KG", "UNIT"
    var currentPrice: Long = 0L,
    var updatedAt: Long = System.currentTimeMillis(),
    var syncStatus: SyncStatus = SyncStatus.PENDING,
    var isActive: Boolean = true
)
