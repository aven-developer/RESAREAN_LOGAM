package com.scrapmetal.pro.presentation.report

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.scrapmetal.pro.databinding.ItemMaterialBreakdownBinding
import com.scrapmetal.pro.domain.model.MaterialBreakdown
import java.text.NumberFormat
import java.util.Locale
import com.scrapmetal.pro.utils.toRupiah

class ReportMaterialAdapter : ListAdapter<MaterialBreakdown, ReportMaterialAdapter.ViewHolder>(DIFF_CALLBACK) {

    inner class ViewHolder(private val binding: ItemMaterialBreakdownBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: MaterialBreakdown) {
            binding.tvMaterialName.text = if (item.supplierName == "Umum") item.name else "${item.name} (${item.supplierName})"
            binding.tvMaterialWeight.text = "${item.totalWeight} kg"
            binding.tvMaterialIncome.text = item.totalIncome.toRupiah()
            binding.tvMaterialPercentage.text = "${item.percentage}%"

            val weightStr = if (item.totalWeight == item.totalWeight.toLong().toDouble()) {
                "${item.totalWeight.toLong()} kg"
            } else {
                String.format("%.2f", item.totalWeight).trimEnd('0').trimEnd('.') + " kg"
            }
            binding.tvMaterialWeight.text = weightStr

            // Animate progress bar
            binding.progressBarMaterial.max = 100
            binding.progressBarMaterial.progress = item.percentage
            binding.progressBarMaterial.progressTintList = ColorStateList.valueOf(item.color)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemMaterialBreakdownBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<MaterialBreakdown>() {
            override fun areItemsTheSame(oldItem: MaterialBreakdown, newItem: MaterialBreakdown): Boolean =
                oldItem.materialId == newItem.materialId && oldItem.supplierName == newItem.supplierName

            override fun areContentsTheSame(oldItem: MaterialBreakdown, newItem: MaterialBreakdown): Boolean =
                oldItem == newItem
        }
    }
}
