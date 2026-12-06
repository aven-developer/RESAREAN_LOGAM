package com.scrapmetal.pro.presentation.inventory

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import coil.transform.RoundedCornersTransformation
import com.scrapmetal.pro.R
import com.scrapmetal.pro.databinding.ItemScrapBinding
import com.scrapmetal.pro.domain.model.ScrapItem
import com.scrapmetal.pro.utils.toRupiah
import com.scrapmetal.pro.utils.toWeightString

/**
 * RecyclerView Adapter untuk daftar ScrapItem
 */
class ScrapItemAdapter(
    private val onItemClick: (ScrapItem) -> Unit,
    private val onEditClick: (ScrapItem) -> Unit,
    private val onDeleteClick: (ScrapItem) -> Unit
) : ListAdapter<ScrapItem, ScrapItemAdapter.ViewHolder>(DiffCallback) {

    inner class ViewHolder(private val binding: ItemScrapBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ScrapItem) = with(binding) {
            tvItemName.text = item.name
            tvCategory.text = item.category.displayName
            tvStock.text = item.stockKg.toWeightString()
            tvPricePerKg.text = "${item.pricePerKg.toRupiah()} / kg"
            tvTotalValue.text = (item.stockKg * item.pricePerKg).toRupiah()

            // Load gambar dengan Coil
            ivItemImage.load(item.imageUrl) {
                placeholder(R.drawable.ic_inventory)
                error(R.drawable.ic_inventory)
                crossfade(true)
                transformations(RoundedCornersTransformation(8f))
            }

            // Indikator stok rendah
            val isLowStock = item.stockKg <= 100.0
            tvStockBadge.apply {
                text = if (isLowStock) "Stok Rendah" else "Stok OK"
                setBackgroundResource(
                    if (isLowStock) R.drawable.bg_badge_warning else R.drawable.bg_badge_success
                )
            }

            // Click listeners
            root.setOnClickListener { onItemClick(item) }
            btnEdit.setOnClickListener { onEditClick(item) }
            btnDelete.setOnClickListener { onDeleteClick(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemScrapBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    companion object {
        val DiffCallback = object : DiffUtil.ItemCallback<ScrapItem>() {
            override fun areItemsTheSame(oldItem: ScrapItem, newItem: ScrapItem) =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: ScrapItem, newItem: ScrapItem) =
                oldItem == newItem
        }
    }
}
