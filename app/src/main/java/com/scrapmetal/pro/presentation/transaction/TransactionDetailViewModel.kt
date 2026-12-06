package com.scrapmetal.pro.presentation.transaction

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrapmetal.pro.data.local.dao.TransactionWithItems
import com.scrapmetal.pro.data.local.entity.SupplierEntity
import com.scrapmetal.pro.domain.repository.MaterialPriceRepository
import com.scrapmetal.pro.domain.repository.SupplierRepository
import com.scrapmetal.pro.domain.repository.TransactionRepository
import com.scrapmetal.pro.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import javax.inject.Inject

data class TransactionDetailUiState(
    val transactionWithItems: TransactionWithItems? = null,
    val supplierName: String = "Tidak Diketahui",
    val receiptItems: List<String> = emptyList(),
    val photoPath: String? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class TransactionDetailViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val supplierRepository: SupplierRepository,
    private val materialPriceRepository: MaterialPriceRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _uiState = MutableStateFlow(TransactionDetailUiState())
    val uiState: StateFlow<TransactionDetailUiState> = _uiState

    private val formatter = NumberFormat.getCurrencyInstance(Locale("id", "ID"))

    init {
        val transactionId = savedStateHandle.get<String>("transactionId")
        if (transactionId != null) {
            loadTransaction(transactionId)
        } else {
            _uiState.update { it.copy(isLoading = false, error = "ID Transaksi tidak valid") }
        }
    }

    private fun loadTransaction(transactionId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            when (val result = transactionRepository.getTransactionById(transactionId)) {
                is Resource.Success -> {
                    val transactionWithItems = result.data!!

                    // Load supplier name
                    val supplierName = loadSupplierName(transactionWithItems.transaction.supplierId)

                    // Build receipt item strings from each transaction item
                    val receiptItems = transactionWithItems.items.map { item ->
                        val materialName = loadMaterialName(item.materialId)
                        val priceFormatted = formatter.format(item.pricePerKg)
                        val subtotalFormatted = formatter.format(item.subtotal)
                        "$materialName\n${item.weight} kg x $priceFormatted\nSubtotal: $subtotalFormatted"
                    }

                    _uiState.update {
                        it.copy(
                            transactionWithItems = transactionWithItems,
                            supplierName = supplierName,
                            receiptItems = receiptItems,
                            photoPath = transactionWithItems.transaction.photoPath,
                            isLoading = false,
                            error = null
                        )
                    }
                }
                is Resource.Error -> {
                    _uiState.update {
                        it.copy(isLoading = false, error = result.message)
                    }
                }
                is Resource.Loading -> { /* no-op */ }
            }
        }
    }

    private suspend fun loadSupplierName(supplierId: String): String {
        val flow = supplierRepository.getAllSuppliers()
        val result = flow.firstOrNull()
        return if (result is Resource.Success) {
            result.data?.find { it.id == supplierId }?.name ?: "Tidak Diketahui"
        } else "Tidak Diketahui"
    }

    private suspend fun loadMaterialName(materialId: String): String {
        val flow = materialPriceRepository.getAllMaterialsWithHistory()
        val result = flow.firstOrNull()
        return if (result is Resource.Success) {
            result.data?.find { it.material.id == materialId }?.material?.name ?: "Material Tidak Diketahui"
        } else "Material Tidak Diketahui"
    }
}
