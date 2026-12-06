package com.scrapmetal.pro.presentation.price

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrapmetal.pro.data.local.entity.PriceHistoryEntity
import com.scrapmetal.pro.domain.usecase.material.GetPriceHistoryUseCase
import com.scrapmetal.pro.utils.Resource
import com.scrapmetal.pro.utils.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PriceHistoryData(
    val history: List<PriceHistoryEntity>,
    val highestPrice: Long,
    val lowestPrice: Long,
    val averagePrice: Long
)

@HiltViewModel
class PriceHistoryViewModel @Inject constructor(
    private val getPriceHistoryUseCase: GetPriceHistoryUseCase,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val materialId: String = savedStateHandle.get<String>("materialId") ?: ""

    private val _uiState = MutableStateFlow<UiState<PriceHistoryData>>(UiState.Loading)
    val uiState: StateFlow<UiState<PriceHistoryData>> = _uiState

    init {
        loadHistory()
    }

    private fun loadHistory() {
        if (materialId.isBlank()) return

        viewModelScope.launch {
            getPriceHistoryUseCase(materialId, 30).collectLatest { result ->
                when (result) {
                    is Resource.Success -> {
                        val dataList = result.data ?: emptyList()
                        if (dataList.isEmpty()) {
                            _uiState.value = UiState.Success(
                                PriceHistoryData(emptyList(), 0, 0, 0)
                            )
                        } else {
                            val highest = dataList.maxOf { it.price }
                            val lowest = dataList.minOf { it.price }
                            val average = dataList.map { it.price }.average().toLong()
                            
                            _uiState.value = UiState.Success(
                                PriceHistoryData(dataList, highest, lowest, average)
                            )
                        }
                    }
                    is Resource.Error -> {
                        _uiState.value = UiState.Error(result.message ?: "Gagal memuat data")
                    }
                    is Resource.Loading -> {
                        _uiState.value = UiState.Loading
                    }
                }
            }
        }
    }
}
