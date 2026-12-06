package com.scrapmetal.pro.presentation.report

import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.github.mikephil.charting.components.Description
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.snackbar.Snackbar
import com.scrapmetal.pro.utils.toRupiah
import com.scrapmetal.pro.R
import com.scrapmetal.pro.databinding.FragmentReportBinding
import com.scrapmetal.pro.domain.model.ChartPoint
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

@AndroidEntryPoint
class ReportFragment : Fragment() {

    private var _binding: FragmentReportBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ReportViewModel by viewModels()
    private val exportViewModel: ExportViewModel by viewModels()

    private lateinit var materialAdapter: ReportMaterialAdapter
    private lateinit var transactionAdapter: ReportTransactionAdapter

    private var countAnimator: ValueAnimator? = null
    private var progressDialog: AlertDialog? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentReportBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerViews()
        setupChips()
        setupToolbar()
        setupChart()
        observeState()
        observeExportState()
    }

    // ========================================================
    // SETUP
    // ========================================================

    private fun setupRecyclerViews() {
        materialAdapter = ReportMaterialAdapter()
        binding.rvMaterialBreakdown.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = materialAdapter
            isNestedScrollingEnabled = false
        }

        transactionAdapter = ReportTransactionAdapter { tx ->
            // Navigate to detail transaction
            val action = ReportFragmentDirections.actionReportFragmentToTransactionDetailFragment(tx.id)
            findNavController().navigate(action)
        }
        binding.rvTransactions.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = transactionAdapter
            isNestedScrollingEnabled = false
        }
    }

    private fun setupChips() {
        binding.chipToday.setOnClickListener {
            viewModel.selectPeriod(ReportPeriod.Today)
        }
        binding.chipThisWeek.setOnClickListener {
            viewModel.selectPeriod(ReportPeriod.ThisWeek)
        }
        binding.chipThisMonth.setOnClickListener {
            viewModel.selectPeriod(ReportPeriod.ThisMonth)
        }
        binding.chipCustomDate.setOnClickListener {
            showDatePicker()
        }
    }

    private fun setupToolbar() {
        binding.toolbar.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_download_pdf -> {
                    showExportPdfDialog()
                    true
                }
                else -> false
            }
        }
    }

    private fun showExportPdfDialog() {
        val options = arrayOf("Semua Transaksi", "Pemasukan (Jual ke Pabrik)", "Pengeluaran (Beli dari Pemasok)", "📦 Laporan Stok Barang")
        AlertDialog.Builder(requireContext())
            .setTitle("Pilih Jenis Laporan")
            .setItems(options) { _, which ->
                if (which == 3) {
                    // Laporan Stok Barang
                    exportViewModel.exportStockReport()
                } else {
                    val typeFilter = when (which) {
                        1 -> "SALE"
                        2 -> "PURCHASE"
                        else -> null
                    }
                    val currentState = viewModel.uiState.value
                    exportViewModel.exportPdfReport(currentState, typeFilter)
                }
            }
            .show()
    }



    private fun setupChart() {
        binding.lineChart.apply {
            setDrawGridBackground(false)
            description = Description().also { it.isEnabled = false }
            legend.isEnabled = false
            setTouchEnabled(true)
            isDragEnabled = true
            setScaleEnabled(false)

            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                textColor = Color.parseColor("#757575")
                textSize = 9f
                granularity = 1f
            }
            axisLeft.apply {
                setDrawGridLines(true)
                gridColor = Color.parseColor("#F0F0F0")
                gridLineWidth = 0.5f
                textColor = Color.parseColor("#757575")
                textSize = 9f
                valueFormatter = object : ValueFormatter() {
                    override fun getFormattedValue(value: Float): String {
                        return when {
                            value >= 1_000_000f -> String.format("%.0fJt", value / 1_000_000f)
                            value >= 1_000f -> String.format("%.0fRb", value / 1_000f)
                            else -> value.roundToInt().toString()
                        }
                    }
                }
            }
            axisRight.isEnabled = false
        }
    }

    // ========================================================
    // OBSERVE STATE
    // ========================================================

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collectLatest { state ->
                    updateLoadingState(state.isLoading)
                    if (!state.isLoading) {
                        updateHeroCard(state)
                        updateMiniCards(state)
                        updateChart(state.chartData)
                        updateMaterialBreakdown(state)
                        updateTransactionList(state)
                        updateChipSelection(state.selectedPeriod)
                    }
                }
            }
        }
    }

    private fun updateLoadingState(isLoading: Boolean) {
        binding.layoutLoading.visibility = if (isLoading) View.VISIBLE else View.GONE
    }

    private fun updateHeroCard(state: ReportUiState) {
        binding.tvPeriodLabel.text = state.periodLabel
        binding.tvTotalIncome.text = state.totalIncome.toRupiah()
        binding.tvTotalExpense.text = state.totalExpense.toRupiah()
        binding.tvNetProfit.text = state.netIncome.toRupiah()

        if (state.netIncome < 0) {
            binding.tvNetProfit.setTextColor(Color.parseColor("#FFCDD2"))
        } else {
            binding.tvNetProfit.setTextColor(Color.WHITE)
        }

        if (state.comparisonPercentage == 0f) {
            binding.llComparison.visibility = View.INVISIBLE
        } else {
            binding.llComparison.visibility = View.VISIBLE
            val arrow = if (state.isComparisonPositive) "↑" else "↓"
            val color = if (state.isComparisonPositive) "#80FF80" else "#FF8080"
            val pct = String.format("%.1f", state.comparisonPercentage)
            binding.tvComparison.text = "$arrow ${pct}% dari periode sebelumnya"
            binding.tvComparison.setTextColor(Color.parseColor(color))
            binding.ivTrendIcon.setImageResource(
                if (state.isComparisonPositive) R.drawable.ic_trending_up else R.drawable.ic_trending_down
            )
            val iconTint = if (state.isComparisonPositive) "#80FF80" else "#FF8080"
            binding.ivTrendIcon.setColorFilter(Color.parseColor(iconTint))
        }
    }

    private fun updateMiniCards(state: ReportUiState) {
        val weightStr = if (state.totalWeight == state.totalWeight.toLong().toDouble()) {
            "${state.totalWeight.toLong()} kg"
        } else {
            String.format("%.2f", state.totalWeight).trimEnd('0').trimEnd('.') + " kg"
        }
        binding.tvTotalWeight.text = weightStr
        binding.tvTransactionCount.text = "${state.transactionCount} transaksi"
    }

    private fun updateChart(chartData: List<ChartPoint>) {
        if (chartData.isEmpty()) {
            binding.lineChart.visibility = View.GONE
            binding.tvChartEmpty.visibility = View.VISIBLE
            return
        }

        binding.lineChart.visibility = View.VISIBLE
        binding.tvChartEmpty.visibility = View.GONE

        val entries = chartData.mapIndexed { index, point ->
            Entry(index.toFloat(), point.value.toFloat())
        }
        val labels = chartData.map { it.label }

        val tv = android.util.TypedValue()
        requireContext().theme.resolveAttribute(com.google.android.material.R.attr.colorPrimary, tv, true)
        val themePrimary = tv.data
        requireContext().theme.resolveAttribute(com.google.android.material.R.attr.colorSecondary, tv, true)
        val themeSecondary = tv.data

        val dataSet = LineDataSet(entries, "Pendapatan").apply {
            color = themePrimary
            lineWidth = 2.5f
            setCircleColor(themeSecondary)
            circleRadius = 4f
            setDrawCircleHole(false)
            mode = LineDataSet.Mode.CUBIC_BEZIER
            cubicIntensity = 0.2f
            setDrawValues(false)
            setDrawFilled(true)
            fillColor = themePrimary
            fillAlpha = 30
            highLightColor = themeSecondary
            setDrawHighlightIndicators(true)
        }

        binding.lineChart.apply {
            xAxis.valueFormatter = object : ValueFormatter() {
                override fun getFormattedValue(value: Float): String =
                    labels.getOrElse(value.toInt()) { "" }
            }
            data = LineData(dataSet)
            animateY(600)
            invalidate()
        }
    }

    private fun updateMaterialBreakdown(state: ReportUiState) {
        if (state.materialBreakdown.isEmpty()) {
            binding.rvMaterialBreakdown.visibility = View.GONE
            binding.tvEmptyMaterial.visibility = View.VISIBLE
        } else {
            binding.rvMaterialBreakdown.visibility = View.VISIBLE
            binding.tvEmptyMaterial.visibility = View.GONE
            materialAdapter.submitList(state.materialBreakdown)
        }
    }

    private fun updateTransactionList(state: ReportUiState) {
        val count = state.transactionCount
        binding.tvTransactionSectionTitle.text = "🧾 Detail Transaksi${if (count > 0) " ($count)" else ""}"

        if (state.isEmpty) {
            binding.rvTransactions.visibility = View.GONE
            binding.layoutEmptyState.visibility = View.VISIBLE
        } else {
            binding.rvTransactions.visibility = View.VISIBLE
            binding.layoutEmptyState.visibility = View.GONE
            transactionAdapter.submitList(state.transactions)
        }
    }

    private fun updateChipSelection(period: ReportPeriod) {
        // Update toolbar subtitle
        val subtitle = "Menampilkan: ${viewModel.uiState.value.periodLabel.replace("Laporan ", "")}"
        binding.toolbar.subtitle = subtitle

        // Highlight active chip
        val isCustom = period is ReportPeriod.CustomDate || period is ReportPeriod.CustomRange
        binding.chipToday.isChecked = period is ReportPeriod.Today
        binding.chipThisWeek.isChecked = period is ReportPeriod.ThisWeek
        binding.chipThisMonth.isChecked = period is ReportPeriod.ThisMonth
        binding.chipCustomDate.isChecked = isCustom

        if (period is ReportPeriod.CustomDate) {
            val fmt = java.time.format.DateTimeFormatter.ofPattern("d MMM", Locale("id", "ID"))
            binding.chipCustomDate.text = "📅 ${period.date.format(fmt)}"
        } else if (period is ReportPeriod.CustomRange) {
            val fmt = java.time.format.DateTimeFormatter.ofPattern("d MMM", Locale("id", "ID"))
            binding.chipCustomDate.text = "📅 ${period.start.format(fmt)} - ${period.end.format(fmt)}"
        } else {
            binding.chipCustomDate.text = "📅 Pilih Tanggal"
        }

        updateChipVisuals()
    }

    private fun updateChipVisuals() {
        val chips = listOf(
            binding.chipToday,
            binding.chipThisWeek,
            binding.chipThisMonth,
            binding.chipCustomDate
        )
        val typedValue = android.util.TypedValue()
        val primaryColor: Int
        val primaryVariantColor: Int
        requireContext().theme.resolveAttribute(com.google.android.material.R.attr.colorPrimary, typedValue, true)
        primaryColor = typedValue.data
        requireContext().theme.resolveAttribute(com.google.android.material.R.attr.colorPrimaryVariant, typedValue, true)
        primaryVariantColor = typedValue.data

        chips.forEach { chip ->
            if (chip.isChecked) {
                chip.chipBackgroundColor = android.content.res.ColorStateList.valueOf(primaryVariantColor)
                chip.alpha = 1f
                chip.scaleX = 1.05f
                chip.scaleY = 1.05f
            } else {
                chip.chipBackgroundColor = android.content.res.ColorStateList.valueOf(primaryColor)
                chip.alpha = 0.65f
                chip.scaleX = 1f
                chip.scaleY = 1f
            }
        }
    }

    // ========================================================
    // DATE PICKER
    // ========================================================

    private fun showDatePicker() {
        val datePicker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Pilih Tanggal Laporan")
            .setSelection(MaterialDatePicker.todayInUtcMilliseconds())
            .build()

        datePicker.addOnPositiveButtonClickListener { selection ->
            // MaterialDatePicker returns UTC milliseconds for the selected date at midnight.
            // We must use UTC to convert it back to LocalDate to avoid timezone shift bugs.
            val localDate = Instant.ofEpochMilli(selection)
                .atZone(ZoneId.of("UTC"))
                .toLocalDate()
            viewModel.selectCustomDate(localDate)
        }

        datePicker.show(parentFragmentManager, "DATE_PICKER")
    }

    // ========================================================
    // ANIMATION
    // ========================================================

    private fun animateCount(targetValue: Long) {
        countAnimator?.cancel()
        countAnimator = ValueAnimator.ofFloat(0f, targetValue.toFloat()).apply {
            duration = 1000
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val value = (anim.animatedValue as Float).toLong()
                binding.tvTotalIncome.text = value.toRupiah()
            }
            start()
        }
    }

    // ========================================================
    // EXPORT
    // ========================================================

    private fun observeExportState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                exportViewModel.exportState.collectLatest { state ->
                    when (state) {
                        is ExportState.Idle -> showProgressDialog(false)
                        is ExportState.Loading -> showProgressDialog(true)
                        is ExportState.Success -> {
                            showProgressDialog(false)
                            sharePdf(state.file)
                            exportViewModel.resetState()
                        }
                        is ExportState.Error -> {
                            showProgressDialog(false)
                            Snackbar.make(
                                binding.root,
                                "Gagal mengekspor PDF: ${state.message}",
                                Snackbar.LENGTH_LONG
                            ).show()
                            exportViewModel.resetState()
                        }
                    }
                }
            }
        }
    }

    private fun showProgressDialog(show: Boolean) {
        if (show) {
            if (progressDialog == null || progressDialog?.isShowing == false) {
                progressDialog = AlertDialog.Builder(requireContext())
                    .setTitle("Membuat PDF")
                    .setMessage("Membuat laporan PDF, mohon tunggu...")
                    .setCancelable(false)
                    .create()
            }
            progressDialog?.show()
        } else {
            progressDialog?.dismiss()
        }
    }

    private fun sharePdf(file: File) {
        val uri = FileProvider.getUriForFile(
            requireContext(),
            "${requireContext().packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Laporan Pendapatan Resarean Logam")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Bagikan Laporan PDF"))
    }

    override fun onDestroyView() {
        countAnimator?.cancel()
        progressDialog?.dismiss()
        super.onDestroyView()
        _binding = null
    }
}
