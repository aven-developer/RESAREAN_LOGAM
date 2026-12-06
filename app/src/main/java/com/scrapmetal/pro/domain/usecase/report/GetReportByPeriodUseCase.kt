package com.scrapmetal.pro.domain.usecase.report

import com.scrapmetal.pro.data.local.dao.MaterialWithHistory
import com.scrapmetal.pro.data.local.dao.TransactionWithItems
import com.scrapmetal.pro.data.local.entity.SupplierEntity
import com.scrapmetal.pro.data.local.entity.MaterialPriceEntity
import com.scrapmetal.pro.data.local.entity.TransactionItemEntity
import com.scrapmetal.pro.domain.model.ChartPoint
import com.scrapmetal.pro.domain.model.MaterialBreakdown
import com.scrapmetal.pro.domain.model.ReportDataModel
import com.scrapmetal.pro.domain.model.TransactionUi
import com.scrapmetal.pro.domain.model.TransactionItemUi
import com.scrapmetal.pro.domain.repository.MaterialPriceRepository
import com.scrapmetal.pro.domain.repository.SupplierRepository
import com.scrapmetal.pro.domain.repository.TransactionRepository
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs

class GetReportByPeriodUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val supplierRepository: SupplierRepository,
    private val materialPriceRepository: MaterialPriceRepository
) {
    operator fun invoke(
        currentStart: Long,
        currentEnd: Long,
        compareStart: Long,
        compareEnd: Long,
        typeFilter: String? = null
    ): Flow<Resource<ReportDataModel>> {
        val currentFlow = transactionRepository.getTransactionsByDateRange(currentStart, currentEnd)
        val compareFlow = transactionRepository.getTransactionsByDateRange(compareStart, compareEnd)
        val suppliersFlow = supplierRepository.getAllSuppliers()
        val materialsFlow = materialPriceRepository.getAllMaterialsIncludingInactive()

        return combine(
            currentFlow,
            compareFlow,
            suppliersFlow,
            materialsFlow
        ) { currentRes, compareRes, suppliersRes, materialsRes ->

            // Return loading if any is still loading
            if (currentRes is Resource.Loading || compareRes is Resource.Loading ||
                suppliersRes is Resource.Loading || materialsRes is Resource.Loading
            ) {
                return@combine Resource.Loading
            }

            // Propagate errors
            if (currentRes is Resource.Error) return@combine Resource.Error(currentRes.message ?: "Gagal memuat transaksi")
            if (compareRes is Resource.Error) return@combine Resource.Error(compareRes.message ?: "Gagal memuat pembanding")
            if (suppliersRes is Resource.Error) return@combine Resource.Error(suppliersRes.message ?: "Gagal memuat pemasok")
            if (materialsRes is Resource.Error) return@combine Resource.Error(materialsRes.message ?: "Gagal memuat material")

            val rawCurrentList: List<TransactionWithItems> = (currentRes as Resource.Success<List<TransactionWithItems>>).data ?: emptyList()
            val rawCompareList: List<TransactionWithItems> = (compareRes as Resource.Success<List<TransactionWithItems>>).data ?: emptyList()
            val suppliers: List<SupplierEntity> = (suppliersRes as Resource.Success<List<SupplierEntity>>).data ?: emptyList()
            val materials: List<MaterialPriceEntity> = (materialsRes as Resource.Success<List<MaterialPriceEntity>>).data ?: emptyList()
            
            // Filter by transaction type if provided
            val currentList = if (typeFilter != null) {
                rawCurrentList.filter { it.transaction.type == typeFilter }
            } else {
                rawCurrentList
            }
            
            val compareList = if (typeFilter != null) {
                rawCompareList.filter { it.transaction.type == typeFilter }
            } else {
                rawCompareList
            }

            // 1. Ringkasan Pemasukan, Pengeluaran & Pendapatan Bersih (Laba)
            val currentSaleIncome = currentList.filter { it.transaction.type == "SALE" }.sumOf { it.transaction.totalPrice }
            val currentPurchaseExpense = currentList.filter { it.transaction.type == "PURCHASE" }.sumOf { it.transaction.totalPrice }
            
            val totalIncome = if (typeFilter == "PURCHASE") 0L else currentSaleIncome
            val totalExpense = if (typeFilter == "SALE") 0L else currentPurchaseExpense
            val netIncome = when (typeFilter) {
                "SALE" -> totalIncome
                "PURCHASE" -> -totalExpense
                else -> totalIncome - totalExpense
            }

            val totalWeight: Double = currentList.sumOf { it.transaction.totalWeight }
            val transactionCount: Int = currentList.size

            // 2. Perbandingan Persentase (Berdasarkan Laba Bersih atau Filter)
            val compareSaleIncome = compareList.filter { it.transaction.type == "SALE" }.sumOf { it.transaction.totalPrice }
            val comparePurchaseExpense = compareList.filter { it.transaction.type == "PURCHASE" }.sumOf { it.transaction.totalPrice }
            val compareIncome = when (typeFilter) {
                "SALE" -> compareSaleIncome
                "PURCHASE" -> comparePurchaseExpense
                else -> compareSaleIncome - comparePurchaseExpense
            }
            
            val metricCurrent = if (typeFilter == "PURCHASE") totalExpense else if (typeFilter == "SALE") totalIncome else netIncome
            val isComparisonPositive: Boolean
            val comparisonPercentage: Float
            if (compareIncome == 0L) {
                comparisonPercentage = if (metricCurrent > 0L) 100f else 0f
                isComparisonPositive = metricCurrent >= 0L
            } else {
                val diff = metricCurrent - compareIncome
                comparisonPercentage = abs(diff.toFloat() / abs(compareIncome).toFloat() * 100f)
                isComparisonPositive = diff >= 0
            }

            // 3. Data Grafik Tren (Per Jam jika <= 24 jam, Per Hari jika lebih)
            val isHourly = (currentEnd - currentStart) <= 24 * 60 * 60 * 1000L
            val groupedTxs: Map<Long, List<TransactionWithItems>> = currentList.groupBy { twi ->
                val cal = Calendar.getInstance()
                cal.timeInMillis = twi.transaction.date
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                if (!isHourly) {
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                }
                cal.timeInMillis
            }

            val chartPoints: List<ChartPoint> = groupedTxs.entries
                .sortedBy { entry -> entry.key }
                .map { entry ->
                    val label = if (isHourly) {
                        SimpleDateFormat("HH:00", Locale.getDefault()).format(Date(entry.key))
                    } else {
                        SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(entry.key))
                    }
                    ChartPoint(label, entry.value.sumOf { twi -> twi.transaction.totalPrice })
                }

            // 4. Breakdown per Material & Supplier
            val materialNames: Map<String, String> = materials.associate { m -> m.id to m.name }
            val supplierNamesForGrouping: Map<String, String> = suppliers.associate { s -> s.id to s.name }
            
            val materialColors = listOf(
                0xFF1F4E3D.toInt(), 0xFF4A7C59.toInt(), 0xFFF5A623.toInt(),
                0xFF3E2723.toInt(), 0xFF795548.toInt(), 0xFF607D8B.toInt(),
                0xFF9E9E9E.toInt(), 0xFF00796B.toInt()
            )
            
            // Map each item to a pair of (item, supplierName)
            val allItemsWithSupplier = currentList.flatMap { twi ->
                val supplierName = supplierNamesForGrouping[twi.transaction.supplierId] ?: "Umum"
                twi.items.map { item -> item to supplierName }
            }
            
            val itemGroups = allItemsWithSupplier.groupBy { pair -> pair.first.materialId }
            val totalMaterialTurnover = currentList.sumOf { it.transaction.totalPrice }

            val materialBreakdownList: List<MaterialBreakdown> = itemGroups.entries
                .mapIndexed { idx, entry ->
                    val name = materialNames[entry.key] ?: "Material Lain"
                    val supplierName = "" // Kosongkan karena sudah tidak relevan
                    val weight = entry.value.sumOf { pair -> pair.first.weight }
                    val income = entry.value.sumOf { pair -> pair.first.subtotal }
                    val percentage = if (totalMaterialTurnover > 0L) {
                        (income.toDouble() / totalMaterialTurnover.toDouble() * 100).toInt()
                    } else 0
                    val color = materialColors[idx % materialColors.size]
                    MaterialBreakdown(entry.key, name, supplierName, weight, income, percentage, color)
                }
                .sortedByDescending { breakdown -> breakdown.totalIncome }

            // 5. Daftar Transaksi Terformat
            val supplierNames: Map<String, String> = suppliers.associate { s -> s.id to s.name }
            val avatarColors = listOf(
                0xFF2E7D32.toInt(), 0xFF1565C0.toInt(), 0xFF6A1B9A.toInt(),
                0xFFAD1457.toInt(), 0xFFD84315.toInt(), 0xFF37474F.toInt(), 0xFF00838F.toInt()
            )
            val transactionsUiList: List<TransactionUi> = currentList.map { twi ->
                val supplierName = supplierNames[twi.transaction.supplierId] ?: "Umum"
                val initial = supplierName.firstOrNull()?.uppercase() ?: "U"
                val avatarColor = avatarColors[abs(supplierName.hashCode()) % avatarColors.size]
                val timeLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(twi.transaction.date))

                val materialNamesList = twi.items.map { item -> materialNames[item.materialId] ?: "Material" }.distinct()
                val chipText = materialNamesList.joinToString(", ")
                
                val txWeight = twi.items.sumOf { it.weight }
                val txAveragePrice = if (txWeight > 0) (twi.transaction.totalPrice / txWeight).toLong() else 0L

                val txItemsUi = twi.items.map { item ->
                    val matName = materialNames[item.materialId] ?: "Material"
                    TransactionItemUi(matName, item.weight, item.pricePerKg)
                }

                TransactionUi(
                    id = twi.transaction.id,
                    receiptNumber = twi.transaction.receiptNumber,
                    sellerName = supplierName,
                    sellerInitial = initial,
                    avatarColor = avatarColor,
                    timeLabel = timeLabel,
                    materialChipText = chipText,
                    totalWeight = txWeight,
                    averagePrice = txAveragePrice,
                    totalPrice = twi.transaction.totalPrice,
                    dateMillis = twi.transaction.date,
                    transactionType = twi.transaction.type,
                    items = txItemsUi
                )
            }

            Resource.Success(
                ReportDataModel(
                    totalIncome = totalIncome,
                    totalExpense = totalExpense,
                    netIncome = netIncome,
                    totalWeight = totalWeight,
                    transactionCount = transactionCount,
                    comparisonPercentage = comparisonPercentage,
                    isComparisonPositive = isComparisonPositive,
                    chartData = chartPoints,
                    materialBreakdown = materialBreakdownList,
                    transactions = transactionsUiList
                )
            )
        }
    }
}
