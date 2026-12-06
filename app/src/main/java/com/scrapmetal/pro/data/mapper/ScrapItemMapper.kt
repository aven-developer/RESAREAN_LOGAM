package com.scrapmetal.pro.data.mapper

import com.scrapmetal.pro.data.local.entity.ScrapItemEntity
import com.scrapmetal.pro.domain.model.ScrapCategory
import com.scrapmetal.pro.domain.model.ScrapItem
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Extension functions untuk mapping antara Entity ↔ Domain Model ↔ DTO
 */

// Entity → Domain
fun ScrapItemEntity.toDomain(): ScrapItem = ScrapItem(
    id = id,
    name = name,
    category = try { ScrapCategory.valueOf(category) } catch (e: Exception) { ScrapCategory.LAINNYA },
    weightKg = weightKg,
    pricePerKg = pricePerKg,
    stockKg = stockKg,
    imageUrl = imageUrl,
    description = description,
    warehouseId = warehouseId,
    createdAt = LocalDateTime.ofInstant(Instant.ofEpochMilli(createdAt), ZoneId.systemDefault()),
    updatedAt = LocalDateTime.ofInstant(Instant.ofEpochMilli(updatedAt), ZoneId.systemDefault())
)

// Domain → Entity
fun ScrapItem.toEntity(isSynced: Boolean = false): ScrapItemEntity = ScrapItemEntity(
    id = id,
    name = name,
    category = category.name,
    weightKg = weightKg,
    pricePerKg = pricePerKg,
    stockKg = stockKg,
    imageUrl = imageUrl,
    description = description,
    warehouseId = warehouseId,
    createdAt = createdAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    updatedAt = updatedAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    isSynced = isSynced
)

// List mapping
fun List<ScrapItemEntity>.toDomainList(): List<ScrapItem> = map { it.toDomain() }
fun List<ScrapItem>.toEntityList(isSynced: Boolean = false): List<ScrapItemEntity> =
    map { it.toEntity(isSynced) }
