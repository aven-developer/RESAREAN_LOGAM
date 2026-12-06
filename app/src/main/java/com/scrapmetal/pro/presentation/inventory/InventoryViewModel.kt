package com.scrapmetal.pro.presentation.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrapmetal.pro.domain.model.ScrapItem
import com.scrapmetal.pro.domain.usecase.inventory.AddScrapItemUseCase
import com.scrapmetal.pro.domain.usecase.inventory.DeleteScrapItemUseCase
import com.scrapmetal.pro.domain.usecase.inventory.GetScrapItemsUseCase
import com.scrapmetal.pro.domain.usecase.inventory.UpdateScrapItemUseCase
import com.scrapmetal.pro.utils.Resource
import com.scrapmetal.pro.utils.SingleLiveEvent
import com.scrapmetal.pro.utils.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class InventoryViewModel @Inject constructor(
    private val getScrapItemsUseCase: GetScrapItemsUseCase,
    private val addScrapItemUseCase: AddScrapItemUseCase,
    private val updateScrapItemUseCase: UpdateScrapItemUseCase,
    private val deleteScrapItemUseCase: DeleteScrapItemUseCase
) : ViewModel() {

    // ---- Search query ----
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // ---- Warehouse ID (dari session/DataStore) ----
    private val _warehouseId = MutableStateFlow("")

    // ---- Items list state ----
    private val _itemsState = MutableStateFlow<UiState<List<ScrapItem>>>(UiState.Loading)
    val itemsState: StateFlow<UiState<List<ScrapItem>>> = _itemsState.asStateFlow()

    // ---- Selected item for edit/detail ----
    private val _selectedItem = MutableStateFlow<ScrapItem?>(null)
    val selectedItem: StateFlow<ScrapItem?> = _selectedItem.asStateFlow()

    // ---- Operation states ----
    private val _addState = MutableStateFlow<UiState<ScrapItem>>(UiState.Idle)
    val addState: StateFlow<UiState<ScrapItem>> = _addState.asStateFlow()

    private val _deleteState = MutableStateFlow<UiState<Unit>>(UiState.Idle)
    val deleteState: StateFlow<UiState<Unit>> = _deleteState.asStateFlow()

    // ---- Events ----
    val snackbarEvent = SingleLiveEvent<String>()

    // Total nilai inventori
    private val _totalInventoryValue = MutableStateFlow(0.0)
    val totalInventoryValue: StateFlow<Double> = _totalInventoryValue.asStateFlow()

    // Filtered items berdasarkan search
    val filteredItems: StateFlow<List<ScrapItem>> = combine(
        _itemsState,
        _searchQuery
    ) { state, query ->
        val items = (state as? UiState.Success)?.data ?: emptyList()
        if (query.isBlank()) items
        else items.filter {
            it.name.contains(query, ignoreCase = true) ||
            it.category.displayName.contains(query, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun initialize(warehouseId: String) {
        _warehouseId.value = warehouseId
        loadItems(warehouseId)
    }

    private fun loadItems(warehouseId: String) {
        getScrapItemsUseCase(warehouseId)
            .onEach { result ->
                _itemsState.value = when (result) {
                    is Resource.Loading -> UiState.Loading
                    is Resource.Success -> {
                        // Hitung total nilai inventori
                        _totalInventoryValue.value = result.data.sumOf { it.stockKg * it.pricePerKg }
                        UiState.Success(result.data)
                    }
                    is Resource.Error -> UiState.Error(result.message)
                }
            }
            .launchIn(viewModelScope)
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectItem(item: ScrapItem) {
        _selectedItem.value = item
    }

    fun addItem(item: ScrapItem) {
        viewModelScope.launch {
            _addState.value = UiState.Loading
            when (val result = addScrapItemUseCase(item)) {
                is Resource.Success -> {
                    _addState.value = UiState.Success(result.data)
                    snackbarEvent.value = "Item '${item.name}' berhasil ditambahkan"
                }
                is Resource.Error -> {
                    _addState.value = UiState.Error(result.message)
                    snackbarEvent.value = result.message
                }
                else -> Unit
            }
        }
    }

    fun updateItem(item: ScrapItem) {
        viewModelScope.launch {
            when (val result = updateScrapItemUseCase(item)) {
                is Resource.Success -> {
                    snackbarEvent.value = "Item berhasil diperbarui"
                }
                is Resource.Error -> {
                    snackbarEvent.value = result.message
                }
                else -> Unit
            }
        }
    }

    fun deleteItem(itemId: String) {
        viewModelScope.launch {
            _deleteState.value = UiState.Loading
            when (val result = deleteScrapItemUseCase(itemId)) {
                is Resource.Success -> {
                    _deleteState.value = UiState.Success(Unit)
                    snackbarEvent.value = "Item berhasil dihapus"
                }
                is Resource.Error -> {
                    _deleteState.value = UiState.Error(result.message)
                    snackbarEvent.value = result.message
                }
                else -> Unit
            }
        }
    }

    fun resetAddState() { _addState.value = UiState.Idle }
    fun resetDeleteState() { _deleteState.value = UiState.Idle }
}
