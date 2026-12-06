package com.scrapmetal.pro.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrapmetal.pro.core.worker.SyncManager
import com.scrapmetal.pro.domain.model.User
import com.scrapmetal.pro.domain.usecase.auth.LoginUseCase
import com.scrapmetal.pro.domain.repository.AuthRepository
import com.scrapmetal.pro.utils.Resource
import com.scrapmetal.pro.utils.SingleLiveEvent
import com.scrapmetal.pro.utils.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
    private val authRepository: AuthRepository,
    private val syncManager: SyncManager
) : ViewModel() {

    // ---- State ----
    private val _loginState = MutableStateFlow<UiState<User>>(UiState.Idle)
    val loginState: StateFlow<UiState<User>> = _loginState.asStateFlow()

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    // ---- Events ----
    val navigationEvent = SingleLiveEvent<AuthNavEvent>()

    init {
        observeAuthState()
    }

    private fun observeAuthState() {
        authRepository.getCurrentUser()
            .onEach { user ->
                _currentUser.value = user
                if (user != null) {
                    syncManager.startRealtimeSync()
                    syncManager.triggerImmediateSync()
                    navigationEvent.value = AuthNavEvent.NavigateToMain
                }
            }
            .launchIn(viewModelScope)
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _loginState.value = UiState.Loading
            when (val result = loginUseCase(email, password)) {
                is Resource.Success -> {
                    _loginState.value = UiState.Success(result.data)
                    syncManager.startRealtimeSync()
                    syncManager.triggerImmediateSync()
                    navigationEvent.value = AuthNavEvent.NavigateToMain
                }
                is Resource.Error -> {
                    _loginState.value = UiState.Error(result.message)
                }
                else -> Unit
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            navigationEvent.value = AuthNavEvent.NavigateToLogin
        }
    }

    fun isLoggedIn(): Boolean = authRepository.isLoggedIn()

    sealed class AuthNavEvent {
        data object NavigateToMain : AuthNavEvent()
        data object NavigateToLogin : AuthNavEvent()
    }
}
