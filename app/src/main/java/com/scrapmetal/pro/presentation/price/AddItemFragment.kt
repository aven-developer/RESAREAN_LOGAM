package com.scrapmetal.pro.presentation.price

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.scrapmetal.pro.databinding.FragmentAddItemBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AddItemFragment : Fragment() {

    private var _binding: FragmentAddItemBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AddItemViewModel by viewModels()
    private val args: AddItemFragmentArgs by navArgs()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAddItemBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }

        val materialId = args.materialId
        if (materialId != null) {
            binding.toolbar.title = "Edit Material"
            viewModel.loadMaterial(materialId)
        }

        observeViewModel()
        setupButtons()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.existingMaterial.collect { material ->
                        if (material != null) {
                            binding.etName.setText(material.name)
                            binding.etUnit.setText(material.unit)
                            binding.etPrice.setText(material.currentPrice.toString())
                        }
                    }
                }
                launch {
                    viewModel.saveEvent.collect { event ->
                        when (event) {
                            is SaveEvent.Success -> {
                                Toast.makeText(requireContext(), "Material berhasil disimpan!", Toast.LENGTH_SHORT).show()
                                findNavController().navigateUp()
                            }
                            is SaveEvent.Error -> {
                                Toast.makeText(requireContext(), event.message, Toast.LENGTH_SHORT).show()
                                binding.btnSave.isEnabled = true
                            }
                        }
                    }
                }
            }
        }
    }

    private fun setupButtons() {
        binding.btnSave.setOnClickListener {
            val name = binding.etName.text?.toString()?.trim() ?: ""
            val unit = binding.etUnit.text?.toString()?.trim() ?: ""
            val priceStr = binding.etPrice.text?.toString()?.trim() ?: ""

            if (name.isEmpty()) {
                binding.tilName.error = "Nama material wajib diisi"
                return@setOnClickListener
            }
            binding.tilName.error = null

            if (unit.isEmpty()) {
                binding.tilUnit.error = "Satuan wajib diisi"
                return@setOnClickListener
            }
            binding.tilUnit.error = null

            val price = priceStr.toLongOrNull()
            if (price == null || price <= 0) {
                binding.tilPrice.error = "Harga harus diisi dan lebih dari 0"
                return@setOnClickListener
            }
            binding.tilPrice.error = null

            binding.btnSave.isEnabled = false
            viewModel.saveMaterial(
                materialId = args.materialId,
                name = name,
                unit = unit,
                price = price
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
