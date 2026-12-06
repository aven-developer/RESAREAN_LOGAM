package com.scrapmetal.pro.presentation.auth

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.scrapmetal.pro.databinding.ActivityRegisterBinding
import com.scrapmetal.pro.utils.UiState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private val viewModel: RegisterViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupListeners()
        observeEvents()
    }

    private fun setupListeners() {
        binding.btnRegister.setOnClickListener {
            val name = binding.etName.text.toString()
            val phone = binding.etPhone.text.toString()
            val email = binding.etEmail.text.toString()
            val password = binding.etPassword.text.toString()

            var isValid = true
            if (name.isBlank()) { binding.etName.error = "Nama diperlukan"; isValid = false }
            if (phone.isBlank()) { binding.etPhone.error = "Nomor Telepon diperlukan"; isValid = false }
            if (email.isBlank()) { binding.etEmail.error = "Email diperlukan"; isValid = false }
            if (password.isBlank()) { binding.etPassword.error = "Password diperlukan"; isValid = false }
            else if (password.length < 6) { binding.etPassword.error = "Minimal 6 karakter"; isValid = false }

            if (isValid) {
                viewModel.register(name, email, password, phone)
            }
        }

        binding.btnLoginLink.setOnClickListener {
            finish()
        }
    }

    private fun observeEvents() {
        lifecycleScope.launch {
            viewModel.registerState.collect { state ->
                when (state) {
                    is UiState.Loading -> {
                        binding.progressBar.visibility = View.VISIBLE
                        binding.btnRegister.isEnabled = false
                        binding.btnRegister.text = "Mendaftarkan Akun..."
                    }
                    is UiState.Success -> {
                        binding.progressBar.visibility = View.GONE
                        binding.btnRegister.isEnabled = true
                        binding.btnRegister.text = "Daftar Sekarang"
                        Toast.makeText(this@RegisterActivity, "Registrasi berhasil!", Toast.LENGTH_SHORT).show()
                        
                        val intent = android.content.Intent(this@RegisterActivity, com.scrapmetal.pro.presentation.main.MainActivity::class.java).apply {
                            flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                        }
                        startActivity(intent)
                        finish()
                    }
                    is UiState.Error -> {
                        binding.progressBar.visibility = View.GONE
                        binding.btnRegister.isEnabled = true
                        binding.btnRegister.text = "Daftar Sekarang"
                        Toast.makeText(this@RegisterActivity, state.message, Toast.LENGTH_LONG).show()
                        viewModel.resetState()
                    }
                    is UiState.Idle -> {
                        binding.progressBar.visibility = View.GONE
                        binding.btnRegister.isEnabled = true
                        binding.btnRegister.text = "Daftar Sekarang"
                    }
                }
            }
        }
    }
}
