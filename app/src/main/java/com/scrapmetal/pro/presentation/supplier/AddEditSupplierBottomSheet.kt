package com.scrapmetal.pro.presentation.supplier

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.scrapmetal.pro.data.local.entity.SupplierEntity
import com.scrapmetal.pro.databinding.BottomSheetSupplierBinding

class AddEditSupplierBottomSheet(
    private val supplier: SupplierEntity?,
    private val onSave: (name: String, phone: String, address: String) -> Unit
) : BottomSheetDialogFragment() {

    private var _binding: BottomSheetSupplierBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetSupplierBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupUI()
        setupListeners()
    }

    private fun setupUI() {
        if (supplier != null) {
            binding.tvSheetTitle.text = "Edit Pemasok"
            binding.etName.setText(supplier.name)
            binding.etPhone.setText(supplier.phone)
            binding.etAddress.setText(supplier.address)
        } else {
            binding.tvSheetTitle.text = "Tambah Pemasok"
        }
    }

    private fun setupListeners() {
        binding.btnCancel.setOnClickListener {
            dismiss()
        }

        binding.btnSave.setOnClickListener {
            val name = binding.etName.text.toString().trim()
            var phone = binding.etPhone.text.toString().trim()
            val address = binding.etAddress.text.toString().trim()

            var isValid = true

            if (name.isBlank()) {
                binding.tilName.error = "Nama tidak boleh kosong"
                isValid = false
            } else {
                binding.tilName.error = null
            }

            if (phone.isBlank()) {
                binding.tilPhone.error = "Nomor HP tidak boleh kosong"
                isValid = false
            } else {
                // Normalisasi ke format 62
                if (phone.startsWith("0")) {
                    phone = "62" + phone.substring(1)
                } else if (phone.startsWith("+62")) {
                    phone = phone.substring(1)
                }
                
                if (!phone.startsWith("62") || phone.length < 10) {
                    binding.tilPhone.error = "Gunakan format 08x atau 628x"
                    isValid = false
                } else {
                    binding.tilPhone.error = null
                }
            }

            if (isValid) {
                onSave(name, phone, address)
                dismiss()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
