package com.scrapmetal.pro.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrapmetal.pro.data.local.dao.MaterialWithHistory
import com.scrapmetal.pro.data.local.entity.MaterialPriceEntity
import com.scrapmetal.pro.domain.model.DashboardData
import com.scrapmetal.pro.domain.repository.MaterialPriceRepository
import com.scrapmetal.pro.domain.repository.TransactionRepository
import com.scrapmetal.pro.domain.usecase.material.GetMaterialListUseCase
import com.scrapmetal.pro.domain.usecase.material.UpdateMaterialPriceUseCase
import com.scrapmetal.pro.domain.usecase.transaction.GetDashboardSummaryUseCase
import com.scrapmetal.pro.utils.Resource
import com.scrapmetal.pro.utils.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val getDashboardSummaryUseCase: GetDashboardSummaryUseCase,
    private val getMaterialListUseCase: GetMaterialListUseCase,
    private val updateMaterialPriceUseCase: UpdateMaterialPriceUseCase,
    private val materialPriceRepository: MaterialPriceRepository,
    private val transactionRepository: TransactionRepository
) : ViewModel() {

    private val _dashboardState = MutableStateFlow<UiState<DashboardData>>(UiState.Loading)
    val dashboardState: StateFlow<UiState<DashboardData>> = _dashboardState

    private val _priceState = MutableStateFlow<UiState<List<MaterialWithHistory>>>(UiState.Loading)
    val priceState: StateFlow<UiState<List<MaterialWithHistory>>> = _priceState

    private val _toastEvent = MutableSharedFlow<String>()
    val toastEvent = _toastEvent.asSharedFlow()

    private var allMaterials: List<MaterialWithHistory> = emptyList()

    init {
        loadDashboard()
        loadMaterials()
    }

    fun loadDashboard() {
        viewModelScope.launch {
            _dashboardState.value = UiState.Loading
            getDashboardSummaryUseCase().collectLatest { result ->
                when (result) {
                    is Resource.Success -> {
                        _dashboardState.value = UiState.Success(result.data!!)
                    }
                    is Resource.Error -> {
                        _dashboardState.value = UiState.Error(result.message ?: "Terjadi kesalahan")
                    }
                    is Resource.Loading -> {
                        _dashboardState.value = UiState.Loading
                    }
                }
            }
        }
    }

    private fun loadMaterials() {
        viewModelScope.launch {
            getMaterialListUseCase().collectLatest { result ->
                when (result) {
                    is Resource.Success -> {
                        allMaterials = result.data ?: emptyList()
                        _priceState.value = UiState.Success(allMaterials)
                    }
                    is Resource.Error -> {
                        _priceState.value = UiState.Error(result.message ?: "Terjadi kesalahan")
                    }
                    is Resource.Loading -> {
                        _priceState.value = UiState.Loading
                    }
                }
            }
        }
    }

    fun searchMaterial(query: String) {
        val filtered = if (query.isBlank()) {
            allMaterials
        } else {
            allMaterials.filter {
                it.material.name.contains(query, ignoreCase = true)
            }
        }
        _priceState.value = UiState.Success(filtered)
    }

    fun updatePrice(materialId: String, newPrice: Long) {
        viewModelScope.launch {
            updateMaterialPriceUseCase(materialId, newPrice)
        }
    }

    fun deleteMaterial(material: MaterialPriceEntity) {
        viewModelScope.launch {
            val isUsed = transactionRepository.isMaterialUsedInTransaction(material.id)
            if (isUsed) {
                // Soft delete by updating isActive to false
                val result = materialPriceRepository.updateMaterialPrice(material.copy(isActive = false), null)
                when (result) {
                    is Resource.Success -> _toastEvent.emit("Material \"${material.name}\" disembunyikan karena memiliki histori transaksi")
                    is Resource.Error -> _toastEvent.emit(result.message ?: "Gagal menyembunyikan material")
                    else -> {}
                }
            } else {
                // Hard delete if not used
                val result = materialPriceRepository.deleteMaterialPrice(material)
                when (result) {
                    is Resource.Success -> _toastEvent.emit("Material \"${material.name}\" berhasil dihapus")
                    is Resource.Error -> _toastEvent.emit(result.message ?: "Gagal menghapus material")
                    else -> {}
                }
            }
        }
    }
}
