package com.scrapmetal.pro.domain.model

data class TransactionSummary(
    val id: String,
    val type: String = "PURCHASE",
    val receiptNumber: String,
    val supplierName: String,
    val totalWeight: Double,
    val totalPrice: Long,
    val date: Long,
    val itemCount: Int
)

data class DashboardData(
    val todayIncome: Long,
    val weekIncome: Long,
    val monthIncome: Long,
    val allTimeIncome: Long,
    val todayExpense: Long = 0,
    val weekExpense: Long = 0,
    val monthExpense: Long = 0,
    val allTimeExpense: Long = 0,
    val dailyIncomeChart: List<Pair<String, Long>>,
    val recentTransactions: List<TransactionSummary>,
    val topMaterial: String
)
