package com.scrapmetal.pro.presentation.price

import android.animation.ArgbEvaluator
import android.animation.ObjectAnimator
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.scrapmetal.pro.R
import com.scrapmetal.pro.data.local.dao.MaterialWithHistory
import com.scrapmetal.pro.databinding.ItemMaterialPriceBinding
import java.util.Locale
import com.scrapmetal.pro.utils.toRupiah
import java.util.concurrent.TimeUnit

class PriceAdapter(
    private val onEditClicked: (MaterialWithHistory) -> Unit,
    private val onDeleteClicked: (MaterialWithHistory) -> Unit,
    private val onItemClicked: (String) -> Unit
) : ListAdapter<MaterialWithHistory, PriceAdapter.PriceViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PriceViewHolder {
        val binding = ItemMaterialPriceBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return PriceViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PriceViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onBindViewHolder(holder: PriceViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isNotEmpty() && payloads[0] == "PRICE_UPDATED") {
            holder.bind(getItem(position), true)
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    inner class PriceViewHolder(private val binding: ItemMaterialPriceBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: MaterialWithHistory, animateUpdate: Boolean = false) {
            val material = item.material
            binding.tvMaterialName.text = material.name
            binding.tvPricePerKg.text = material.currentPrice.toRupiah()
            binding.tvUnit.text = "/ ${material.unit}"
            
            // Calculate time ago
            val timeDiffMillis = System.currentTimeMillis() - material.updatedAt
            val hoursAgo = TimeUnit.MILLISECONDS.toHours(timeDiffMillis)
            val minutesAgo = TimeUnit.MILLISECONDS.toMinutes(timeDiffMillis)

            val timeAgoStr = when {
                hoursAgo > 24 -> "${TimeUnit.MILLISECONDS.toDays(timeDiffMillis)} hari lalu"
                hoursAgo > 0 -> "$hoursAgo jam lalu"
                minutesAgo > 0 -> "$minutesAgo menit lalu"
                else -> "Baru saja"
            }
            binding.tvUpdateInfo.text = "Update: $timeAgoStr"

            // Trend Icon
            if (item.history.size >= 2) {
                // history di-sort descending berdasar tanggal, 0 = terbaru, 1 = sebelumnya
                val previousPrice = item.history.firstOrNull { it.price != material.currentPrice }?.price ?: material.currentPrice
                when {
                    material.currentPrice > previousPrice -> {
                        binding.ivTrendIcon.setImageResource(R.drawable.ic_trending_up)
                        binding.ivTrendIcon.setColorFilter(ContextCompat.getColor(binding.root.context, R.color.income_green))
                    }
                    material.currentPrice < previousPrice -> {
                        binding.ivTrendIcon.setImageResource(R.drawable.ic_trending_down)
                        binding.ivTrendIcon.setColorFilter(ContextCompat.getColor(binding.root.context, R.color.expense_red))
                    }
                    else -> {
                        binding.ivTrendIcon.setImageDrawable(null)
                    }
                }
            } else {
                binding.ivTrendIcon.setImageDrawable(null)
            }

            binding.btnDeletePrice.setOnClickListener { onDeleteClicked(item) }
            binding.btnEditPrice.setOnClickListener { onEditClicked(item) }
            binding.root.setOnClickListener { onItemClicked(material.id) }

            if (animateUpdate) {
                animateHighlight()
            }
        }

        private fun animateHighlight() {
            val originalColor = ContextCompat.getColor(binding.root.context, R.color.colorSurface)
            val highlightColor = ContextCompat.getColor(binding.root.context, R.color.income_green)
            
            val animator = ObjectAnimator.ofInt(
                binding.cvMain,
                "cardBackgroundColor",
                highlightColor,
                originalColor
            )
            animator.duration = 1000
            animator.setEvaluator(ArgbEvaluator())
            animator.start()
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<MaterialWithHistory>() {
        override fun getChangePayload(oldItem: MaterialWithHistory, newItem: MaterialWithHistory): Any? {
            return if (oldItem.material.currentPrice != newItem.material.currentPrice) {
                "PRICE_UPDATED"
            } else {
                null
            }
        }

        override fun areItemsTheSame(oldItem: MaterialWithHistory, newItem: MaterialWithHistory): Boolean {
            return oldItem.material.id == newItem.material.id
        }

        override fun areContentsTheSame(oldItem: MaterialWithHistory, newItem: MaterialWithHistory): Boolean {
            return oldItem == newItem
        }
    }
}
