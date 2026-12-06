package com.scrapmetal.pro.domain.usecase.auth

import com.scrapmetal.pro.domain.repository.AuthRepository
import com.scrapmetal.pro.utils.Resource
import javax.inject.Inject

class LoginUseCase @Inject constructor(
    private val repository: AuthRepository
) {
    suspend operator fun invoke(email: String, password: String): Resource<com.scrapmetal.pro.domain.model.User> {
        if (email.isBlank() || password.isBlank()) {
            return Resource.Error("Email dan Password harus diisi")
        }
        
        return repository.login(email, password)
    }
}
