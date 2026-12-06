package com.scrapmetal.pro.presentation.price

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.SearchView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import com.scrapmetal.pro.databinding.FragmentPriceBinding
import com.scrapmetal.pro.utils.UiState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class PriceFragment : Fragment() {

    private var _binding: FragmentPriceBinding? = null
    private val binding get() = _binding!!
    private val viewModel: PriceViewModel by viewModels()
    private lateinit var priceAdapter: PriceAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPriceBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupSearchView()
        setupListeners()
        observeViewModel()
    }

    private fun setupRecyclerView() {
        priceAdapter = PriceAdapter(
            onEditClicked = { item ->
                EditPriceBottomSheet(item.material) { newPrice ->
                    viewModel.updatePrice(item.material.id, newPrice)
                }.show(childFragmentManager, "EditPriceBottomSheet")
            },
            onDeleteClicked = { item ->
                androidx.appcompat.app.AlertDialog.Builder(requireContext())
                    .setTitle("Hapus Material")
                    .setMessage("Apakah Anda yakin ingin menghapus \"${item.material.name}\"?")
                    .setPositiveButton("Hapus") { _, _ ->
                        viewModel.deleteMaterial(item.material)
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            },
            onItemClicked = { materialId ->
                val action = PriceFragmentDirections.actionPriceToHistory(materialId)
                findNavController().navigate(action)
            }
        )
        binding.rvPrices.apply {
            layoutManager = GridLayoutManager(requireContext(), 2)
            adapter = priceAdapter
        }
    }

    private fun setupSearchView() {
        binding.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                viewModel.searchMaterial(query.orEmpty())
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                viewModel.searchMaterial(newText.orEmpty())
                return true
            }
        })
    }

    private fun setupListeners() {
        binding.fabAddMaterial.setOnClickListener {
            val action = PriceFragmentDirections.actionPriceToAddItem(null)
            findNavController().navigate(action)
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collectLatest { state ->
                    when (state) {
                        is UiState.Idle -> {}
                        is UiState.Loading -> {
                            // Show loading if needed
                        }
                        is UiState.Success -> {
                            val items = state.data
                            priceAdapter.submitList(items)
                            
                            val isEmpty = items.isEmpty()
                            binding.rvPrices.isVisible = !isEmpty
                            binding.layoutEmptyState.root.isVisible = isEmpty
                        }
                        is UiState.Error -> {
                            // Show error
                        }
                    }
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.toastEvent.collectLatest { message ->
                    com.google.android.material.snackbar.Snackbar.make(binding.root, message, com.google.android.material.snackbar.Snackbar.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
