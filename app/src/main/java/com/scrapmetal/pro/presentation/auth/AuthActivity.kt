package com.scrapmetal.pro.presentation.auth

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.scrapmetal.pro.databinding.ActivityAuthBinding
import com.scrapmetal.pro.presentation.main.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AuthActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAuthBinding
    private val viewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Splash screen API
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // Keep splash sampai cek auth selesai
        splashScreen.setKeepOnScreenCondition { false }

        // Jika sudah login, langsung ke MainActivity
        if (viewModel.isLoggedIn()) {
            navigateToMain()
            return
        }

        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupListeners()
        observeEvents()
    }

    private fun setupListeners() {
        binding.btnLogin.setOnClickListener {
            val email = binding.etEmail.text.toString()
            val password = binding.etPassword.text.toString()
            if (email.isNotBlank() && password.isNotBlank()) {
                viewModel.login(email, password)
            } else {
                // simple validation
                if (email.isBlank()) binding.etEmail.error = "Email diperlukan"
                if (password.isBlank()) binding.etPassword.error = "Password diperlukan"
            }
        }

        binding.btnRegister.setOnClickListener {
            val intent = android.content.Intent(this, RegisterActivity::class.java)
            startActivity(intent)
        }
    }

    private fun observeEvents() {
        lifecycleScope.launch {
            viewModel.loginState.collect { state ->
                when (state) {
                    is com.scrapmetal.pro.utils.UiState.Loading -> {
                        binding.progressBar.visibility = android.view.View.VISIBLE
                        binding.btnLogin.isEnabled = false
                    }
                    is com.scrapmetal.pro.utils.UiState.Success -> {
                        binding.progressBar.visibility = android.view.View.GONE
                        binding.btnLogin.isEnabled = true
                    }
                    is com.scrapmetal.pro.utils.UiState.Error -> {
                        binding.progressBar.visibility = android.view.View.GONE
                        binding.btnLogin.isEnabled = true
                        android.widget.Toast.makeText(this@AuthActivity, state.message, android.widget.Toast.LENGTH_SHORT).show()
                    }
                    else -> {
                        binding.progressBar.visibility = android.view.View.GONE
                        binding.btnLogin.isEnabled = true
                    }
                }
            }
        }

        lifecycleScope.launch {
            viewModel.navigationEvent.observe(this@AuthActivity) { event ->
                when (event) {
                    is AuthViewModel.AuthNavEvent.NavigateToMain -> navigateToMain()
                    is AuthViewModel.AuthNavEvent.NavigateToLogin -> Unit // sudah di sini
                }
            }
        }
    }

    private fun navigateToMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
