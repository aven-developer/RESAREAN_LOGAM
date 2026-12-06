package com.scrapmetal.pro.presentation.price

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.scrapmetal.pro.data.local.entity.MaterialPriceEntity
import com.scrapmetal.pro.databinding.BottomSheetEditPriceBinding
import java.text.NumberFormat
import java.util.Locale
import com.scrapmetal.pro.utils.toRupiah

class EditPriceBottomSheet(
    private val material: MaterialPriceEntity,
    private val onSavePrice: (Long) -> Unit
) : BottomSheetDialogFragment() {

    private var _binding: BottomSheetEditPriceBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetEditPriceBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.tvMaterialName.text = material.name
        binding.tvOldPrice.text = "Harga Lama: ${material.currentPrice.toRupiah()}"

        binding.btnCancel.setOnClickListener {
            dismiss()
        }

        binding.btnSave.setOnClickListener {
            val priceStr = binding.etNewPrice.text.toString()
            if (priceStr.isBlank()) {
                binding.tilNewPrice.error = "Harga tidak boleh kosong"
                return@setOnClickListener
            }

            val newPrice = priceStr.toLongOrNull() ?: 0L
            if (newPrice < 100) {
                binding.tilNewPrice.error = "Harga minimal Rp 100"
                return@setOnClickListener
            }

            binding.tilNewPrice.error = null
            onSavePrice(newPrice)
            dismiss()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
