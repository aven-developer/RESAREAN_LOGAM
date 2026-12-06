package com.scrapmetal.pro.presentation.transaction

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrapmetal.pro.data.local.dao.TransactionWithItems
import com.scrapmetal.pro.core.worker.SyncManager
import com.scrapmetal.pro.domain.repository.SupplierRepository
import com.scrapmetal.pro.domain.repository.TransactionRepository
import com.scrapmetal.pro.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TransactionHistoryUiState(
    val transactions: List<TransactionWithItems> = emptyList(),
    val supplierMap: Map<String, String> = emptyMap(), // supplierId -> name
    val isLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class TransactionHistoryViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val supplierRepository: SupplierRepository,
    private val syncManager: SyncManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(TransactionHistoryUiState())
    val uiState: StateFlow<TransactionHistoryUiState> = _uiState

    val searchQuery = MutableStateFlow("")
    val filterType = MutableStateFlow("Semua") // "Semua", "Tunai", "Transfer"
    val sortOrder = MutableStateFlow("Terbaru") // "Terbaru", "Terlama", "Terbesar", "Terkecil"

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            combine(
                transactionRepository.getAllTransactions(),
                supplierRepository.getAllSuppliers(),
                searchQuery,
                filterType,
                sortOrder
            ) { txResult, suppResult, query, filter, sort ->
                val transactions = when (txResult) {
                    is Resource.Success -> txResult.data ?: emptyList()
                    else -> emptyList()
                }
                val supplierMap: Map<String, String> = when (suppResult) {
                    is Resource.Success -> suppResult.data
                        ?.associateBy({ it.id }, { it.name })
                        ?: emptyMap()
                    else -> emptyMap()
                }

                // 1. Filter by search query (supplier name or receipt number)
                var filtered = if (query.isBlank()) {
                    transactions
                } else {
                    transactions.filter { tx ->
                        val suppName = supplierMap[tx.transaction.supplierId] ?: "Pemasok"
                        suppName.contains(query, ignoreCase = true) ||
                                tx.transaction.receiptNumber.contains(query, ignoreCase = true)
                    }
                }

                // 2. Filter by payment method
                if (filter != "Semua") {
                    filtered = filtered.filter { tx ->
                        tx.transaction.paymentMethod.equals(filter, ignoreCase = true)
                    }
                }

                // 3. Sort
                filtered = when (sort) {
                    "Terlama" -> filtered.sortedBy { it.transaction.date }
                    "Terbesar" -> filtered.sortedByDescending { it.transaction.totalPrice }
                    "Terkecil" -> filtered.sortedBy { it.transaction.totalPrice }
                    else -> filtered.sortedByDescending { it.transaction.date } // Terbaru
                }

                val hasError = txResult is Resource.Error
                TransactionHistoryUiState(
                    transactions = filtered,
                    supplierMap = supplierMap,
                    isLoading = false,
                    error = if (hasError) (txResult as Resource.Error).message else null
                )
            }.collectLatest { state ->
                _uiState.value = state
            }
        }
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setFilterType(type: String) {
        filterType.value = type
    }

    fun setSortOrder(order: String) {
        sortOrder.value = order
    }

    fun refresh() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _uiState.update { it.copy(isLoading = true) }
            syncManager.syncNow()
            _uiState.update { it.copy(isLoading = false) }
        }
    }
}
