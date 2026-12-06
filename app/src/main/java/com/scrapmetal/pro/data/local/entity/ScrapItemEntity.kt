package com.scrapmetal.pro.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room Entity untuk tabel scrap_items
 */
@Entity(
    tableName = "scrap_items",
    indices = [
        Index(value = ["warehouseId"]),
        Index(value = ["category"]),
        Index(value = ["name"])
    ]
)
data class ScrapItemEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val category: String,
    val weightKg: Double,
    val pricePerKg: Double,
    val stockKg: Double,
    val imageUrl: String?,
    val description: String?,
    val warehouseId: String,
    val createdAt: Long,   // epoch millis
    val updatedAt: Long,   // epoch millis
    val isSynced: Boolean = false
)
