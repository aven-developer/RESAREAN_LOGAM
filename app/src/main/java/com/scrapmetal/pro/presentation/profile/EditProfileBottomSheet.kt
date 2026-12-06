package com.scrapmetal.pro.presentation.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.scrapmetal.pro.R
import com.scrapmetal.pro.databinding.BottomSheetEditProfileBinding
import com.scrapmetal.pro.domain.repository.BusinessProfile
import com.scrapmetal.pro.domain.repository.BusinessProfileRepository
import com.scrapmetal.pro.utils.Resource
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class EditProfileBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetEditProfileBinding? = null
    private val binding get() = _binding!!

    @Inject
    lateinit var repository: BusinessProfileRepository

    // Callback saat profil berhasil disimpan
    var onProfileSaved: (() -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetEditProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Load data profil saat ini
        loadCurrentProfile()

        binding.btnSave.setOnClickListener {
            saveProfile()
        }
    }

    private fun loadCurrentProfile() {
        lifecycleScope.launch {
            try {
                // Ambil data pertama yang berhasil dari flow (skip Loading)
                val result = repository.getBusinessProfile().first { it is Resource.Success || it is Resource.Error }
                if (result is Resource.Success) {
                    val profile = result.data
                    binding.etBusinessName.setText(profile.businessName)
                    binding.etOwnerName.setText(profile.ownerName)
                    binding.etWhatsapp.setText(profile.whatsappNumber)
                }
            } catch (e: Exception) {
                // Fallback - biarkan field kosong
            }
        }
    }

    private fun saveProfile() {
        val businessName = binding.etBusinessName.text.toString().trim()
        val ownerName = binding.etOwnerName.text.toString().trim()
        val whatsapp = binding.etWhatsapp.text.toString().trim()

        // Validasi
        if (businessName.isEmpty()) {
            binding.etBusinessName.error = getString(R.string.error_empty_field)
            binding.etBusinessName.requestFocus()
            return
        }
        if (ownerName.isEmpty()) {
            binding.etOwnerName.error = getString(R.string.error_empty_field)
            binding.etOwnerName.requestFocus()
            return
        }

        // Disable tombol saat menyimpan
        binding.btnSave.isEnabled = false
        binding.btnSave.text = "Menyimpan..."

        lifecycleScope.launch {
            try {
                val profile = BusinessProfile(businessName, ownerName, whatsapp)
                val result = repository.updateBusinessProfile(profile)

                if (result is Resource.Success) {
                    Toast.makeText(requireContext(), "Profil berhasil disimpan!", Toast.LENGTH_SHORT).show()
                    onProfileSaved?.invoke()
                    dismiss()
                } else if (result is Resource.Error) {
                    // Tetap simpan lokal meskipun Firestore gagal
                    Toast.makeText(requireContext(), "Disimpan lokal (offline)", Toast.LENGTH_SHORT).show()
                    onProfileSaved?.invoke()
                    dismiss()
                }
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Gagal menyimpan: ${e.message}", Toast.LENGTH_SHORT).show()
                binding.btnSave.isEnabled = true
                binding.btnSave.text = getString(R.string.btn_save)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
