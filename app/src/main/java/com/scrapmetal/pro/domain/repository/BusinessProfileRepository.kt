package com.scrapmetal.pro.domain.repository

import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow

data class BusinessProfile(
    val businessName: String = "RESAREAN LOGAM",
    val ownerName: String = "Juragan",
    val whatsappNumber: String = "",
    val photoPath: String = ""
)

interface BusinessProfileRepository {
    fun getBusinessProfile(): Flow<Resource<BusinessProfile>>
    suspend fun updateBusinessProfile(profile: BusinessProfile): Resource<Unit>
}
