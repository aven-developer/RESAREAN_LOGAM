package com.scrapmetal.pro.domain.usecase.auth

import com.scrapmetal.pro.domain.repository.AuthRepository
import com.scrapmetal.pro.utils.Resource
import javax.inject.Inject

class VerifyPinUseCase @Inject constructor(
    private val repository: AuthRepository
) {
    suspend operator fun invoke(pin: String): Resource<Boolean> {
        if (pin.length < 4) {
            return Resource.Error("PIN tidak valid")
        }
        // Asumsi repository punya method verifyPin atau kita cek current user profile
        return try {
            val isValid = repository.verifyPin(pin)
            Resource.Success(isValid)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal memverifikasi PIN")
        }
    }
}
