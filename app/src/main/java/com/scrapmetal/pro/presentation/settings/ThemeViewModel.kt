package com.scrapmetal.pro.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrapmetal.pro.domain.repository.ThemeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ThemeViewModel @Inject constructor(
    private val themeRepository: ThemeRepository
) : ViewModel() {

    private val _selectedColor = MutableStateFlow<Long?>(null)
    val selectedColor: StateFlow<Long?> = _selectedColor.asStateFlow()

    init {
        viewModelScope.launch {
            val pref = themeRepository.getThemePreference().first()
            _selectedColor.value = pref.seedColor
        }
    }

    fun onColorChanged(color: Long?) {
        _selectedColor.value = color
    }

    suspend fun saveColor() {
        themeRepository.saveThemeColor(_selectedColor.value)
    }
}
