package com.scrapmetal.pro.presentation.main

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupWithNavController
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.google.firebase.auth.FirebaseAuth
import com.scrapmetal.pro.R
import com.scrapmetal.pro.core.worker.ReminderPriceWorker
import com.scrapmetal.pro.core.worker.SyncManager
import com.scrapmetal.pro.databinding.ActivityMainBinding
import com.scrapmetal.pro.utils.AppPreferencesManager
import com.scrapmetal.pro.domain.repository.ThemeRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.Calendar
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController
    private lateinit var appBarConfiguration: AppBarConfiguration

    @Inject
    lateinit var preferencesManager: AppPreferencesManager

    @Inject
    lateinit var themeRepository: ThemeRepository

    @Inject
    lateinit var syncManager: SyncManager
    
    @Inject
    lateinit var auth: FirebaseAuth

    // Fragment top-level (tab bottom nav)
    private val topLevelDestinations = setOf(
        R.id.dashboardFragment,
        R.id.transactionFragment,
        R.id.newTransactionFragment,
        R.id.reportFragment,
        R.id.settingsFragment
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        // Terapkan Preset Theme sebelum super.onCreate()
        try {
            val prefs = getSharedPreferences("theme_prefs", android.content.Context.MODE_PRIVATE)
            if (prefs.contains("theme_seed_color")) {
                val seedColor = prefs.getLong("theme_seed_color", 0L)
                // Map color to R.style (Long values match PRESET_COLORS)
                val themeId = when (seedColor) {
                    0xFFD32F2FL -> R.style.Theme_BesiTua_Red
                    0xFF1976D2L -> R.style.Theme_BesiTua_Blue
                    0xFFFBC02DL -> R.style.Theme_BesiTua_Yellow
                    0xFF7B1FA2L -> R.style.Theme_BesiTua_Purple
                    0xFFE64A19L -> R.style.Theme_BesiTua_DeepOrange
                    0xFF00796BL -> R.style.Theme_BesiTua_Teal
                    0xFF455A64L -> R.style.Theme_BesiTua_BlueGrey
                    0xFFE91E63L -> R.style.Theme_BesiTua_Pink
                    0xFF3F51B5L -> R.style.Theme_BesiTua_Indigo
                    0xFF03A9F4L -> R.style.Theme_BesiTua_LightBlue
                    0xFF00BCD4L -> R.style.Theme_BesiTua_Cyan
                    0xFF4CAF50L -> R.style.Theme_BesiTua_Green
                    0xFF8BC34AL -> R.style.Theme_BesiTua_LightGreen
                    0xFFCDDC39L -> R.style.Theme_BesiTua_Lime
                    0xFFFFC107L -> R.style.Theme_BesiTua_Amber
                    0xFFFF9800L -> R.style.Theme_BesiTua_Orange
                    0xFF795548L -> R.style.Theme_BesiTua_Brown
                    0xFF9E9E9EL -> R.style.Theme_BesiTua_Grey
                    0xFF39FF14L -> R.style.Theme_BesiTua_NeonGreen
                    0xFFFF00FFL -> R.style.Theme_BesiTua_NeonPink
                    0xFFB39DDBL -> R.style.Theme_BesiTua_PastelPurple
                    0xFFF48FB1L -> R.style.Theme_BesiTua_PastelPink
                    0xFF90CAF9L -> R.style.Theme_BesiTua_PastelBlue
                    else -> R.style.Theme_BesiTua
                }
                setTheme(themeId)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupNavigation()
        setupBackPressed()
        observeReminderSettings()
        observeThemeSettings()

        // Mulai sinkronisasi realtime jika user sudah login
        val currentUser = auth.currentUser
        if (currentUser != null) {
            val uid = currentUser.uid
            Toast.makeText(this, "Realtime ON - UID: ${uid.take(8)}...", Toast.LENGTH_LONG).show()
            syncManager.startRealtimeSync()

            // RESTORE AWAL: tarik semua data dari cloud ke Room (untuk install ulang / HP baru)
            lifecycleScope.launch {
                val result = syncManager.syncNow()
                if (result is com.scrapmetal.pro.utils.Resource.Success) {
                    Toast.makeText(this@MainActivity, "Data cloud berhasil dimuat", Toast.LENGTH_SHORT).show()
                } else if (result is com.scrapmetal.pro.utils.Resource.Error) {
                    Toast.makeText(this@MainActivity, "Restore cloud: ${result.message}", Toast.LENGTH_LONG).show()
                }
            }
        } else {
            Toast.makeText(this, "GAGAL: User belum login!", Toast.LENGTH_LONG).show()
        }

        // Handle navigation intent when notification is tapped
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        if (intent.getBooleanExtra("OPEN_PRICE_FRAGMENT", false)) {
            // Wait for navController to be initialized
            binding.root.post {
                try {
                    navController.navigate(R.id.priceFragment)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    private fun observeThemeSettings() {
        lifecycleScope.launch {
            preferencesManager.isDarkMode.collect { isDark ->
                val nightMode = if (isDark) {
                    androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
                } else {
                    androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
                }
                androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(nightMode)
            }
        }
    }

    private fun observeReminderSettings() {
        combine(
            preferencesManager.isPriceReminderEnabled,
            preferencesManager.priceReminderHour,
            preferencesManager.priceReminderMinute
        ) { enabled, hour, minute ->
            if (enabled) {
                schedulePriceReminder(hour, minute)
            } else {
                WorkManager.getInstance(this).cancelUniqueWork("ReminderPriceWorker")
            }
        }.launchIn(lifecycleScope)
    }

    private fun schedulePriceReminder(hour: Int, minute: Int) {
        val currentDate = Calendar.getInstance()
        val dueDate = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
        }

        if (dueDate.before(currentDate)) {
            dueDate.add(Calendar.HOUR_OF_DAY, 24)
        }

        val timeDiff = dueDate.timeInMillis - currentDate.timeInMillis

        val dailyWorkRequest = PeriodicWorkRequestBuilder<ReminderPriceWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(timeDiff, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "ReminderPriceWorker",
            ExistingPeriodicWorkPolicy.REPLACE, // Gunakan REPLACE agar update jam langsung berpengaruh
            dailyWorkRequest
        )
    }

    private fun setupNavigation() {
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHostFragment.navController

        appBarConfiguration = AppBarConfiguration(topLevelDestinations)

        // Setup BottomNavigationView
        binding.bottomNavView.setupWithNavController(navController)

        // Listener perubahan destinasi navigasi
        navController.addOnDestinationChangedListener { _, destination, _ ->
            val isTopLevel = destination.id in topLevelDestinations
            
            // Sembunyikan bottom nav di fragment selain top-level
            binding.bottomNavView.visibility =
                if (isTopLevel) View.VISIBLE else View.GONE
        }
    }

    private fun setupBackPressed() {
        // Handle custom back press agar ketika menekan back, navController kembali
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!navController.navigateUp()) {
                    // Jika tidak bisa navigate up, berarti sudah di ujung (Beranda). Tutup aplikasi.
                    finish()
                }
            }
        })
    }

    override fun onSupportNavigateUp(): Boolean {
        return navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()
    }
    
    override fun onResume() {
        super.onResume()
        if (!syncManager.isSyncActive()) {
            val currentUser = auth.currentUser
            if (currentUser != null) {
                Toast.makeText(this, "Restarting realtime sync...", Toast.LENGTH_SHORT).show()
                syncManager.startRealtimeSync()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        syncManager.stopRealtimeSync()
    }
}
