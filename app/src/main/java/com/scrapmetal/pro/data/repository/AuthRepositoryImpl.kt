package com.scrapmetal.pro.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.scrapmetal.pro.domain.model.User
import com.scrapmetal.pro.domain.model.UserRole
import com.scrapmetal.pro.domain.repository.AuthRepository
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : AuthRepository {

    companion object {
        private const val COLLECTION_USERS = "users"
    }

    override fun getCurrentUser(): Flow<User?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val fbUser = auth.currentUser
            if (fbUser == null) {
                trySend(null)
            } else {
                // Fetch user detail dari Firestore
                firestore.collection(COLLECTION_USERS)
                    .document(fbUser.uid)
                    .get()
                    .addOnSuccessListener { doc ->
                        val user = doc.toObject(User::class.java)
                        trySend(user)
                    }
                    .addOnFailureListener {
                        // Fallback ke minimal user
                        trySend(User(
                            uid = fbUser.uid,
                            name = fbUser.displayName ?: "",
                            email = fbUser.email ?: "",
                            role = UserRole.OPERATOR
                        ))
                    }
            }
        }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    override suspend fun login(email: String, password: String): Resource<User> = withContext(Dispatchers.IO) {
        try {
            val result = firebaseAuth.signInWithEmailAndPassword(email.trim(), password).await()
            val fbUser = result.user ?: return@withContext Resource.Error("Login gagal")

            val user = try {
                kotlinx.coroutines.withTimeoutOrNull(4000L) {
                    val doc = firestore.collection(COLLECTION_USERS).document(fbUser.uid).get().await()
                    doc.toObject(User::class.java)
                }
            } catch (e: Exception) {
                null
            } ?: User(
                uid = fbUser.uid,
                name = fbUser.displayName ?: "Pengguna",
                email = fbUser.email ?: email,
                role = UserRole.OPERATOR
            )

            Resource.Success(user)
        } catch (e: Exception) {
            Resource.Error(parseFirebaseError(e.message))
        }
    }

    override suspend fun register(
        name: String,
        email: String,
        password: String,
        phone: String
    ): Resource<User> = withContext(Dispatchers.IO) {
        try {
            val trimmedEmail = email.trim()
            val trimmedName = name.trim()
            val result = firebaseAuth.createUserWithEmailAndPassword(trimmedEmail, password).await()
            val fbUser = result.user ?: return@withContext Resource.Error("Registrasi gagal")

            val user = User(
                uid = fbUser.uid,
                name = trimmedName,
                email = trimmedEmail,
                phone = phone.trim(),
                role = UserRole.OPERATOR
            )

            // Update Firebase Auth display name
            try {
                val profileUpdates = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                    .setDisplayName(trimmedName)
                    .build()
                fbUser.updateProfile(profileUpdates).await()
            } catch (e: Exception) {
                // Ignore profile update error
            }

            // Simpan ke Firestore dengan batas timeout agar tidak menggantung jika koneksi lambat
            try {
                kotlinx.coroutines.withTimeoutOrNull(4000L) {
                    firestore.collection(COLLECTION_USERS).document(fbUser.uid).set(user).await()
                }
            } catch (e: Exception) {
                firestore.collection(COLLECTION_USERS).document(fbUser.uid).set(user)
            }

            Resource.Success(user)
        } catch (e: Exception) {
            Resource.Error(parseFirebaseError(e.message))
        }
    }

    override suspend fun logout(): Resource<Unit> {
        return try {
            firebaseAuth.signOut()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal logout")
        }
    }

    override suspend fun sendPasswordResetEmail(email: String): Resource<Unit> {
        return try {
            firebaseAuth.sendPasswordResetEmail(email).await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(parseFirebaseError(e.message))
        }
    }

    override suspend fun updateProfile(user: User): Resource<User> {
        return try {
            firestore.collection(COLLECTION_USERS).document(user.uid).set(user).await()
            Resource.Success(user)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal update profil")
        }
    }

    override fun isLoggedIn(): Boolean = firebaseAuth.currentUser != null

    override suspend fun refreshToken(): Resource<String> {
        return try {
            val token = firebaseAuth.currentUser?.getIdToken(true)?.await()?.token
                ?: return Resource.Error("Sesi tidak valid")
            Resource.Success(token)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal refresh token")
        }
    }

    override suspend fun verifyPin(pin: String): Boolean {
        // TODO: Implement actual PIN verification logic (e.g., check local DB or SharedPreferences)
        return true
    }

    private fun parseFirebaseError(message: String?): String {
        if (message == null) return "Terjadi kesalahan"
        val lower = message.lowercase()
        return when {
            lower.contains("credential") || lower.contains("wrong_password") || lower.contains("invalid_login_credentials") -> 
                "Email atau password salah. Silakan periksa kembali."
            lower.contains("invalid_email") || lower.contains("badly formatted") -> 
                "Format email tidak valid"
            lower.contains("user_not_found") || lower.contains("no user record") -> 
                "Akun tidak ditemukan. Silakan daftar terlebih dahulu."
            lower.contains("email_already_in_use") || lower.contains("already exists") -> 
                "Email sudah digunakan oleh akun lain."
            lower.contains("weak_password") || lower.contains("at least 6 characters") -> 
                "Password terlalu lemah (minimal 6 karakter)"
            lower.contains("network") || lower.contains("timeout") -> 
                "Tidak ada koneksi internet. Silakan periksa jaringan Anda."
            lower.contains("too_many_requests") || lower.contains("blocked") -> 
                "Terlalu banyak percobaan gagal. Silakan coba beberapa saat lagi."
            else -> message
        }
    }
}
