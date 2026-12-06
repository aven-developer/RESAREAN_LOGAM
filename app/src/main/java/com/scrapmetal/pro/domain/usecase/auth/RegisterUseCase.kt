package com.scrapmetal.pro.domain.usecase.auth

import com.scrapmetal.pro.domain.model.User
import com.scrapmetal.pro.domain.repository.AuthRepository
import com.scrapmetal.pro.utils.Resource
import javax.inject.Inject

class RegisterUseCase @Inject constructor(
    private val repository: AuthRepository
) {
    suspend operator fun invoke(name: String, email: String, password: String, phone: String): Resource<User> {
        if (name.isBlank() || email.isBlank() || password.isBlank() || phone.isBlank()) {
            return Resource.Error("Semua field harus diisi")
        }
        if (password.length < 6) {
            return Resource.Error("Password minimal 6 karakter")
        }
        return repository.register(name, email, password, phone)
    }
}
