package com.scrapmetal.pro.presentation.settings

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import coil.load
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.scrapmetal.pro.R
import com.scrapmetal.pro.databinding.FragmentAccountSettingsBinding
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class AccountSettingsFragment : Fragment() {

    private var _binding: FragmentAccountSettingsBinding? = null
    private val binding get() = _binding!!

    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    @Inject
    lateinit var firestore: FirebaseFirestore

    @Inject
    lateinit var firebaseStorage: FirebaseStorage

    private var progressDialog: AlertDialog? = null

    // Register image picker launcher
    private val selectImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            uploadProfilePicture(uri)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAccountSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.toolbar.setNavigationOnClickListener {
            findNavController().navigateUp()
        }

        loadUserData()
        setupMenuClicks()
    }

    private fun loadUserData() {
        val fbUser = firebaseAuth.currentUser ?: return

        // Set default values from Firebase Auth
        binding.tvEmail.text = maskEmail(fbUser.email ?: "m ••• gmail.com")
        binding.ivAvatar.load(fbUser.photoUrl ?: R.drawable.ic_profile) {
            placeholder(R.drawable.ic_profile)
            error(R.drawable.ic_profile)
        }

        // Realtime Firestore Sync
        firestore.collection("users").document(fbUser.uid)
            .addSnapshotListener { doc, error ->
                if (error != null || doc == null || !doc.exists()) return@addSnapshotListener

                val accountType = doc.getString("accountType") ?: "Mitra Premium"
                val username = doc.getString("username") ?: "marxisme"
                val phone = doc.getString("phone") ?: "62 ••• 1624"
                val email = doc.getString("email") ?: fbUser.email ?: "m ••• gmail.com"
                val avatarUrl = doc.getString("avatarUrl")
                val biFast = doc.getString("biFast") ?: "Atur"
                val feedSharing = doc.getString("feedSharing") ?: "Pasang"

                binding.tvAccountType.text = accountType
                binding.tvUsername.text = username
                binding.tvPhone.text = maskPhone(phone)
                binding.tvEmail.text = maskEmail(email)
                binding.tvBiFast.text = biFast
                binding.tvFeedSharing.text = feedSharing

                if (!avatarUrl.isNullOrEmpty()) {
                    binding.ivAvatar.load(avatarUrl) {
                        placeholder(R.drawable.ic_profile)
                        error(R.drawable.ic_profile)
                    }
                }
            }
    }

    private fun maskEmail(email: String): String {
        if (!email.contains("@")) return email
        val parts = email.split("@")
        val local = parts[0]
        val domain = parts[1]
        return if (local.length > 2) {
            "${local.first()} ••• ${local.last()}@$domain"
        } else {
            "$email"
        }
    }

    private fun maskPhone(phone: String): String {
        if (phone.length < 6) return phone
        val visible = phone.takeLast(4)
        val prefix = phone.take(2)
        return "$prefix ••• $visible"
    }

    private fun setupMenuClicks() {
        val fbUser = firebaseAuth.currentUser ?: return

        // 1. Tipe Akun Selector
        binding.menuAccountType.setOnClickListener {
            val accountTypes = arrayOf("Mitra Basic", "Mitra Premium", "DANA Premium", "Besi Tua Pro")
            val currentType = binding.tvAccountType.text.toString()
            val checkedItem = accountTypes.indexOf(currentType).coerceAtLeast(0)

            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Pilih Tipe Akun")
                .setSingleChoiceItems(accountTypes, checkedItem) { dialog, which ->
                    val selectedType = accountTypes[which]
                    firestore.collection("users").document(fbUser.uid)
                        .update("accountType", selectedType)
                        .addOnSuccessListener {
                            binding.tvAccountType.text = selectedType
                            Toast.makeText(requireContext(), "Tipe akun diubah menjadi $selectedType", Toast.LENGTH_SHORT).show()
                        }
                    dialog.dismiss()
                }
                .setNegativeButton("Batal", null)
                .show()
        }

        // 2. Ganti Gambar Profil Picker
        binding.menuEditPhoto.setOnClickListener {
            selectImageLauncher.launch("image/*")
        }

        // 3. Edit Username
        binding.menuEditUsername.setOnClickListener {
            val currentUsername = binding.tvUsername.text.toString()
            showEditDialog("Username", currentUsername) { value ->
                firestore.collection("users").document(fbUser.uid)
                    .update("username", value)
                    .addOnSuccessListener {
                        binding.tvUsername.text = value
                        Toast.makeText(requireContext(), "Username berhasil diperbarui!", Toast.LENGTH_SHORT).show()
                    }
            }
        }

        // 4. Ubah Nomor Ponsel
        binding.menuEditPhone.setOnClickListener {
            showEditDialog("Nomor Ponsel Baru", "") { value ->
                firestore.collection("users").document(fbUser.uid)
                    .update("phone", value)
                    .addOnSuccessListener {
                        binding.tvPhone.text = maskPhone(value)
                        Toast.makeText(requireContext(), "Nomor ponsel berhasil diperbarui!", Toast.LENGTH_SHORT).show()
                    }
            }
        }

        // 5. Alamat Email (Fully functional with Firebase Auth update)
        binding.menuEditEmail.setOnClickListener {
            showEditDialog("Alamat Email Baru", "") { value ->
                showLoading("Memperbarui email...")
                fbUser.updateEmail(value)
                    .addOnSuccessListener {
                        firestore.collection("users").document(fbUser.uid)
                            .update("email", value)
                        binding.tvEmail.text = maskEmail(value)
                        dismissLoading()
                        Toast.makeText(requireContext(), "Email berhasil diperbarui!", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener { e ->
                        dismissLoading()
                        MaterialAlertDialogBuilder(requireContext())
                            .setTitle("Keamanan Akun")
                            .setMessage("Gagal memperbarui: ${e.localizedMessage}\n\nDemi keamanan akun, silakan keluar dahulu kemudian masuk kembali untuk mencoba memperbarui email.")
                            .setPositiveButton("OK", null)
                            .show()
                    }
            }
        }

        // 6. Akun BI-FAST
        binding.menuBiFast.setOnClickListener {
            showEditDialog("Akun BI-FAST (Bank / No. Rekening / Alias)", "") { value ->
                firestore.collection("users").document(fbUser.uid)
                    .update("biFast", value)
                    .addOnSuccessListener {
                        binding.tvBiFast.text = value
                        Toast.makeText(requireContext(), "BI-FAST berhasil diatur!", Toast.LENGTH_SHORT).show()
                    }
            }
        }

        // 7. Pembagian Feed
        binding.menuFeedSharing.setOnClickListener {
            val options = arrayOf("Pasang (Aktif)", "Nonaktif")
            val currentStatus = binding.tvFeedSharing.text.toString()
            val checkedItem = if (currentStatus == "Nonaktif") 1 else 0

            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Pembagian Feed")
                .setSingleChoiceItems(options, checkedItem) { dialog, which ->
                    val selectedStatus = if (which == 0) "Pasang" else "Nonaktif"
                    firestore.collection("users").document(fbUser.uid)
                        .update("feedSharing", selectedStatus)
                        .addOnSuccessListener {
                            binding.tvFeedSharing.text = selectedStatus
                            Toast.makeText(requireContext(), "Status feed sharing diubah", Toast.LENGTH_SHORT).show()
                        }
                    dialog.dismiss()
                }
                .setNegativeButton("Batal", null)
                .show()
        }
    }

    private fun uploadProfilePicture(fileUri: Uri) {
        val fbUser = firebaseAuth.currentUser ?: return
        showLoading("Mengunggah foto profil...")

        val storageRef = firebaseStorage.reference.child("avatars/${fbUser.uid}.jpg")
        storageRef.putFile(fileUri)
            .addOnSuccessListener {
                storageRef.downloadUrl.addOnSuccessListener { downloadUri ->
                    val profileUpdates = UserProfileChangeRequest.Builder()
                        .setPhotoUri(downloadUri)
                        .build()

                    fbUser.updateProfile(profileUpdates).addOnSuccessListener {
                        firestore.collection("users").document(fbUser.uid)
                            .update("avatarUrl", downloadUri.toString())
                            .addOnSuccessListener {
                                dismissLoading()
                                binding.ivAvatar.load(downloadUri)
                                Toast.makeText(requireContext(), "Foto profil berhasil diperbarui!", Toast.LENGTH_SHORT).show()
                            }
                    }
                }
            }
            .addOnFailureListener { e ->
                dismissLoading()
                Toast.makeText(requireContext(), "Gagal mengunggah foto: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
    }

    private fun showEditDialog(title: String, currentValue: String, onSave: (String) -> Unit) {
        val input = EditText(requireContext()).apply {
            setText(currentValue)
            setSelection(currentValue.length)
            setPadding(48, 32, 48, 32)
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Ubah $title")
            .setView(input)
            .setPositiveButton("Simpan") { _, _ ->
                val value = input.text.toString().trim()
                if (value.isNotEmpty()) {
                    onSave(value)
                } else {
                    Toast.makeText(requireContext(), "$title tidak boleh kosong!", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showLoading(message: String) {
        if (progressDialog == null) {
            progressDialog = AlertDialog.Builder(requireContext())
                .setCancelable(false)
                .create()
        }
        progressDialog?.setMessage(message)
        progressDialog?.show()
    }

    private fun dismissLoading() {
        progressDialog?.dismiss()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
