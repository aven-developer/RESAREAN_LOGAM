package com.scrapmetal.pro.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrapmetal.pro.domain.model.User
import com.scrapmetal.pro.domain.usecase.auth.RegisterUseCase
import com.scrapmetal.pro.utils.Resource
import com.scrapmetal.pro.utils.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val registerUseCase: RegisterUseCase
) : ViewModel() {

    private val _registerState = MutableStateFlow<UiState<User>>(UiState.Idle)
    val registerState: StateFlow<UiState<User>> = _registerState.asStateFlow()

    fun register(name: String, email: String, password: String, phone: String) {
        viewModelScope.launch {
            _registerState.value = UiState.Loading
            when (val result = registerUseCase(name, email, password, phone)) {
                is Resource.Success -> {
                    _registerState.value = UiState.Success(result.data)
                }
                is Resource.Error -> {
                    _registerState.value = UiState.Error(result.message)
                }
                else -> Unit
            }
        }
    }
    
    fun resetState() {
        _registerState.value = UiState.Idle
    }
}
