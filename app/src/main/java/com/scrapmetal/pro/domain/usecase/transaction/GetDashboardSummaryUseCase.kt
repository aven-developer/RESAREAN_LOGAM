package com.scrapmetal.pro.domain.usecase.transaction

import com.scrapmetal.pro.domain.model.DashboardData
import com.scrapmetal.pro.domain.model.TransactionSummary
import com.scrapmetal.pro.domain.repository.SupplierRepository
import com.scrapmetal.pro.domain.repository.TransactionRepository
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.catch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

class GetDashboardSummaryUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val supplierRepository: SupplierRepository
) {
    operator fun invoke(): Flow<Resource<DashboardData>> {
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()

        // Kalkulasi range waktu berdasarkan timezone lokal perangkat agar singkron dengan Laporan
        val todayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val todayEnd = today.atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()

        val weekStart = today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
        val weekEnd = today.atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()

        val firstDay = today.withDayOfMonth(1)
        val lastDay = today.withDayOfMonth(today.lengthOfMonth())
        val monthStart = firstDay.atStartOfDay(zone).toInstant().toEpochMilli()
        val monthEnd = lastDay.atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()

        val todayTxFlow = transactionRepository.getTransactionsByDateRange(todayStart, todayEnd)
        val weekTxFlow = transactionRepository.getTransactionsByDateRange(weekStart, weekEnd)
        val monthTxFlow = transactionRepository.getTransactionsByDateRange(monthStart, monthEnd)

        val extraFlow = combine(
            transactionRepository.getDailyIncomeLast30Days(),
            transactionRepository.getAllTransactions(),
            transactionRepository.getTotalIncomeByMaterial(),
            supplierRepository.getAllSuppliers()
        ) { daily, recent, materials, suppliers ->
            Quadruple(daily, recent, materials, suppliers)
        }

        return combine(
            todayTxFlow,
            weekTxFlow,
            monthTxFlow,
            extraFlow
        ) { todayRes, weekRes, monthRes, extra ->
            
            if (todayRes is Resource.Loading || weekRes is Resource.Loading || 
                monthRes is Resource.Loading || extra.first is Resource.Loading ||
                extra.second is Resource.Loading || extra.third is Resource.Loading ||
                extra.fourth is Resource.Loading
            ) {
                return@combine Resource.Loading
            }

            if (todayRes is Resource.Error) android.util.Log.e("DashboardSummary", "todayRes ERROR: ${todayRes.message}")
            if (weekRes is Resource.Error) android.util.Log.e("DashboardSummary", "weekRes ERROR: ${weekRes.message}")
            if (monthRes is Resource.Error) android.util.Log.e("DashboardSummary", "monthRes ERROR: ${monthRes.message}")

            val todayList = todayRes.getOrNull() ?: emptyList()
            val weekList = weekRes.getOrNull() ?: emptyList()
            val monthList = monthRes.getOrNull() ?: emptyList()

            // Tampilkan SEMUA transaksi sebagai "Pemasukan" (total nilai transaksi hari ini)
            // Bisnis utama adalah PEMBELIAN besi tua, jadi semua transaksi dihitung
            val todayIncomeVal = todayList.sumOf { it.transaction.totalPrice }
            val weekIncomeVal = weekList.sumOf { it.transaction.totalPrice }
            val monthIncomeVal = monthList.sumOf { it.transaction.totalPrice }

            // Pengeluaran = khusus transaksi penjualan (SALE) keluar
            val todayExpenseVal = todayList.filter { it.transaction.type == "SALE" }.sumOf { it.transaction.totalPrice }
            val weekExpenseVal = weekList.filter { it.transaction.type == "SALE" }.sumOf { it.transaction.totalPrice }
            val monthExpenseVal = monthList.filter { it.transaction.type == "SALE" }.sumOf { it.transaction.totalPrice }

            val (dailyChart, recentTx, materials, suppliers) = extra

            val chartData = if (dailyChart is Resource.Success) {
                dailyChart.getOrNull()?.map { Pair(it.date, it.totalIncome) } ?: emptyList()
            } else {
                if (dailyChart is Resource.Error) android.util.Log.e("DashboardSummary", "dailyChart ERROR: ${dailyChart.message}")
                emptyList()
            }

            val supplierMap = if (suppliers is Resource.Success) {
                suppliers.getOrNull()?.associateBy({ it.id }, { it.name }) ?: emptyMap()
            } else {
                if (suppliers is Resource.Error) android.util.Log.e("DashboardSummary", "suppliers ERROR: ${suppliers.message}")
                emptyMap()
            }

            val recent5 = if (recentTx is Resource.Success) {
                recentTx.getOrNull()?.take(5)?.map { tx ->
                    val name = supplierMap[tx.transaction.supplierId] ?: "Tidak Diketahui"
                    TransactionSummary(
                        id = tx.transaction.id,
                        type = tx.transaction.type,
                        receiptNumber = tx.transaction.receiptNumber,
                        supplierName = name,
                        totalWeight = tx.transaction.totalWeight,
                        totalPrice = tx.transaction.totalPrice,
                        date = tx.transaction.date,
                        itemCount = tx.items.size
                    )
                } ?: emptyList()
            } else {
                if (recentTx is Resource.Error) android.util.Log.e("DashboardSummary", "recentTx ERROR: ${recentTx.message}")
                emptyList()
            }

            val topMat = if (materials is Resource.Success) {
                materials.getOrNull()?.maxByOrNull { it.totalIncome }?.materialName ?: "Belum Ada"
            } else {
                if (materials is Resource.Error) android.util.Log.e("DashboardSummary", "materials ERROR: ${materials.message}")
                "Belum Ada"
            }

            // Total semua waktu - tampilkan total SEMUA transaksi
            val allTimeIncomeVal = if (recentTx is Resource.Success) {
                recentTx.getOrNull()?.sumOf { it.transaction.totalPrice } ?: 0L
            } else 0L

            val allTimeExpenseVal = if (recentTx is Resource.Success) {
                recentTx.getOrNull()?.filter { it.transaction.type == "SALE" }?.sumOf { it.transaction.totalPrice } ?: 0L
            } else 0L

            Resource.Success(
                DashboardData(
                    todayIncome = todayIncomeVal,
                    weekIncome = weekIncomeVal,
                    monthIncome = monthIncomeVal,
                    allTimeIncome = allTimeIncomeVal,
                    todayExpense = todayExpenseVal,
                    weekExpense = weekExpenseVal,
                    monthExpense = monthExpenseVal,
                    allTimeExpense = allTimeExpenseVal,
                    dailyIncomeChart = chartData,
                    recentTransactions = recent5,
                    topMaterial = topMat
                )
            ) as Resource<DashboardData>
        }.catch { e ->
            android.util.Log.e("DashboardSummary", "FATAL ERROR in combine: ${e.message}", e)
            emit(Resource.Error(e.message ?: "Gagal memuat ringkasan dashboard"))
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
