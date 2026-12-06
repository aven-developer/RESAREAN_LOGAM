package com.scrapmetal.pro.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "transaction_items",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MaterialPriceEntity::class,
            parentColumns = ["id"],
            childColumns = ["materialId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index("transactionId"),
        Index("materialId")
    ]
)
data class TransactionItemEntity(
    @PrimaryKey
    var id: String = UUID.randomUUID().toString(),
    var transactionId: String = "",
    var materialId: String = "",
    var weight: Double = 0.0,
    var pricePerKg: Long = 0L,
    var subtotal: Long = 0L
)
