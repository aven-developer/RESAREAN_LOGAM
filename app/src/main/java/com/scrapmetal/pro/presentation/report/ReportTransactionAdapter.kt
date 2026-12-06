package com.scrapmetal.pro.presentation.report

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.scrapmetal.pro.databinding.ItemReportTransactionBinding
import com.scrapmetal.pro.domain.model.TransactionUi
import java.text.NumberFormat
import java.util.Locale
import com.scrapmetal.pro.utils.toRupiah

class ReportTransactionAdapter(
    private val onItemClick: (TransactionUi) -> Unit
) : ListAdapter<TransactionUi, ReportTransactionAdapter.ViewHolder>(DIFF_CALLBACK) {

    inner class ViewHolder(private val binding: ItemReportTransactionBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: TransactionUi) {
            binding.tvSellerName.text = item.sellerName
            binding.tvSellerInitial.text = item.sellerInitial
            binding.tvTransactionTime.text = item.timeLabel
            binding.chipMaterial.text = item.materialChipText
            binding.tvTotalPrice.text = item.totalPrice.toRupiah()

            // Show JUAL/BELI badge
            val isSale = item.transactionType == "SALE"
            binding.tvTransactionType.text = if (isSale) "JUAL" else "BELI"
            
            val tv = android.util.TypedValue()
            val context = binding.root.context
            context.theme.resolveAttribute(com.google.android.material.R.attr.colorPrimary, tv, true)
            val primaryColor = tv.data
            context.theme.resolveAttribute(com.google.android.material.R.attr.colorSecondary, tv, true)
            val secondaryColor = tv.data

            val badgeColor = if (isSale) secondaryColor else primaryColor
            val badgeBg = binding.tvTransactionType.background
            if (badgeBg is android.graphics.drawable.GradientDrawable) {
                badgeBg.setColor(badgeColor)
            } else {
                binding.tvTransactionType.setBackgroundColor(badgeColor)
            }
            
            // Color-code price: green for buy (pemasukan barang), blue for sell (penjualan ke pabrik)
            val priceColor = if (isSale) secondaryColor else primaryColor
            binding.tvTotalPrice.setTextColor(priceColor)

            // Set Avatar Circle background with consistent color per seller
            val drawable = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                color = ColorStateList.valueOf(item.avatarColor)
            }
            binding.tvSellerInitial.background = drawable
            binding.tvSellerInitial.setTextColor(Color.WHITE)

            binding.root.setOnClickListener { onItemClick(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemReportTransactionBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<TransactionUi>() {
            override fun areItemsTheSame(oldItem: TransactionUi, newItem: TransactionUi): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: TransactionUi, newItem: TransactionUi): Boolean =
                oldItem == newItem
        }
    }
}
