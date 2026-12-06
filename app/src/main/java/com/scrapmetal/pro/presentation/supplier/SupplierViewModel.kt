package com.scrapmetal.pro.presentation.supplier

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrapmetal.pro.data.local.dao.SupplierDao
import com.scrapmetal.pro.data.local.entity.SupplierEntity
import com.scrapmetal.pro.utils.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SortType {
    NAME_ASC, TRANSACTIONS_DESC, VALUE_DESC
}

@HiltViewModel
class SupplierViewModel @Inject constructor(
    private val supplierDao: SupplierDao
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<List<SupplierEntity>>>(UiState.Loading)
    val uiState: StateFlow<UiState<List<SupplierEntity>>> = _uiState

    private var currentSortType = SortType.NAME_ASC
    private var currentQuery = ""
    private var allSuppliers = emptyList<SupplierEntity>()

    init {
        loadSuppliers()
    }

    private fun loadSuppliers() {
        viewModelScope.launch {
            supplierDao.getAll().collectLatest { suppliers ->
                allSuppliers = suppliers
                applyFiltersAndSort()
            }
        }
    }

    fun search(query: String) {
        currentQuery = query
        applyFiltersAndSort()
    }

    fun sort(sortType: SortType) {
        currentSortType = sortType
        applyFiltersAndSort()
    }

    private fun applyFiltersAndSort() {
        var filtered = allSuppliers

        if (currentQuery.isNotBlank()) {
            filtered = filtered.filter { it.name.contains(currentQuery, ignoreCase = true) }
        }

        filtered = when (currentSortType) {
            SortType.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
            SortType.TRANSACTIONS_DESC -> filtered.sortedByDescending { it.totalTransactions }
            SortType.VALUE_DESC -> filtered.sortedByDescending { it.totalValue }
        }

        _uiState.value = UiState.Success(filtered)
    }

    fun saveSupplier(name: String, phone: String, address: String, existingSupplier: SupplierEntity? = null) {
        viewModelScope.launch {
            if (existingSupplier != null) {
                val updated = existingSupplier.copy(
                    name = name,
                    phone = phone,
                    address = address
                )
                supplierDao.update(updated)
            } else {
                val newSupplier = SupplierEntity(
                    name = name,
                    phone = phone,
                    address = address,
                    createdAt = System.currentTimeMillis()
                )
                supplierDao.insert(newSupplier)
            }
        }
    }
    
    fun deleteSupplier(supplier: SupplierEntity) {
        viewModelScope.launch {
            supplierDao.delete(supplier)
        }
    }
}
