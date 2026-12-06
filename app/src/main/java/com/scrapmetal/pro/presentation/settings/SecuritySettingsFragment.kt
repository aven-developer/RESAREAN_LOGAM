package com.scrapmetal.pro.presentation.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.scrapmetal.pro.R
import com.scrapmetal.pro.databinding.FragmentSecuritySettingsBinding
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SecuritySettingsFragment : Fragment() {

    private var _binding: FragmentSecuritySettingsBinding? = null
    private val binding get() = _binding!!

    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSecuritySettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.toolbar.setNavigationOnClickListener {
            findNavController().navigateUp()
        }

        setupMenuClicks()
    }

    private fun setupMenuClicks() {
        // Ganti Password
        binding.menuChangePin.setOnClickListener {
            val fbUser = firebaseAuth.currentUser
            if (fbUser == null) {
                Toast.makeText(requireContext(), "Silakan login terlebih dahulu", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val email = fbUser.email
            if (email.isNullOrEmpty()) {
                Toast.makeText(requireContext(), "Email tidak ditemukan", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            showChangePasswordDialog(email)
        }
    }

    private fun showChangePasswordDialog(email: String) {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_change_password, null)

        val tilCurrentPassword = dialogView.findViewById<TextInputLayout>(R.id.tilCurrentPassword)
        val etCurrentPassword = dialogView.findViewById<TextInputEditText>(R.id.etCurrentPassword)
        val tilNewPassword = dialogView.findViewById<TextInputLayout>(R.id.tilNewPassword)
        val etNewPassword = dialogView.findViewById<TextInputEditText>(R.id.etNewPassword)
        val tilConfirmPassword = dialogView.findViewById<TextInputLayout>(R.id.tilConfirmPassword)
        val etConfirmPassword = dialogView.findViewById<TextInputEditText>(R.id.etConfirmPassword)

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Ganti Password")
            .setView(dialogView)
            .setPositiveButton("Simpan", null) // null agar tidak auto-dismiss
            .setNegativeButton("Batal", null)
            .create()

        dialog.setOnShowListener {
            val positiveButton = dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE)
            positiveButton.setOnClickListener {
                val currentPassword = etCurrentPassword.text.toString()
                val newPassword = etNewPassword.text.toString()
                val confirmPassword = etConfirmPassword.text.toString()

                // Reset errors
                tilCurrentPassword.error = null
                tilNewPassword.error = null
                tilConfirmPassword.error = null

                // Validasi
                if (currentPassword.isBlank()) {
                    tilCurrentPassword.error = "Masukkan password saat ini"
                    return@setOnClickListener
                }
                if (newPassword.isBlank()) {
                    tilNewPassword.error = "Masukkan password baru"
                    return@setOnClickListener
                }
                if (newPassword.length < 6) {
                    tilNewPassword.error = "Password minimal 6 karakter"
                    return@setOnClickListener
                }
                if (confirmPassword != newPassword) {
                    tilConfirmPassword.error = "Password tidak sama"
                    return@setOnClickListener
                }

                // Disable tombol agar tidak double-click
                positiveButton.isEnabled = false
                positiveButton.text = "Menyimpan..."

                // Re-authenticate dulu, lalu update password
                val credential = EmailAuthProvider.getCredential(email, currentPassword)
                val user = firebaseAuth.currentUser!!

                user.reauthenticate(credential)
                    .addOnSuccessListener {
                        user.updatePassword(newPassword)
                            .addOnSuccessListener {
                                Toast.makeText(requireContext(), "Password berhasil diubah!", Toast.LENGTH_LONG).show()
                                dialog.dismiss()
                            }
                            .addOnFailureListener { e ->
                                positiveButton.isEnabled = true
                                positiveButton.text = "Simpan"
                                tilNewPassword.error = "Gagal mengubah password: ${e.localizedMessage}"
                            }
                    }
                    .addOnFailureListener {
                        positiveButton.isEnabled = true
                        positiveButton.text = "Simpan"
                        tilCurrentPassword.error = "Password saat ini salah"
                    }
            }
        }

        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
