package com.scrapmetal.pro.data.local.dao

import androidx.room.Embedded
import androidx.room.Relation
import com.scrapmetal.pro.data.local.entity.TransactionEntity
import com.scrapmetal.pro.data.local.entity.TransactionItemEntity

data class TransactionWithItems(
    @Embedded val transaction: TransactionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "transactionId"
    )
    val items: List<TransactionItemEntity>
)
