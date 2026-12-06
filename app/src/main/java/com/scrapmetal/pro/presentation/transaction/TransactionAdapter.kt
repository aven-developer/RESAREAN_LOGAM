package com.scrapmetal.pro.presentation.transaction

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

class TransactionAdapter(
    private val onItemClick: (TransactionWithItems) -> Unit
) : ListAdapter<TransactionWithItems, TransactionAdapter.TransactionViewHolder>(TransactionDiffCallback()) {

    /** Map supplierId → supplierName, diperbarui dari Fragment/Activity */
    var supplierMap: Map<String, String> = emptyMap()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder {
        val binding = ItemTransactionBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return TransactionViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class TransactionViewHolder(private val binding: ItemTransactionBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))

        init {
            binding.root.setOnClickListener {
                val position = bindingAdapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    onItemClick(getItem(position))
                }
            }
        }

        fun bind(item: TransactionWithItems) {
            val supplierName = supplierMap[item.transaction.supplierId] ?: "Tidak Diketahui"

            // Avatar: ambil inisial dari nama (maks 2 huruf pertama tiap kata)
            val initials = supplierName
                .trim()
                .split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercaseChar().toString() }
                .ifEmpty { "?" }

            binding.tvAvatar.text = initials
            binding.tvSupplierName.text = supplierName
            binding.tvReceiptNumber.text = item.transaction.receiptNumber
            binding.tvDate.text = dateFormat.format(Date(item.transaction.date))
            binding.tvTotalValue.text = item.transaction.totalPrice.toRupiah()

            val totalItems = item.items.size
            val totalWeight = item.items.sumOf { it.weight }
            val weightStr = String.format("%.2f", totalWeight).trimEnd('0').trimEnd('.')
            binding.tvInfo.text = "$totalItems item • $weightStr kg"
        }
    }

    class TransactionDiffCallback : DiffUtil.ItemCallback<TransactionWithItems>() {
        override fun areItemsTheSame(
            oldItem: TransactionWithItems,
            newItem: TransactionWithItems
        ): Boolean {
            return oldItem.transaction.id == newItem.transaction.id
        }

        override fun areContentsTheSame(
            oldItem: TransactionWithItems,
            newItem: TransactionWithItems
        ): Boolean {
            return oldItem == newItem
        }
    }
}
