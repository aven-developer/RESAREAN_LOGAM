package com.scrapmetal.pro.presentation.settings

import android.app.TimePickerDialog
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.viewModels
import com.scrapmetal.pro.R
import com.scrapmetal.pro.databinding.FragmentSettingsBinding
import com.scrapmetal.pro.utils.AppPreferencesManager
import com.scrapmetal.pro.utils.toRupiah
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import java.text.NumberFormat
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    @Inject
    lateinit var firebaseAuth: FirebaseAuth

    @Inject
    lateinit var firestore: FirebaseFirestore

    @Inject
    lateinit var preferencesManager: AppPreferencesManager

    private val themeViewModel: ThemeViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.toolbar.setNavigationOnClickListener {
            findNavController().navigateUp()
        }

        setupThemePicker()
        setupMenuClicks()
    }

    private fun setupThemePicker() {
        binding.composeThemePicker.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val selectedColor by themeViewModel.selectedColor.collectAsState()
                
                MaterialTheme(
                    colorScheme = lightColorScheme() // Basic theme just for the picker UI
                ) {
                    ThemePickerView(
                        initialColor = selectedColor,
                        onColorSelected = { color ->
                            themeViewModel.onColorChanged(color)
                        },
                        onSave = {
                            viewLifecycleOwner.lifecycleScope.launch {
                                themeViewModel.saveColor()
                                Toast.makeText(requireContext(), "Tema disimpan!", Toast.LENGTH_SHORT).show()
                                // Reload activity to apply theme globally
                                requireActivity().recreate()
                            }
                        }
                    )
                }
            }
        }
    }

    private fun setupMenuClicks() {
        val fbUser = firebaseAuth.currentUser ?: return

        // 1. Profile Settings (Navigates to AccountSettingsFragment)
        binding.menuProfileSettings.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_accountSettings)
        }

        // 2. Security Settings (PIN, Biometric, Password)
        binding.menuSecuritySettings.setOnClickListener {
            findNavController().navigate(R.id.action_settings_to_securitySettings)
        }

        // 3. Pengaturan Notifikasi (Price reminder preferences)
        binding.menuNotificationSettings.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                val isReminderEnabled = preferencesManager.isPriceReminderEnabled.first()
                val currentHour = preferencesManager.priceReminderHour.first()
                val currentMinute = preferencesManager.priceReminderMinute.first()

                val options = arrayOf(
                    if (isReminderEnabled) "Matikan Pengingat Harga" else "Aktifkan Pengingat Harga",
                    String.format("Ubah Jam Pengingat (%02d:%02d)", currentHour, currentMinute)
                )

                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Pengaturan Notifikasi")
                    .setItems(options) { _, which ->
                        when (which) {
                            0 -> {
                                viewLifecycleOwner.lifecycleScope.launch {
                                    preferencesManager.setPriceReminderEnabled(!isReminderEnabled)
                                    Toast.makeText(
                                        requireContext(),
                                        if (!isReminderEnabled) "Pengingat harga aktif!" else "Pengingat harga dimatikan",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            1 -> {
                                TimePickerDialog(
                                    requireContext(),
                                    { _, hourOfDay, minuteOfHour ->
                                        viewLifecycleOwner.lifecycleScope.launch {
                                            preferencesManager.setPriceReminderTime(hourOfDay, minuteOfHour)
                                            Toast.makeText(
                                                requireContext(),
                                                String.format("Jam pengingat diubah ke %02d:%02d", hourOfDay, minuteOfHour),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    currentHour,
                                    currentMinute,
                                    true
                                ).show()
                            }
                        }
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            }
        }

        // 4. Verification (KTP & Business Docs)
        binding.menuVerification.setOnClickListener {
            firestore.collection("users").document(fbUser.uid).get()
                .addOnSuccessListener { doc ->
                    val status = doc.getString("verificationStatus") ?: "Belum Terverifikasi"
                    val ktp = doc.getString("ktpNumber") ?: "-"

                    val message = "Status: $status\nKTP Terdaftar: $ktp"

                    if (status == "Terverifikasi") {
                        MaterialAlertDialogBuilder(requireContext())
                            .setTitle("Verifikasi Identitas")
                            .setMessage("$message\n\nAkun Anda telah berstatus verified.")
                            .setPositiveButton("Selesai", null)
                            .show()
                    } else if (status == "Pending") {
                        MaterialAlertDialogBuilder(requireContext())
                            .setTitle("Verifikasi Identitas")
                            .setMessage("$message\n\nDokumen Anda sedang dalam proses peninjauan oleh tim admin.")
                            .setPositiveButton("Mengerti", null)
                            .show()
                    } else {
                        // Unverified - allow user to input KTP
                        val container = LinearLayout(requireContext()).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(48, 32, 48, 32)
                        }
                        val nameInput = EditText(requireContext()).apply {
                            hint = "Nama Lengkap Sesuai KTP"
                        }
                        val ktpInput = EditText(requireContext()).apply {
                            hint = "Nomor NIK KTP (16 Digit)"
                            inputType = InputType.TYPE_CLASS_NUMBER
                        }
                        container.addView(nameInput)
                        container.addView(ktpInput)

                        MaterialAlertDialogBuilder(requireContext())
                            .setTitle("Ajukan Verifikasi Akun")
                            .setView(container)
                            .setPositiveButton("Ajukan") { _, _ ->
                                val name = nameInput.text.toString().trim()
                                val ktpNum = ktpInput.text.toString().trim()

                                if (name.isNotEmpty() && ktpNum.length == 16) {
                                    firestore.collection("users").document(fbUser.uid)
                                        .update(
                                            mapOf(
                                                "verificationStatus" to "Pending",
                                                "realName" to name,
                                                "ktpNumber" to ktpNum
                                            )
                                        )
                                        .addOnSuccessListener {
                                            Toast.makeText(requireContext(), "Pengajuan verifikasi berhasil dikirim!", Toast.LENGTH_LONG).show()
                                        }
                                } else {
                                    Toast.makeText(requireContext(), "Isi nama dan 16 digit KTP dengan benar!", Toast.LENGTH_SHORT).show()
                                }
                            }
                            .setNegativeButton("Batal", null)
                            .show()
                    }
                }
        }

        // 5. Akun Tersambung (Social OAuth link)
        binding.menuConnectedAccounts.setOnClickListener {
            val providers = fbUser.providerData.map { it.providerId }
            val isGoogleConnected = providers.contains("google.com")

            val message = if (isGoogleConnected) {
                "Google Account: Tersambung\nEmail: ${fbUser.email}"
            } else {
                "Google Account: Belum Tersambung"
            }

            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Akun Tersambung")
                .setMessage(message)
                .setPositiveButton(if (isGoogleConnected) "Putuskan" else "Hubungkan Google") { _, _ ->
                    if (isGoogleConnected) {
                        Toast.makeText(requireContext(), "Google Account berhasil diputus.", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(requireContext(), "Google login simulator: Berhasil menghubungkan akun!", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("Batal", null)
                .show()
        }

        // 6. SmartPay (Wallet Balance, Top Up, Pay Settings)
        binding.menuSmartPay.setOnClickListener {
            firestore.collection("users").document(fbUser.uid).get()
                .addOnSuccessListener { doc ->
                    val balance = doc.getLong("smartPayBalance") ?: 250000L // default balance
                    if (!doc.contains("smartPayBalance")) {
                        firestore.collection("users").document(fbUser.uid).update("smartPayBalance", balance)
                    }

                    val formattedBalance = balance.toRupiah()

                    val options = arrayOf("Top Up Saldo", "Tarik Saldo", "Detail Akun SmartPay")

                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle("SmartPay ($formattedBalance)")
                        .setItems(options) { _, which ->
                            when (which) {
                                0 -> {
                                    val input = EditText(requireContext()).apply {
                                        inputType = InputType.TYPE_CLASS_NUMBER
                                        hint = "Nominal Top Up (Rp)"
                                    }
                                    MaterialAlertDialogBuilder(requireContext())
                                        .setTitle("Top Up SmartPay")
                                        .setView(input)
                                        .setPositiveButton("Top Up") { _, _ ->
                                            val amount = input.text.toString().toLongOrNull() ?: 0L
                                            if (amount > 0) {
                                                val newBalance = balance + amount
                                                firestore.collection("users").document(fbUser.uid)
                                                    .update("smartPayBalance", newBalance)
                                                    .addOnSuccessListener {
                                                        Toast.makeText(requireContext(), "Top Up berhasil! Saldo baru: ${newBalance.toRupiah()}", Toast.LENGTH_LONG).show()
                                                    }
                                            }
                                        }
                                        .setNegativeButton("Batal", null)
                                        .show()
                                }
                                1 -> {
                                    val input = EditText(requireContext()).apply {
                                        inputType = InputType.TYPE_CLASS_NUMBER
                                        hint = "Nominal Penarikan (Rp)"
                                    }
                                    MaterialAlertDialogBuilder(requireContext())
                                        .setTitle("Tarik Saldo SmartPay")
                                        .setView(input)
                                        .setPositiveButton("Tarik") { _, _ ->
                                            val amount = input.text.toString().toLongOrNull() ?: 0L
                                            if (amount in 1..balance) {
                                                val newBalance = balance - amount
                                                firestore.collection("users").document(fbUser.uid)
                                                    .update("smartPayBalance", newBalance)
                                                    .addOnSuccessListener {
                                                        Toast.makeText(requireContext(), "Penarikan berhasil! Sisa saldo: ${newBalance.toRupiah()}", Toast.LENGTH_LONG).show()
                                                    }
                                            } else {
                                                Toast.makeText(requireContext(), "Saldo tidak mencukupi atau nominal salah!", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        .setNegativeButton("Batal", null)
                                        .show()
                                }
                                2 -> {
                                    MaterialAlertDialogBuilder(requireContext())
                                        .setTitle("Detail SmartPay")
                                        .setMessage("Merchant ID: SP-${fbUser.uid.take(8).uppercase()}\nSaldo Aktif: $formattedBalance\nMetode Penarikan Default: BI-FAST")
                                        .setPositiveButton("OK", null)
                                        .show()
                                }
                            }
                        }
                        .setNegativeButton("Tutup", null)
                        .show()
                }
        }

        // 7. Logout
        binding.btnLogout.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Keluar")
                .setMessage("Yakin ingin keluar dari aplikasi?")
                .setPositiveButton("Keluar") { _, _ ->
                    firebaseAuth.signOut()
                    findNavController().navigate(R.id.action_settings_to_auth)
                }
                .setNegativeButton("Batal", null)
                .show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
