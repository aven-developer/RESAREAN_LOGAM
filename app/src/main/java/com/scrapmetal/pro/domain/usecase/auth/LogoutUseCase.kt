package com.scrapmetal.pro.domain.usecase.auth

import com.scrapmetal.pro.domain.repository.AuthRepository
import com.scrapmetal.pro.utils.Resource
import javax.inject.Inject

class LogoutUseCase @Inject constructor(
    private val repository: AuthRepository
) {
    suspend operator fun invoke(): Resource<Unit> {
        return repository.logout()
    }
}
