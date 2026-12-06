package com.scrapmetal.pro.presentation.report

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrapmetal.pro.domain.repository.TransactionRepository
import com.scrapmetal.pro.domain.usecase.report.GetReportByPeriodUseCase
import com.scrapmetal.pro.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import javax.inject.Inject

sealed class ExportState {
    object Idle : ExportState()
    object Loading : ExportState()
    data class Success(val file: File) : ExportState()
    data class Error(val message: String) : ExportState()
}

@HiltViewModel
class ExportViewModel @Inject constructor(
    private val getReportByPeriodUseCase: GetReportByPeriodUseCase,
    private val scrapItemRepository: com.scrapmetal.pro.domain.repository.ScrapItemRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState: StateFlow<ExportState> = _exportState

    /**
     * Ekspor PDF laporan sesuai periode yang dipilih pengguna.
     *
     * @param period Periode aktif dari ReportViewModel (Today, ThisWeek, ThisMonth, CustomDate, dll.)
     */
    fun exportPdfReport(state: ReportUiState, typeFilter: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            _exportState.value = ExportState.Loading
            try {
                val transactionsSource = if (typeFilter != null) {
                    state.transactions.filter { it.transactionType == typeFilter }
                } else {
                    state.transactions
                }

                // If state has transactions, use directly for ultra fast export
                val transactionsPdf = transactionsSource.map { tx ->
                    val groupedItems = tx.items.groupBy { it.name }.map { (matName, items) ->
                        val totalWeight = items.sumOf { it.weight }
                        val totalPrice = items.sumOf { it.price * it.weight }
                        val avgPrice = if (totalWeight > 0) (totalPrice / totalWeight).toLong() else 0L
                        TransactionPdfItemModel(
                            name = matName,
                            weight = totalWeight,
                            price = avgPrice
                        )
                    }

                    TransactionPdfModel(
                        dateLabel = tx.timeLabel,
                        receiptNumber = tx.receiptNumber,
                        supplierName = tx.sellerName,
                        items = groupedItems,
                        totalAmount = tx.totalPrice
                    )
                }

                val itextMaterials = state.materialBreakdown.map {
                    val avgPrice = if (it.totalWeight > 0) (it.totalIncome / it.totalWeight).toLong() else 0L
                    MaterialSummary(
                        name = it.name,
                        supplierName = it.supplierName,
                        totalWeight = it.totalWeight,
                        pricePerKg = avgPrice,
                        totalIncome = it.totalIncome
                    )
                }

                val itextHistory = state.chartData.map {
                    DailyIncome(date = it.label, amount = it.value)
                }

                val printDateFormat = SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale("id", "ID"))
                val printDateStr = printDateFormat.format(Date())

                val titlePrefix = when (typeFilter) {
                    "SALE" -> "Laporan Pemasukan "
                    "PURCHASE" -> "Laporan Pengeluaran "
                    else -> "Laporan "
                }
                val modifiedPeriodLabel = state.periodLabel.replace("Laporan ", titlePrefix).replace("Pendapatan ", titlePrefix)

                val totalCalculatedAmount = when (typeFilter) {
                    "PURCHASE" -> state.totalExpense.takeIf { it > 0 } ?: transactionsSource.sumOf { it.totalPrice }
                    "SALE" -> state.totalIncome.takeIf { it > 0 } ?: transactionsSource.sumOf { it.totalPrice }
                    else -> state.netIncome
                }
                val totalCalculatedWeight = if (typeFilter != null) transactionsSource.sumOf { it.totalWeight } else state.totalWeight

                val reportData = ReportData(
                    businessName = "RESAREAN LOGAM",
                    businessAddress = "Sidotopo Kidul no.03, Surabaya",
                    businessPhone = "081803223311",
                    periodLabel = modifiedPeriodLabel,
                    printDate = printDateStr,
                    totalIncome = totalCalculatedAmount,
                    totalWeight = totalCalculatedWeight,
                    transactionCount = transactionsSource.size,
                    materialSummary = itextMaterials,
                    dailyHistory = itextHistory,
                    transactions = transactionsPdf
                )

                val exportDir = File(context.cacheDir, "reports")
                exportDir.mkdirs()

                val safePeriodLabel = modifiedPeriodLabel.replace(" ", "_").replace("/", "-").take(40)
                val fileName = "Laporan_${safePeriodLabel}_${System.currentTimeMillis()}.pdf"
                val file = File(exportDir, fileName)

                val generator = PdfReportGenerator(context)
                val success = generator.generate(reportData, file, typeFilter)

                if (success) {
                    _exportState.value = ExportState.Success(file)
                } else {
                    _exportState.value = ExportState.Error("Gagal merender file PDF")
                }
            } catch (e: Exception) {
                e.printStackTrace()
                _exportState.value = ExportState.Error(e.message ?: "Terjadi kesalahan tidak dikenal")
            }
        }
    }

    /**
     * Ekspor PDF laporan stok barang
     */
    fun exportStockReport() {
        viewModelScope.launch(Dispatchers.IO) {
            _exportState.value = ExportState.Loading
            try {
                val warehouseId = "warehouse_main_01"
                val result = scrapItemRepository.getAllItemsSync(warehouseId)

                if (result is Resource.Error) {
                    _exportState.value = ExportState.Error(result.message ?: "Gagal memuat data stok")
                    return@launch
                }

                val items = (result as Resource.Success).data ?: emptyList()

                val printDateFormat = SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale("id", "ID"))
                val printDateStr = printDateFormat.format(Date())

                val stockItems = items.map { item ->
                    StockItemPdf(
                        name = item.name,
                        category = item.category.displayName,
                        stockKg = item.stockKg,
                        pricePerKg = item.pricePerKg
                    )
                }.sortedBy { it.name }

                val stockData = StockReportData(
                    businessName = "RESAREAN LOGAM",
                    businessAddress = "Sidotopo Kidul no.03, Surabaya",
                    businessPhone = "081803223311",
                    printDate = printDateStr,
                    items = stockItems
                )

                val exportDir = File(context.cacheDir, "reports")
                exportDir.mkdirs()

                val fileName = "Laporan_Stok_${System.currentTimeMillis()}.pdf"
                val file = File(exportDir, fileName)

                val generator = PdfReportGenerator(context)
                val errorMsg = generator.generateStockReport(stockData, file)

                if (errorMsg == null) {
                    _exportState.value = ExportState.Success(file)
                } else {
                    _exportState.value = ExportState.Error("Gagal merender file PDF stok: $errorMsg")
                }
            } catch (e: Exception) {
                e.printStackTrace()
                _exportState.value = ExportState.Error(e.message ?: "Terjadi kesalahan tidak dikenal")
            }
        }
    }

    fun resetState() {
        _exportState.value = ExportState.Idle
    }
}
