package com.scrapmetal.pro.domain.model

import java.time.LocalDate

data class ChartPoint(
    val label: String,
    val value: Long
)

data class MaterialBreakdown(
    val materialId: String,
    val name: String,
    val supplierName: String,
    val totalWeight: Double,
    val totalIncome: Long,
    val percentage: Int,
    val color: Int
)

data class TransactionItemUi(
    val name: String,
    val weight: Double,
    val price: Long
)

data class TransactionUi(
    val id: String,
    val receiptNumber: String,
    val sellerName: String,
    val sellerInitial: String,
    val avatarColor: Int,
    val timeLabel: String,
    val materialChipText: String,
    val totalWeight: Double,
    val averagePrice: Long,
    val totalPrice: Long,
    val dateMillis: Long,
    val transactionType: String = "PURCHASE", // PURCHASE or SALE
    val items: List<TransactionItemUi> = emptyList()
)

data class ReportDataModel(
    val totalIncome: Long,
    val totalExpense: Long = 0L,
    val netIncome: Long = 0L,
    val totalWeight: Double,
    val transactionCount: Int,
    val comparisonPercentage: Float,
    val isComparisonPositive: Boolean,
    val chartData: List<ChartPoint>,
    val materialBreakdown: List<MaterialBreakdown>,
    val transactions: List<TransactionUi>
)
