package com.scrapmetal.pro.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "price_history",
    foreignKeys = [
        ForeignKey(
            entity = MaterialPriceEntity::class,
            parentColumns = ["id"],
            childColumns = ["materialId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("materialId")
    ]
)
data class PriceHistoryEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val materialId: String,
    val price: Long,
    val recordedAt: Long
)
