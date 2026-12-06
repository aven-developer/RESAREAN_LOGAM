package com.scrapmetal.pro.presentation.supplier

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrapmetal.pro.domain.repository.SupplierRepository
import com.scrapmetal.pro.data.local.dao.SupplierDao
import com.scrapmetal.pro.data.local.dao.MaterialWithHistory
import com.scrapmetal.pro.data.local.entity.SupplierEntity
import com.scrapmetal.pro.domain.usecase.material.GetMaterialListUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.scrapmetal.pro.utils.Resource

import com.scrapmetal.pro.data.local.dao.TransactionDao
import com.scrapmetal.pro.data.local.dao.TransactionWithItems

@HiltViewModel
class SupplierDetailViewModel @Inject constructor(
    private val supplierDao: SupplierDao,
    private val transactionDao: TransactionDao,
    private val supplierRepository: SupplierRepository,
    private val getMaterialListUseCase: GetMaterialListUseCase,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val supplierId: String = savedStateHandle.get<String>("supplierId") ?: ""

    private val _supplier = MutableStateFlow<SupplierEntity?>(null)
    val supplier: StateFlow<SupplierEntity?> = _supplier

    private val _transactions = MutableStateFlow<List<TransactionWithItems>>(emptyList())
    val transactions: StateFlow<List<TransactionWithItems>> = _transactions

    private val _materials = MutableStateFlow<List<MaterialWithHistory>>(emptyList())
    val materials: StateFlow<List<MaterialWithHistory>> = _materials

    init {
        loadSupplier()
        loadMaterials()
        loadTransactions()
    }

    private fun loadSupplier() {
        if (supplierId.isBlank()) return
        
        viewModelScope.launch {
            supplierDao.getByIdFlow(supplierId).collectLatest { data ->
                _supplier.value = data
            }
        }
    }

    private fun loadTransactions() {
        if (supplierId.isBlank()) return
        
        viewModelScope.launch {
            transactionDao.getBySupplierId(supplierId).collectLatest { list ->
                _transactions.value = list
            }
        }
    }

    private fun loadMaterials() {
        viewModelScope.launch {
            getMaterialListUseCase().collectLatest { resource ->
                if (resource is Resource.Success) {
                    _materials.value = resource.data ?: emptyList()
                }
            }
        }
    }

    fun updateSupplier(name: String, phone: String, address: String) {
        val current = _supplier.value ?: return
        viewModelScope.launch {
            val updated = current.copy(name = name, phone = phone, address = address)
            supplierRepository.updateSupplier(updated)
            // Reload supplier to reflect updated data
            val refreshed = supplierDao.getById(supplierId)
            _supplier.value = refreshed
        }
    }
}
