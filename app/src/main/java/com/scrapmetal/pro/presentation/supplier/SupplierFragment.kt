package com.scrapmetal.pro.presentation.supplier

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import androidx.appcompat.widget.SearchView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.ChipGroup
import com.scrapmetal.pro.R
import com.scrapmetal.pro.data.local.entity.SupplierEntity
import com.scrapmetal.pro.databinding.FragmentSupplierBinding
import com.scrapmetal.pro.utils.UiState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SupplierFragment : Fragment() {

    private var _binding: FragmentSupplierBinding? = null
    private val binding get() = _binding!!
    private val viewModel: SupplierViewModel by viewModels()
    private lateinit var supplierAdapter: SupplierAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSupplierBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        
        setupRecyclerView()
        setupSearchView()
        setupSortChips()
        setupListeners()
        observeViewModel()
    }

    private fun setupRecyclerView() {
        supplierAdapter = SupplierAdapter(
            onItemClicked = { supplier ->
                // Navigate to detail
                val action = SupplierFragmentDirections.actionSupplierToDetail(supplier.id)
                findNavController().navigate(action)
            },
            onOptionsClicked = { supplier ->
                showOptionsMenu(supplier)
            }
        )
        binding.rvSuppliers.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = supplierAdapter
        }
    }

    private fun showOptionsMenu(supplier: SupplierEntity) {
        val anchorView = binding.rvSuppliers.findViewHolderForItemId(supplier.id.hashCode().toLong())?.itemView ?: binding.rvSuppliers
        val popup = PopupMenu(requireContext(), anchorView)
        popup.menu.add(0, 1, 0, "Edit")
        popup.menu.add(0, 2, 0, "Hapus")
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> {
                    showAddEditSheet(supplier)
                    true
                }
                2 -> {
                    viewModel.deleteSupplier(supplier)
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    private fun setupSearchView() {
        binding.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                viewModel.search(query.orEmpty())
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                viewModel.search(newText.orEmpty())
                return true
            }
        })
    }

    private fun setupSortChips() {
        binding.cgSort.setOnCheckedStateChangeListener { group, checkedIds ->
            if (checkedIds.isEmpty()) return@setOnCheckedStateChangeListener
            
            val sortType = when (checkedIds.first()) {
                R.id.chipSortName -> SortType.NAME_ASC
                R.id.chipSortTransactions -> SortType.TRANSACTIONS_DESC
                R.id.chipSortValue -> SortType.VALUE_DESC
                else -> SortType.NAME_ASC
            }
            viewModel.sort(sortType)
        }
    }

    private fun setupListeners() {
        binding.fabAddSupplier.setOnClickListener {
            showAddEditSheet(null)
        }
    }

    private fun showAddEditSheet(supplier: SupplierEntity?) {
        AddEditSupplierBottomSheet(supplier) { name, phone, address ->
            viewModel.saveSupplier(name, phone, address, supplier)
        }.show(childFragmentManager, "AddEditSupplierBottomSheet")
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collectLatest { state ->
                    when (state) {
                        is UiState.Idle -> {}
                        is UiState.Loading -> {
                            // Show loading
                        }
                        is UiState.Success -> {
                            val items = state.data
                            supplierAdapter.submitList(items)
                            
                            val isEmpty = items.isEmpty()
                            binding.rvSuppliers.isVisible = !isEmpty
                            binding.layoutEmptyState.root.isVisible = isEmpty
                        }
                        is UiState.Error -> {
                            // Show error
                        }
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
