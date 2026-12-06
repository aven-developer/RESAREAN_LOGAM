package com.scrapmetal.pro.data.local.dao

import androidx.room.Embedded
import androidx.room.Relation
import com.scrapmetal.pro.data.local.entity.MaterialPriceEntity
import com.scrapmetal.pro.data.local.entity.PriceHistoryEntity

data class MaterialWithHistory(
    @Embedded val material: MaterialPriceEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "materialId"
    )
    val history: List<PriceHistoryEntity>
)
