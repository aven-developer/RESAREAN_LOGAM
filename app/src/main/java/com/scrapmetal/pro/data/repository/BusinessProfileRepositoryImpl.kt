package com.scrapmetal.pro.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.scrapmetal.pro.data.local.preferences.DataStorePreferences
import com.scrapmetal.pro.domain.repository.BusinessProfile
import com.scrapmetal.pro.domain.repository.BusinessProfileRepository
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class BusinessProfileRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val prefs: DataStorePreferences
) : BusinessProfileRepository {

    // Scope untuk operasi background (Firestore sync)
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun getBusinessProfile(): Flow<Resource<BusinessProfile>> = flow {
        emit(Resource.Loading)
        try {
            val user = auth.currentUser
            if (user != null) {
                try {
                    val doc = firestore.collection("users").document(user.uid).get().await()
                    if (doc.exists()) {
                        val businessName = doc.getString("businessName") ?: "RESAREAN LOGAM"
                        val ownerName = doc.getString("ownerName") ?: "Juragan"
                        val whatsapp = doc.getString("whatsappNumber") ?: ""

                        val profile = BusinessProfile(businessName, ownerName, whatsapp,
                            photoPath = prefs.getPhotoPath())

                        prefs.saveBusinessProfile(businessName, ownerName, whatsapp)
                        emit(Resource.Success(profile))
                        return@flow
                    }
                } catch (_: Exception) {
                    // Firestore gagal, fallback ke lokal
                }
            }
            // Fallback ke lokal
            emit(Resource.Success(prefs.getBusinessProfileSync()))
        } catch (e: Exception) {
            emit(Resource.Success(prefs.getBusinessProfileSync()))
        }
    }

    override suspend fun updateBusinessProfile(profile: BusinessProfile): Resource<Unit> {
        // 1. SIMPAN LOKAL DULU (instan, real-time)
        prefs.saveBusinessProfile(profile.businessName, profile.ownerName, profile.whatsappNumber)

        // 2. Sync ke Firestore di BACKGROUND (tidak blocking UI)
        val user = auth.currentUser
        if (user != null) {
            backgroundScope.launch {
                try {
                    val data = mapOf(
                        "businessName" to profile.businessName,
                        "ownerName" to profile.ownerName,
                        "whatsappNumber" to profile.whatsappNumber
                    )
                    firestore.collection("users").document(user.uid).update(data).await()
                } catch (_: Exception) {
                    // Firestore gagal tapi data sudah tersimpan lokal
                }
            }
        }

        return Resource.Success(Unit)
    }
}
