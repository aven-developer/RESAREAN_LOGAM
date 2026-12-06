package com.scrapmetal.pro.domain.model

/**
 * Domain Model: User / pengguna aplikasi
 */
data class User(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String? = null,
    val role: UserRole = UserRole.OPERATOR,
    val warehouseIds: List<String> = emptyList(),
    val profileImageUrl: String? = null,
    val isActive: Boolean = true
)

enum class UserRole(val displayName: String) {
    OWNER("Pemilik"),
    MANAGER("Manajer"),
    OPERATOR("Operator"),
    CASHIER("Kasir")
}
