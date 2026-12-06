package com.scrapmetal.pro.presentation.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrapmetal.pro.domain.model.MaterialBreakdown
import com.scrapmetal.pro.domain.model.ReportDataModel
import com.scrapmetal.pro.domain.model.TransactionUi
import com.scrapmetal.pro.domain.model.ChartPoint
import com.scrapmetal.pro.domain.usecase.report.GetDatesWithTransactionsUseCase
import com.scrapmetal.pro.domain.usecase.report.GetReportByPeriodUseCase
import com.scrapmetal.pro.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

sealed class ReportPeriod {
    object Today : ReportPeriod()
    object ThisWeek : ReportPeriod()
    object ThisMonth : ReportPeriod()
    data class CustomDate(val date: LocalDate) : ReportPeriod()
    data class CustomRange(val start: LocalDate, val end: LocalDate) : ReportPeriod()
}

data class ReportUiState(
    val selectedPeriod: ReportPeriod = ReportPeriod.Today,
    val periodLabel: String = "Laporan Hari Ini",
    val currentStart: Long = 0L,
    val currentEnd: Long = 0L,
    val compareStart: Long = 0L,
    val compareEnd: Long = 0L,
    val totalIncome: Long = 0L,
    val totalExpense: Long = 0L,
    val netIncome: Long = 0L,
    val totalWeight: Double = 0.0,
    val transactionCount: Int = 0,
    val comparisonPercentage: Float = 0f,
    val isComparisonPositive: Boolean = true,
    val chartData: List<ChartPoint> = emptyList(),
    val materialBreakdown: List<MaterialBreakdown> = emptyList(),
    val transactions: List<TransactionUi> = emptyList(),
    val datesWithTransactions: List<LocalDate> = emptyList(),
    val isLoading: Boolean = false,
    val isEmpty: Boolean = false
)

@HiltViewModel
class ReportViewModel @Inject constructor(
    private val getReportByPeriodUseCase: GetReportByPeriodUseCase,
    private val getDatesWithTransactionsUseCase: GetDatesWithTransactionsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReportUiState())
    val uiState: StateFlow<ReportUiState> = _uiState.asStateFlow()

    private var reportJob: Job? = null

    init {
        selectPeriod(ReportPeriod.Today)
        loadDatesWithTransactions()
    }

    fun selectPeriod(period: ReportPeriod) {
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()

        val (currentStart, currentEnd, compareStart, compareEnd, label) = when (period) {
            is ReportPeriod.Today -> {
                val cStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
                val cEnd = today.atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()
                val prevDay = today.minusDays(1)
                val pStart = prevDay.atStartOfDay(zone).toInstant().toEpochMilli()
                val pEnd = prevDay.atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()
                PeriodRange(cStart, cEnd, pStart, pEnd, "Laporan Hari Ini")
            }
            is ReportPeriod.ThisWeek -> {
                val monday = today.with(DayOfWeek.MONDAY)
                val sunday = today.with(DayOfWeek.SUNDAY)
                val cStart = monday.atStartOfDay(zone).toInstant().toEpochMilli()
                val cEnd = sunday.atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()
                val prevMonday = monday.minusWeeks(1)
                val prevSunday = sunday.minusWeeks(1)
                val pStart = prevMonday.atStartOfDay(zone).toInstant().toEpochMilli()
                val pEnd = prevSunday.atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()
                val formatter = DateTimeFormatter.ofPattern("d MMM", Locale("id", "ID"))
                val weekLabel = "${monday.format(formatter)} - ${sunday.format(formatter)}"
                PeriodRange(cStart, cEnd, pStart, pEnd, "Laporan Minggu Ini ($weekLabel)")
            }
            is ReportPeriod.ThisMonth -> {
                val firstDay = today.withDayOfMonth(1)
                val lastDay = today.withDayOfMonth(today.lengthOfMonth())
                val cStart = firstDay.atStartOfDay(zone).toInstant().toEpochMilli()
                val cEnd = lastDay.atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()
                val prevFirstDay = firstDay.minusMonths(1)
                val prevLastDay = prevFirstDay.withDayOfMonth(prevFirstDay.lengthOfMonth())
                val pStart = prevFirstDay.atStartOfDay(zone).toInstant().toEpochMilli()
                val pEnd = prevLastDay.atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()
                val monthName = today.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale("id", "ID")))
                PeriodRange(cStart, cEnd, pStart, pEnd, "Laporan Bulan $monthName")
            }
            is ReportPeriod.CustomDate -> {
                val date = period.date
                val cStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
                val cEnd = date.atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()
                val prevDate = date.minusDays(1)
                val pStart = prevDate.atStartOfDay(zone).toInstant().toEpochMilli()
                val pEnd = prevDate.atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()
                val fmt = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("id", "ID"))
                PeriodRange(cStart, cEnd, pStart, pEnd, "Laporan ${date.format(fmt)}")
            }
            is ReportPeriod.CustomRange -> {
                val cStart = period.start.atStartOfDay(zone).toInstant().toEpochMilli()
                val cEnd = period.end.atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()
                val rangeDays = java.time.temporal.ChronoUnit.DAYS.between(period.start, period.end) + 1L
                val prevEnd = period.start.minusDays(1)
                val prevStart = prevEnd.minusDays(rangeDays - 1)
                val pStart = prevStart.atStartOfDay(zone).toInstant().toEpochMilli()
                val pEnd = prevEnd.atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()
                val fmt = DateTimeFormatter.ofPattern("d MMM", Locale("id", "ID"))
                val fmtFull = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("id", "ID"))
                val label = if (period.start == period.end) {
                    "Laporan ${period.start.format(fmtFull)}"
                } else {
                    "Laporan ${period.start.format(fmt)} - ${period.end.format(fmt)} ${period.end.year}"
                }
                PeriodRange(cStart, cEnd, pStart, pEnd, label)
            }
        }

        _uiState.update { it.copy(
            selectedPeriod = period, 
            isLoading = true, 
            periodLabel = label,
            currentStart = currentStart,
            currentEnd = currentEnd,
            compareStart = compareStart,
            compareEnd = compareEnd
        ) }

        android.util.Log.d("ReportVM", "selectPeriod: period=$period, cStart=$currentStart, cEnd=$currentEnd, label=$label")

        reportJob?.cancel()
        reportJob = viewModelScope.launch {
            try {
                getReportByPeriodUseCase(currentStart, currentEnd, compareStart, compareEnd)
                    .collectLatest { result ->
                        android.util.Log.d("ReportVM", "UseCase result: ${result::class.simpleName}")
                        when (result) {
                            is Resource.Loading -> _uiState.update { it.copy(isLoading = true) }
                            is Resource.Error -> {
                                android.util.Log.e("ReportVM", "UseCase error: ${result.message}")
                                _uiState.update { it.copy(isLoading = false, isEmpty = true) }
                            }
                            is Resource.Success -> {
                                val data = result.data ?: ReportDataModel(0, 0, 0, 0.0, 0, 0f, true, emptyList(), emptyList(), emptyList())
                                android.util.Log.d("ReportVM", "Success: txCount=${data.transactionCount}, income=${data.totalIncome}, expense=${data.totalExpense}, net=${data.netIncome}")
                                _uiState.update { state ->
                                    state.copy(
                                        isLoading = false,
                                        totalIncome = data.totalIncome,
                                        totalExpense = data.totalExpense,
                                        netIncome = data.netIncome,
                                        totalWeight = data.totalWeight,
                                        transactionCount = data.transactionCount,
                                        comparisonPercentage = data.comparisonPercentage,
                                        isComparisonPositive = data.isComparisonPositive,
                                        chartData = data.chartData,
                                        materialBreakdown = data.materialBreakdown,
                                        transactions = data.transactions,
                                        isEmpty = data.transactions.isEmpty()
                                    )
                                }
                            }
                        }
                    }
            } catch (e: Exception) {
                android.util.Log.e("ReportVM", "Exception in reportJob", e)
                _uiState.update { it.copy(isLoading = false, isEmpty = true) }
            }
        }
    }

    fun selectCustomDate(date: LocalDate) {
        selectPeriod(ReportPeriod.CustomDate(date))
    }

    fun selectCustomRange(start: LocalDate, end: LocalDate) {
        selectPeriod(ReportPeriod.CustomRange(start, end))
    }

    private fun loadDatesWithTransactions() {
        viewModelScope.launch {
            getDatesWithTransactionsUseCase().collectLatest { result ->
                if (result is Resource.Success) {
                    _uiState.update { it.copy(datesWithTransactions = result.data ?: emptyList()) }
                }
            }
        }
    }
}

private data class PeriodRange(
    val currentStart: Long,
    val currentEnd: Long,
    val compareStart: Long,
    val compareEnd: Long,
    val label: String
)
