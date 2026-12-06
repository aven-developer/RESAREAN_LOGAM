package com.scrapmetal.pro.data.local.dao

data class MaterialIncomeSummary(
    val materialId: String,
    val materialName: String,
    val totalWeight: Double,
    val totalIncome: Long
)

data class DailyIncome(
    val date: String, // Format: YYYY-MM-DD
    val totalIncome: Long
)
