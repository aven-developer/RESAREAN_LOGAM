package com.scrapmetal.pro.utils

/**
 * Sealed class untuk membungkus hasil operasi (Loading, Success, Error)
 * Digunakan di semua layer untuk state management yang konsisten
 */
sealed class Resource<out T> {

    data class Success<T>(val data: T) : Resource<T>()

    data class Error(
        val message: String,
        val code: Int? = null
    ) : Resource<Nothing>()

    data object Loading : Resource<Nothing>()

    // Helper functions
    val isSuccess: Boolean get() = this is Success
    val isError: Boolean get() = this is Error
    val isLoading: Boolean get() = this is Loading

    fun getOrNull(): T? = (this as? Success)?.data

    fun getErrorMessage(): String? = (this as? Error)?.message

    inline fun onSuccess(action: (T) -> Unit): Resource<T> {
        if (this is Success) action(data)
        return this
    }

    inline fun onError(action: (String, Int?) -> Unit): Resource<T> {
        if (this is Error) action(message, code)
        return this
    }

    inline fun onLoading(action: () -> Unit): Resource<T> {
        if (this is Loading) action()
        return this
    }

    inline fun <R> map(transform: (T) -> R): Resource<R> {
        return when (this) {
            is Success -> Success(transform(data))
            is Error -> this
            is Loading -> this
        }
    }
}
