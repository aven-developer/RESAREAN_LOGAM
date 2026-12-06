package com.scrapmetal.pro.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey
    var id: String = UUID.randomUUID().toString(),
    var category: String = "",
    var amount: Long = 0L,
    var description: String? = null,
    var date: Long = System.currentTimeMillis(),
    var createdAt: Long = System.currentTimeMillis(),
    var syncStatus: SyncStatus = SyncStatus.PENDING
)
