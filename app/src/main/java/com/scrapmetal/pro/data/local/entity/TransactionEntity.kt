package com.scrapmetal.pro.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey
    var id: String = UUID.randomUUID().toString(),
    var supplierId: String = "",
    var type: String = "PURCHASE", // PURCHASE or SALE
    var receiptNumber: String = "", // format: SCR-YYYYMMDD-XXXX
    var date: Long = System.currentTimeMillis(),
    var totalWeight: Double = 0.0,
    var totalPrice: Long = 0L,
    var notes: String? = null,
    var paymentMethod: String = "TUNAI", // TUNAI atau TRANSFER
    var createdAt: Long = System.currentTimeMillis(),
    var syncStatus: SyncStatus = SyncStatus.PENDING,
    var photoPath: String? = null
)
