package com.scrapmetal.pro.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "suppliers")
data class SupplierEntity(
    @PrimaryKey
    var id: String = UUID.randomUUID().toString(),
    var name: String = "",
    var phone: String = "",
    var address: String = "",
    var totalTransactions: Int = 0,
    var totalValue: Long = 0,
    var createdAt: Long = System.currentTimeMillis(),
    var syncStatus: SyncStatus = SyncStatus.PENDING
)
