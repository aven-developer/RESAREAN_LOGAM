package com.scrapmetal.pro.presentation.price

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.scrapmetal.pro.R
import com.scrapmetal.pro.data.local.entity.PriceHistoryEntity
import com.scrapmetal.pro.databinding.FragmentPriceHistoryBinding
import com.scrapmetal.pro.utils.UiState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.scrapmetal.pro.utils.toRupiah

@AndroidEntryPoint
class PriceHistoryFragment : Fragment() {

    private var _binding: FragmentPriceHistoryBinding? = null
    private val binding get() = _binding!!
    private val viewModel: PriceHistoryViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPriceHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        setupChart()
        observeViewModel()
    }

    private fun setupChart() {
        binding.lineChart.apply {
            description.isEnabled = false
            setTouchEnabled(true)
            isDragEnabled = true
            setScaleEnabled(false)
            setDrawGridBackground(false)
            
            xAxis.position = XAxis.XAxisPosition.BOTTOM
            xAxis.setDrawGridLines(false)
            xAxis.granularity = 1f
            xAxis.labelRotationAngle = -45f

            axisLeft.setDrawGridLines(true)
            axisLeft.axisMinimum = 0f
            axisRight.isEnabled = false
            legend.isEnabled = false
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collectLatest { state ->
                    when (state) {
                        is UiState.Success -> {
                            bindData(state.data)
                        }
                        else -> {
                            // Handle Loading/Error
                        }
                    }
                }
            }
        }
    }

    private fun bindData(data: PriceHistoryData) {
        binding.tvHighestPrice.text = data.highestPrice.toRupiah()
        binding.tvLowestPrice.text = data.lowestPrice.toRupiah()
        binding.tvAvgPrice.text = data.averagePrice.toRupiah()

        updateChart(data.history)
    }

    private fun updateChart(history: List<PriceHistoryEntity>) {
        if (history.isEmpty()) {
            binding.lineChart.clear()
            return
        }

        // Sort chronological order for chart (oldest first)
        val sorted = history.sortedBy { it.recordedAt }
        
        val entries = ArrayList<Entry>()
        val labels = ArrayList<String>()
        val dateFormat = SimpleDateFormat("dd MMM", Locale("id", "ID"))

        sorted.forEachIndexed { index, item ->
            entries.add(Entry(index.toFloat(), item.price.toFloat()))
            labels.add(dateFormat.format(Date(item.recordedAt)))
        }

        val dataSet = LineDataSet(entries, "Harga")
        val typedValue = android.util.TypedValue()
        requireContext().theme.resolveAttribute(com.google.android.material.R.attr.colorPrimary, typedValue, true)
        dataSet.color = typedValue.data
        dataSet.valueTextColor = Color.BLACK
        dataSet.valueTextSize = 10f
        dataSet.lineWidth = 2f
        dataSet.circleRadius = 4f
        requireContext().theme.resolveAttribute(com.google.android.material.R.attr.colorSecondary, typedValue, true)
        dataSet.setCircleColor(typedValue.data)
        dataSet.mode = LineDataSet.Mode.CUBIC_BEZIER

        binding.lineChart.xAxis.valueFormatter = IndexAxisValueFormatter(labels)
        binding.lineChart.data = LineData(dataSet)
        binding.lineChart.invalidate()
        binding.lineChart.animateX(1000)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
