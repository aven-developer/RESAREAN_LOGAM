package com.scrapmetal.pro.presentation.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.scrapmetal.pro.data.local.preferences.DataStorePreferences
import com.scrapmetal.pro.domain.repository.BusinessProfileRepository
import com.scrapmetal.pro.domain.repository.ScrapItemRepository
import com.scrapmetal.pro.domain.repository.SupplierRepository
import com.scrapmetal.pro.domain.repository.TransactionRepository
import com.scrapmetal.pro.utils.AppPreferencesManager
import com.scrapmetal.pro.utils.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PrinterStatus { CONNECTED, DISCONNECTED }

data class ProfileUiState(
    val userName: String = "",
    val businessName: String = "",
    val whatsappNumber: String = "",
    val userRole: String = "Pemilik Usaha",
    val totalIncome: Long = 0,
    val totalTransactions: Int = 0,
    val totalSuppliers: Int = 0,
    val inventoryCount: Int = 0,
    val isNotificationEnabled: Boolean = true,
    val printerStatus: PrinterStatus = PrinterStatus.DISCONNECTED,
    val lastBackupDate: String = "",
    val appVersion: String = "v1.0.0",
    val photoPath: String = "",
    val isDarkMode: Boolean = false
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val businessProfileRepository: BusinessProfileRepository,
    private val transactionRepository: TransactionRepository,
    private val supplierRepository: SupplierRepository,
    private val scrapItemRepository: ScrapItemRepository,
    private val prefs: DataStorePreferences,
    private val appPrefs: AppPreferencesManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        loadProfileData()
        observeDataStore()
        loadPhotoPath()
    }

    fun loadProfileData() {
        viewModelScope.launch {
            businessProfileRepository.getBusinessProfile().collectLatest { res ->
                if (res is Resource.Success) {
                    _uiState.update { 
                        it.copy(
                            businessName = res.data?.businessName ?: "RESAREAN LOGAM",
                            userName = res.data?.ownerName ?: "Juragan",
                            whatsappNumber = res.data?.whatsappNumber ?: "",
                            photoPath = res.data?.photoPath ?: ""
                        )
                    }
                }
            }
        }
        
        viewModelScope.launch {
            supplierRepository.getAllSuppliers().collectLatest { res ->
                if (res is Resource.Success) {
                    _uiState.update { it.copy(totalSuppliers = res.data?.size ?: 0) }
                }
            }
        }
        
        viewModelScope.launch {
            transactionRepository.getAllTransactions().collectLatest { res ->
                if (res is Resource.Success) {
                    val list = res.data ?: emptyList()
                    val totalIncome = list.sumOf { it.transaction.totalPrice }
                    _uiState.update { 
                        it.copy(
                            totalTransactions = list.size,
                            totalIncome = totalIncome
                        ) 
                    }
                }
            }
        }
        
        viewModelScope.launch {
            scrapItemRepository.getAllItems("warehouse_main_01").collectLatest { res ->
                if (res is Resource.Success) {
                    _uiState.update { it.copy(inventoryCount = res.data?.size ?: 0) }
                }
            }
        }
    }

    private fun observeDataStore() {
        viewModelScope.launch {
            prefs.notificationEnabledFlow.collectLatest { enabled ->
                _uiState.update { it.copy(isNotificationEnabled = enabled) }
            }
        }
        viewModelScope.launch {
            appPrefs.isDarkMode.collectLatest { isDark ->
                _uiState.update { it.copy(isDarkMode = isDark) }
            }
        }
    }

    private fun loadPhotoPath() {
        viewModelScope.launch {
            val path = prefs.getPhotoPath()
            if (path.isNotEmpty()) {
                _uiState.update { it.copy(photoPath = path) }
            }
        }
    }

    fun savePhotoPath(path: String) {
        viewModelScope.launch {
            prefs.savePhotoPath(path)
            _uiState.update { it.copy(photoPath = path) }
        }
    }

    fun toggleNotification(enabled: Boolean) {
        viewModelScope.launch {
            prefs.saveNotificationEnabled(enabled)
            if (enabled) scheduleReminder() else cancelReminder()
            _uiState.update { it.copy(isNotificationEnabled = enabled) }
        }
    }

    fun toggleDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            appPrefs.setDarkMode(enabled)
        }
    }
    
    private fun scheduleReminder() {
        // TODO: Implement WorkManager scheduling
    }
    
    private fun cancelReminder() {
        // TODO: Cancel WorkManager scheduling
    }

    fun reloadProfile() {
        loadProfileData()
    }

    fun logout() {
        viewModelScope.launch {
            FirebaseAuth.getInstance().signOut()
        }
    }
}
