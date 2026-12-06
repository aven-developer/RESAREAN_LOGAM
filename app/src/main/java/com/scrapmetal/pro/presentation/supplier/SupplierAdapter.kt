package com.scrapmetal.pro.presentation.supplier

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.scrapmetal.pro.data.local.entity.SupplierEntity
import com.scrapmetal.pro.databinding.ItemSupplierBinding
import com.scrapmetal.pro.utils.toRupiah

class SupplierAdapter(
    private val onItemClicked: (SupplierEntity) -> Unit,
    private val onOptionsClicked: (SupplierEntity) -> Unit
) : ListAdapter<SupplierEntity, SupplierAdapter.SupplierViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SupplierViewHolder {
        val binding = ItemSupplierBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return SupplierViewHolder(binding)
    }

    override fun onBindViewHolder(holder: SupplierViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class SupplierViewHolder(private val binding: ItemSupplierBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(supplier: SupplierEntity) {
            binding.tvSupplierName.text = supplier.name
            binding.tvAvatarInitial.text = supplier.name.firstOrNull()?.uppercase() ?: "?"
            
            val infoText = "${supplier.phone} • ${supplier.totalTransactions} Transaksi"
            binding.tvSupplierInfo.text = infoText
            
            binding.tvTotalValue.text = "Total: ${supplier.totalValue.toRupiah()}"

            binding.root.setOnClickListener { onItemClicked(supplier) }
            binding.btnOptions.setOnClickListener { onOptionsClicked(supplier) }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<SupplierEntity>() {
        override fun areItemsTheSame(oldItem: SupplierEntity, newItem: SupplierEntity): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: SupplierEntity, newItem: SupplierEntity): Boolean {
            return oldItem == newItem
        }
    }
}
// Force recompile due to item_supplier.xml root view change
