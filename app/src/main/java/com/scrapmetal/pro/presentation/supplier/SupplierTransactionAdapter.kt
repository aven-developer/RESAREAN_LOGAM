package com.scrapmetal.pro.presentation.supplier

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.scrapmetal.pro.data.local.dao.TransactionWithItems
import com.scrapmetal.pro.databinding.ItemTransactionBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.scrapmetal.pro.utils.toRupiah

class SupplierTransactionAdapter(
    private val onItemClick: (String) -> Unit
) : ListAdapter<TransactionWithItems, SupplierTransactionAdapter.TransactionViewHolder>(DiffCallback()) {

    private val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder {
        val binding = ItemTransactionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TransactionViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class TransactionViewHolder(private val binding: ItemTransactionBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: TransactionWithItems) {
            val transaction = item.transaction
            binding.tvReceiptNumber.text = transaction.receiptNumber
            binding.tvDate.text = dateFormat.format(Date(transaction.date))
            binding.tvTotalValue.text = transaction.totalPrice.toRupiah()
            
            val weightStr = String.format(Locale.US, "%.1f kg", transaction.totalWeight)
            val itemsCount = item.items.size
            binding.tvInfo.text = "$itemsCount item • Total $weightStr"

            binding.root.setOnClickListener { onItemClick(transaction.id) }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<TransactionWithItems>() {
        override fun areItemsTheSame(oldItem: TransactionWithItems, newItem: TransactionWithItems): Boolean {
            return oldItem.transaction.id == newItem.transaction.id
        }

        override fun areContentsTheSame(oldItem: TransactionWithItems, newItem: TransactionWithItems): Boolean {
            return oldItem == newItem
        }
    }
}
