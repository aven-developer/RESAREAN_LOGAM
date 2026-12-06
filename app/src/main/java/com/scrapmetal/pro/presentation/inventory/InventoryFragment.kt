package com.scrapmetal.pro.presentation.inventory

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.widget.SearchView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.scrapmetal.pro.databinding.FragmentInventoryBinding
import com.scrapmetal.pro.domain.model.ScrapItem
import com.scrapmetal.pro.utils.UiState
import com.scrapmetal.pro.utils.toRupiah
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class InventoryFragment : Fragment() {

    private var _binding: FragmentInventoryBinding? = null
    private val binding get() = _binding!!
    private val viewModel: InventoryViewModel by viewModels()
    private lateinit var scrapAdapter: ScrapItemAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentInventoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupToolbar()
        setupRecyclerView()
        setupSearchView()
        setupListeners()
        observeViewModel()
        
        // Asumsi warehouseId didapat dari session, kita pakai dummy dulu atau load
        viewModel.initialize("warehouse_main_01")
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            findNavController().navigateUp()
        }
    }

    private fun setupRecyclerView() {
        scrapAdapter = ScrapItemAdapter(
            onItemClick = { item ->
                Toast.makeText(requireContext(), "Detail: ${item.name}", Toast.LENGTH_SHORT).show()
            },
            onEditClick = { item ->
                InventoryBottomSheetFragment(existingItem = item) { updatedItem ->
                    viewModel.updateItem(updatedItem)
                }.show(childFragmentManager, "EditInventorySheet")
            },
            onDeleteClick = { item ->
                viewModel.deleteItem(item.id)
            }
        )
        binding.rvInventory.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = scrapAdapter
        }
    }

    private fun setupSearchView() {
        binding.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                viewModel.setSearchQuery(query.orEmpty())
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                viewModel.setSearchQuery(newText.orEmpty())
                return true
            }
        })
    }

    private fun setupListeners() {
        binding.fabAddItem.setOnClickListener {
            InventoryBottomSheetFragment(existingItem = null) { newItem ->
                viewModel.addItem(newItem)
            }.show(childFragmentManager, "AddInventorySheet")
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                
                launch {
                    viewModel.itemsState.collectLatest { state ->
                        when (state) {
                            is UiState.Loading -> {
                                // Tampilkan loading
                            }
                            is UiState.Success -> {
                                // empty state dihandle di observer filteredItems
                            }
                            is UiState.Error -> {
                                Toast.makeText(requireContext(), state.message, Toast.LENGTH_SHORT).show()
                            }
                            else -> {}
                        }
                    }
                }

                launch {
                    viewModel.filteredItems.collectLatest { items ->
                        scrapAdapter.submitList(items)
                        val isEmpty = items.isEmpty()
                        binding.rvInventory.isVisible = !isEmpty
                        binding.layoutEmptyState.root.isVisible = isEmpty
                    }
                }

                launch {
                    viewModel.totalInventoryValue.collectLatest { total ->
                        binding.tvTotalInventoryValue.text = total.toRupiah()
                    }
                }
                
                launch {
                    viewModel.snackbarEvent.observe(viewLifecycleOwner) { msg ->
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
