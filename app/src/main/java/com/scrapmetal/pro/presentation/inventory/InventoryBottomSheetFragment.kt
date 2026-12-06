package com.scrapmetal.pro.presentation.inventory

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.scrapmetal.pro.R
import com.scrapmetal.pro.databinding.BottomSheetInventoryBinding
import com.scrapmetal.pro.domain.model.ScrapCategory
import com.scrapmetal.pro.domain.model.ScrapItem
import java.util.UUID

class InventoryBottomSheetFragment(
    private val existingItem: ScrapItem? = null,
    private val onSaveClick: (ScrapItem) -> Unit
) : BottomSheetDialogFragment() {

    private var _binding: BottomSheetInventoryBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetInventoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupCategoryDropdown()
        
        if (existingItem != null) {
            binding.tvTitle.text = "Edit Barang Inventori"
            binding.etName.setText(existingItem.name)
            binding.actCategory.setText(existingItem.category.displayName, false)
            binding.etStock.setText(existingItem.stockKg.toString())
            binding.etPrice.setText(existingItem.pricePerKg.toLong().toString())
        }

        binding.btnSave.setOnClickListener {
            val name = binding.etName.text?.toString()?.trim() ?: ""
            val categoryStr = binding.actCategory.text?.toString() ?: ""
            val stockStr = binding.etStock.text?.toString() ?: ""
            val priceStr = binding.etPrice.text?.toString() ?: ""

            if (name.isEmpty()) {
                binding.tilName.error = "Nama barang harus diisi"
                return@setOnClickListener
            } else {
                binding.tilName.error = null
            }

            val category = ScrapCategory.values().find { it.displayName == categoryStr }
            if (category == null) {
                Toast.makeText(requireContext(), "Pilih kategori yang valid", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val stock = stockStr.toDoubleOrNull() ?: 0.0
            val price = priceStr.toDoubleOrNull() ?: 0.0
            
            if (price <= 0) {
                binding.tilPrice.error = "Harga harus lebih dari 0"
                return@setOnClickListener
            } else {
                binding.tilPrice.error = null
            }

            val itemToSave = existingItem?.copy(
                name = name,
                category = category,
                stockKg = stock,
                pricePerKg = price,
                weightKg = stock // Use stock as weight for simplicity in inventory
            ) ?: ScrapItem(
                id = UUID.randomUUID().toString(),
                name = name,
                category = category,
                stockKg = stock,
                pricePerKg = price,
                weightKg = stock,
                warehouseId = "warehouse_main_01"
            )

            onSaveClick(itemToSave)
            dismiss()
        }
    }

    private fun setupCategoryDropdown() {
        val categories = ScrapCategory.values().map { it.displayName }
        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_dropdown_item_1line,
            categories
        )
        binding.actCategory.setAdapter(adapter)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
