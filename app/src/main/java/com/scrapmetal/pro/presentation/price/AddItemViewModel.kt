package com.scrapmetal.pro.presentation.price

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrapmetal.pro.data.local.entity.MaterialPriceEntity
import com.scrapmetal.pro.domain.repository.MaterialPriceRepository
import com.scrapmetal.pro.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class SaveEvent {
    object Success : SaveEvent()
    data class Error(val message: String) : SaveEvent()
}

@HiltViewModel
class AddItemViewModel @Inject constructor(
    private val materialPriceRepository: MaterialPriceRepository
) : ViewModel() {

    private val _existingMaterial = MutableStateFlow<MaterialPriceEntity?>(null)
    val existingMaterial: StateFlow<MaterialPriceEntity?> = _existingMaterial

    // SharedFlow: delivers each event exactly once, no replay
    private val _saveEvent = MutableSharedFlow<SaveEvent>()
    val saveEvent: SharedFlow<SaveEvent> = _saveEvent

    fun loadMaterial(materialId: String) {
        viewModelScope.launch {
            val result = materialPriceRepository.getAllMaterialsWithHistory().firstOrNull()
            if (result is Resource.Success) {
                val found = result.data?.find { it.material.id == materialId }?.material
                _existingMaterial.value = found
            }
        }
    }

    fun saveMaterial(materialId: String?, name: String, unit: String, price: Long) {
        viewModelScope.launch {
            val result = if (materialId != null) {
                val existing = _existingMaterial.value
                if (existing != null) {
                    val updated = existing.copy(
                        name = name,
                        unit = unit,
                        currentPrice = price,
                        updatedAt = System.currentTimeMillis()
                    )
                    materialPriceRepository.updateMaterialPrice(updated, price)
                } else {
                    Resource.Error("Material tidak ditemukan")
                }
            } else {
                val newMaterial = MaterialPriceEntity(
                    name = name,
                    unit = unit,
                    currentPrice = price,
                    updatedAt = System.currentTimeMillis()
                )
                materialPriceRepository.insertMaterialPrice(newMaterial)
            }

            when (result) {
                is Resource.Success -> _saveEvent.emit(SaveEvent.Success)
                is Resource.Error -> _saveEvent.emit(SaveEvent.Error(result.message ?: "Gagal menyimpan material"))
                else -> _saveEvent.emit(SaveEvent.Error("Terjadi kesalahan tidak diketahui"))
            }
        }
    }
}
