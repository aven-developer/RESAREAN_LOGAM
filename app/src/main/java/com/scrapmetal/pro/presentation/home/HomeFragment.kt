package com.scrapmetal.pro.presentation.home

import android.animation.ValueAnimator
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.scrapmetal.pro.R
import com.scrapmetal.pro.databinding.FragmentHomeBinding
import com.scrapmetal.pro.databinding.ItemTransactionBinding
import com.scrapmetal.pro.domain.model.DashboardData
import com.scrapmetal.pro.domain.model.TransactionSummary
import com.scrapmetal.pro.utils.UiState
import com.scrapmetal.pro.utils.AppPreferencesManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import androidx.recyclerview.widget.GridLayoutManager
import androidx.appcompat.widget.SearchView
import com.scrapmetal.pro.presentation.price.PriceAdapter
import com.scrapmetal.pro.presentation.price.EditPriceBottomSheet
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import com.scrapmetal.pro.utils.toRupiah

@AndroidEntryPoint
class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by viewModels()
    private var shimmerAnimation: AlphaAnimation? = null
    private lateinit var recentTxAdapter: RecentTransactionAdapter
    private lateinit var priceAdapter: PriceAdapter

    @Inject
    lateinit var preferencesManager: AppPreferencesManager

    @Inject
    lateinit var syncManager: com.scrapmetal.pro.core.worker.SyncManager

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupViews()
        setupChart()
        setupRecyclerView()
        observeViewModel()
    }

    private fun setupViews() {
        val dateFormat = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("id", "ID"))
        binding.tvDate.text = dateFormat.format(Date())
        binding.tvGreeting.text = "Selamat datang, Juragan!"

        // DEBUG: Tekan lama teks sapaan untuk test Firestore langsung
        binding.tvGreeting.setOnLongClickListener {
            syncManager.testFirestoreConnection { result ->
                activity?.runOnUiThread {
                    com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Debug Sync")
                        .setMessage(result)
                        .setPositiveButton("OK", null)
                        .setNeutralButton("Restart Sync") { _, _ ->
                            syncManager.startRealtimeSync()
                            syncManager.triggerImmediateSync()
                            com.google.android.material.snackbar.Snackbar.make(binding.root, "Sync restarted!", com.google.android.material.snackbar.Snackbar.LENGTH_SHORT).show()
                        }
                        .show()
                }
            }
            true
        }

        // FIX: Wire "Lihat Semua" buttons
        binding.btnViewAllReport.setOnClickListener {
            findNavController().navigate(R.id.reportFragment)
        }

        binding.btnViewAllTransactions.setOnClickListener {
            findNavController().navigate(R.id.transactionFragment)
        }


        // Add Material FAB
        binding.fabAddMaterial.setOnClickListener {
            val action = HomeFragmentDirections.actionHomeToAddItem(null)
            findNavController().navigate(action)
        }
    }

    private fun setupRecyclerView() {
        recentTxAdapter = RecentTransactionAdapter { transactionId ->
            val bundle = android.os.Bundle().apply {
                putString("transactionId", transactionId)
            }
            findNavController().navigate(R.id.action_home_to_transactionDetail, bundle)
        }
        binding.rvRecentTransactions.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = recentTxAdapter
        }

        priceAdapter = PriceAdapter(
            onEditClicked = { item ->
                EditPriceBottomSheet(item.material) { newPrice ->
                    viewModel.updatePrice(item.material.id, newPrice)
                }.show(childFragmentManager, "EditPriceBottomSheet")
            },
            onDeleteClicked = { item ->
                androidx.appcompat.app.AlertDialog.Builder(requireContext())
                    .setTitle("Hapus Material")
                    .setMessage("Apakah Anda yakin ingin menghapus \"${item.material.name}\"?")
                    .setPositiveButton("Hapus") { _, _ ->
                        viewModel.deleteMaterial(item.material)
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            },
            onItemClicked = { materialId ->
                val action = HomeFragmentDirections.actionHomeToPriceHistory(materialId)
                findNavController().navigate(action)
            }
        )
        binding.rvPrices.apply {
            layoutManager = GridLayoutManager(requireContext(), 2)
            adapter = priceAdapter
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.toastEvent.collectLatest { message ->
                    com.google.android.material.snackbar.Snackbar.make(binding.root, message, com.google.android.material.snackbar.Snackbar.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun setupChart() {
        binding.barChart.apply {
            description.isEnabled = false
            setDrawGridBackground(false)
            setDrawBorders(false)
            axisLeft.setDrawGridLines(false)
            axisLeft.axisMinimum = 0f
            axisRight.isEnabled = false
            xAxis.position = XAxis.XAxisPosition.BOTTOM
            xAxis.setDrawGridLines(false)
            legend.isEnabled = false
            setNoDataText("Belum ada data transaksi")
            setNoDataTextColor(resources.getColor(R.color.neutral_grey, null))
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.dashboardState.collectLatest { state ->
                    when (state) {
                        is UiState.Loading -> showLoading(true)
                        is UiState.Success -> {
                            showLoading(false)
                            bindData(state.data)
                        }
                        is UiState.Error -> {
                            showLoading(false)
                            binding.tvTotalAllTime.visibility = android.view.View.VISIBLE
                            binding.tvTotalAllTime.text = "ERROR: ${state.message}"
                            bindData(DashboardData(
                                todayIncome = 0L,
                                weekIncome = 0L,
                                monthIncome = 0L,
                                allTimeIncome = 0L,
                                dailyIncomeChart = emptyList(),
                                recentTransactions = emptyList(),
                                topMaterial = "Belum Ada"
                            ))
                        }
                        is UiState.Idle -> showLoading(false)
                    }
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.priceState.collectLatest { state ->
                    when (state) {
                        is UiState.Idle -> {}
                        is UiState.Loading -> {
                            // Loading state
                        }
                        is UiState.Success -> {
                            val items = state.data
                            priceAdapter.submitList(items)
                            
                            val isEmpty = items.isEmpty()
                            binding.rvPrices.isVisible = !isEmpty
                            binding.layoutEmptyPriceState.root.isVisible = isEmpty
                        }
                        is UiState.Error -> {
                            // Error state
                        }
                    }
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    preferencesManager.targetPendapatan,
                    viewModel.dashboardState
                ) { target, state ->
                    Pair(target, state)
                }.collectLatest { (target, state) ->
                    if (state is UiState.Success) {
                        bindTargetRevenue(target, state.data.monthIncome)
                    } else {
                        bindTargetRevenue(target, 0L)
                    }
                }
            }
        }
    }

    private fun bindTargetRevenue(target: Long, current: Long) {
        if (target <= 0L) {
            binding.cardTargetRevenue.isVisible = false
            return
        }
        binding.cardTargetRevenue.isVisible = true
        val pct = if (target > 0) ((current.toDouble() / target.toDouble()) * 100).toInt().coerceIn(0, 100) else 0
        binding.tvTargetAchievement.text = "$pct%"
        binding.progressTarget.setProgress(pct, true)
        
        val targetStr = target.toRupiah()
        val currentStr = current.toRupiah()
        binding.tvTargetStatus.text = "Target: $targetStr / Terkumpul: $currentStr"
    }

    private fun bindData(data: DashboardData) {
        animateCounter(binding.tvTodayIncomeVal, data.todayIncome)
        animateCounter(binding.tvTodayExpenseVal, data.todayExpense)
        
        animateCounter(binding.tvMonthIncomeVal, data.monthIncome)
        animateCounter(binding.tvWeekIncomeVal, data.weekIncome)

        binding.tvTotalAllTime.visibility = android.view.View.GONE

        if (data.recentTransactions.isEmpty()) {
            binding.rvRecentTransactions.isVisible = false
            binding.layoutEmptyState.root.isVisible = true
        } else {
            binding.rvRecentTransactions.isVisible = true
            binding.layoutEmptyState.root.isVisible = false
            recentTxAdapter.submitList(data.recentTransactions)
        }

        updateChart(data.dailyIncomeChart)
    }

    private fun animateCounter(textView: android.widget.TextView, targetValue: Long, prefix: String = "") {
        val animator = ValueAnimator.ofObject(android.animation.TypeEvaluator<Long> { fraction, startValue, endValue ->
            startValue + ((endValue - startValue) * fraction).toLong()
        }, 0L, targetValue)
        animator.duration = 1000
        
        animator.addUpdateListener { animation ->
            val value = animation.animatedValue as Long
            textView.text = "$prefix${value.toRupiah()}"
        }
        animator.start()
    }

    private fun updateChart(chartData: List<Pair<String, Long>>) {
        if (chartData.isEmpty()) {
            binding.barChart.clear()
            binding.barChart.invalidate()
            return
        }

        val entries = chartData.mapIndexed { index, pair ->
            BarEntry(index.toFloat(), pair.second.toFloat())
        }
        
        // Convert "2026-06-21" to "21/6"
        val labels = chartData.map { pair ->
            try {
                val parts = pair.first.split("-")
                if (parts.size == 3) {
                    val day = parts[2].toInt().toString()
                    val month = parts[1].toInt().toString()
                    "$day/$month"
                } else {
                    pair.first
                }
            } catch (e: Exception) {
                pair.first
            }
        }

        val typedValue = android.util.TypedValue()
        requireContext().theme.resolveAttribute(android.R.attr.colorPrimary, typedValue, true)
        
        val dataSet = BarDataSet(entries, "Pendapatan")
        dataSet.color = typedValue.data
        dataSet.valueTextSize = 10f

        binding.barChart.xAxis.apply {
            valueFormatter = IndexAxisValueFormatter(labels)
            labelRotationAngle = -45f
            granularity = 1f
            isGranularityEnabled = true
            labelCount = labels.size
            setAvoidFirstLastClipping(true)
        }

        binding.barChart.data = BarData(dataSet)
        binding.barChart.setVisibleXRangeMaximum(7f)
        binding.barChart.invalidate()
        binding.barChart.animateY(1000)
    }

    private fun showLoading(isLoading: Boolean) {
        binding.shimmerOverlay.isVisible = isLoading
        if (isLoading) {
            if (shimmerAnimation == null) {
                shimmerAnimation = AlphaAnimation(1f, 0.4f).apply {
                    duration = 800
                    repeatCount = Animation.INFINITE
                    repeatMode = Animation.REVERSE
                }
            }
            binding.shimmerOverlay.startAnimation(shimmerAnimation)
        } else {
            binding.shimmerOverlay.clearAnimation()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    // Simple Adapter for Recent Transactions
    inner class RecentTransactionAdapter(
        private val onItemClick: (String) -> Unit
    ) : RecyclerView.Adapter<RecentTransactionAdapter.ViewHolder>() {
        private var items = listOf<TransactionSummary>()

        fun submitList(newItems: List<TransactionSummary>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val binding = ItemTransactionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return ViewHolder(binding)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            val format = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))

            // Avatar: ambil inisial dari nama penjual (maks 2 huruf pertama tiap kata)
            val initials = item.supplierName
                .trim()
                .split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercaseChar().toString() }
                .ifEmpty { "?" }

            holder.binding.tvAvatar.text = initials
            holder.binding.tvSupplierName.text = item.supplierName
            holder.binding.tvReceiptNumber.text = item.receiptNumber
            holder.binding.tvDate.text = format.format(Date(item.date))

            val weightStr = String.format("%.2f", item.totalWeight).trimEnd('0').trimEnd('.')
            holder.binding.tvInfo.text = "${item.itemCount} item • $weightStr kg"

            holder.binding.tvTotalValue.text = item.totalPrice.toRupiah()

            // FIX: Item click navigates to detail
            holder.itemView.setOnClickListener { onItemClick(item.id) }
        }

        override fun getItemCount(): Int = items.size

        inner class ViewHolder(val binding: ItemTransactionBinding) : RecyclerView.ViewHolder(binding.root)
    }
}
