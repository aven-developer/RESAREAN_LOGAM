package com.scrapmetal.pro.presentation.profile

import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.material.card.MaterialCardView
import com.google.android.material.switchmaterial.SwitchMaterial
import com.scrapmetal.pro.R
import com.scrapmetal.pro.core.worker.SyncManager
import com.scrapmetal.pro.databinding.FragmentProfileBinding
import com.scrapmetal.pro.presentation.settings.ThemePickerView
import com.scrapmetal.pro.presentation.settings.ThemeViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File
import java.text.NumberFormat
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ProfileViewModel by viewModels()
    private val themeViewModel: ThemeViewModel by viewModels()

    @Inject
    lateinit var syncManager: SyncManager

    // References to dynamic views for state updates
    private lateinit var tvUsahaSub: TextView
    private lateinit var tvSupplierSub: TextView
    private lateinit var tvSupplierBadge: TextView
    private lateinit var tvInventorySub: TextView
    private lateinit var tvNotifSub: TextView
    private lateinit var switchNotif: SwitchMaterial
    private lateinit var tvPrinterSub: TextView
    private lateinit var tvPrinterBadge: TextView
    private lateinit var tvBackupSub: TextView
    private lateinit var tvVersionSub: TextView
    private lateinit var tvVersionBadge: TextView

    private lateinit var switchTheme: SwitchMaterial

    // Image picker
    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { handlePickedImage(it) }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupUI()
        buildMenuCards()
        observeState()
    }

    private fun setupUI() {
        binding.btnEditProfile.setOnClickListener {
            showEditProfileBottomSheet()
        }
        binding.flAvatarContainer.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }
    }

    private fun handlePickedImage(uri: Uri) {
        try {
            // Salin gambar ke internal storage
            val inputStream = requireContext().contentResolver.openInputStream(uri)
            val photoFile = File(requireContext().filesDir, "profile_photo.jpg")
            inputStream?.use { input ->
                photoFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            // Simpan path dan tampilkan langsung
            val path = photoFile.absolutePath
            viewModel.savePhotoPath(path)
            displayPhoto(path)

            Toast.makeText(requireContext(), "Foto profil diperbarui!", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Gagal mengubah foto: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun displayPhoto(path: String) {
        if (path.isNotEmpty()) {
            val file = File(path)
            if (file.exists()) {
                val bitmap = BitmapFactory.decodeFile(path)
                if (bitmap != null) {
                    binding.ivAvatarPhoto.setImageBitmap(bitmap)
                    binding.ivAvatarPhoto.visibility = View.VISIBLE
                    binding.tvAvatarInitials.visibility = View.GONE
                    return
                }
            }
        }
        // Fallback: tampilkan inisial
        binding.ivAvatarPhoto.visibility = View.GONE
        binding.tvAvatarInitials.visibility = View.VISIBLE
    }

    // ========================================================
    // BUILD ALL MENU CARDS PROGRAMMATICALLY
    // ========================================================
    private fun buildMenuCards() {
        val container = binding.llMenuContainer
        container.removeAllViews()

        // --- SECTION 1: USAHA ---
        container.addView(buildSectionLabel(getString(R.string.section_usaha)))

        val usahaCard = buildCard()
        val usahaLayout = usahaCard.getChildAt(0) as LinearLayout

        tvUsahaSub = TextView(requireContext())
        usahaLayout.addView(buildMenuItem(
            iconRes = R.drawable.ic_store,
            iconBgColor = R.color.pastel_green,
            iconTint = R.color.icon_green,
            title = getString(R.string.menu_profile_usaha),
            subtitleView = tvUsahaSub.also { it.text = "" },
            onClick = { showEditProfileBottomSheet() }
        ))
        usahaLayout.addView(buildDivider())

        tvSupplierSub = TextView(requireContext())
        tvSupplierBadge = TextView(requireContext())
        usahaLayout.addView(buildMenuItem(
            iconRes = R.drawable.ic_people,
            iconBgColor = R.color.pastel_yellow,
            iconTint = R.color.icon_yellow,
            title = getString(R.string.menu_manage_suppliers),
            subtitleView = tvSupplierSub.also { it.text = "0 pemasok aktif" },
            badgeView = tvSupplierBadge,
            onClick = { findNavController().navigate(R.id.action_settings_to_supplier) }
        ))
        usahaLayout.addView(buildDivider())

        tvInventorySub = TextView(requireContext())
        usahaLayout.addView(buildMenuItem(
            iconRes = R.drawable.ic_inventory,
            iconBgColor = R.color.pastel_blue,
            iconTint = R.color.icon_blue,
            title = getString(R.string.menu_inventory),
            subtitleView = tvInventorySub.also { it.text = "0 jenis material" },
            onClick = { findNavController().navigate(R.id.action_settings_to_inventory) }
        ))

        container.addView(usahaCard)

        // --- SECTION 2: PENGATURAN ---
        container.addView(buildSectionLabel(getString(R.string.section_pengaturan)))

        val settingsCard = buildCard()
        val settingsLayout = settingsCard.getChildAt(0) as LinearLayout

        // Menu Tema (Dark Mode)
        switchTheme = SwitchMaterial(requireContext())
        settingsLayout.addView(buildMenuItem(
            iconRes = R.drawable.ic_dark_mode, // We'll need a drawable or reuse something, let's use R.drawable.ic_eye or ic_info if ic_dark_mode doesn't exist
            iconBgColor = R.color.pastel_blue,
            iconTint = R.color.icon_blue,
            title = "Mode Gelap",
            subtitle = "Ubah tampilan aplikasi",
            switchView = switchTheme,
            hideChevron = true,
            onClick = null
        ))
        switchTheme.setOnCheckedChangeListener { _, isChecked ->
            viewModel.toggleDarkMode(isChecked)
        }
        settingsLayout.addView(buildDivider())

        // Menu Tema Warna (Color Theme Picker - Compose)
        settingsLayout.addView(buildMenuItem(
            iconRes = R.drawable.ic_info,
            iconBgColor = R.color.pastel_purple,
            iconTint = R.color.icon_purple,
            title = "Tema Warna",
            subtitle = "Ubah warna utama aplikasi",
            hideChevron = true,
            onClick = null
        ))
        val themeComposeView = ComposeView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val selectedColor by themeViewModel.selectedColor.collectAsState()
                MaterialTheme(colorScheme = lightColorScheme()) {
                    ThemePickerView(
                        initialColor = selectedColor,
                        onColorSelected = { color ->
                            themeViewModel.onColorChanged(color)
                        },
                        onSave = {
                            lifecycleScope.launch {
                                themeViewModel.saveColor()
                                Toast.makeText(requireContext(), "Tema disimpan! Memuat ulang...", Toast.LENGTH_SHORT).show()
                                requireActivity().recreate()
                            }
                        }
                    )
                }
            }
        }
        settingsLayout.addView(themeComposeView)
        settingsLayout.addView(buildDivider())

        tvNotifSub = TextView(requireContext())
        switchNotif = SwitchMaterial(requireContext())
        settingsLayout.addView(buildMenuItem(
            iconRes = R.drawable.ic_notification,
            iconBgColor = R.color.pastel_green,
            iconTint = R.color.icon_green,
            title = getString(R.string.menu_notifications),
            subtitleView = tvNotifSub.also { it.text = getString(R.string.sub_notif_active) },
            switchView = switchNotif,
            hideChevron = true,
            onClick = null
        ))
        switchNotif.setOnCheckedChangeListener { _, isChecked ->
            viewModel.toggleNotification(isChecked)
        }
        settingsLayout.addView(buildDivider())

        settingsLayout.addView(buildMenuItem(
            iconRes = R.drawable.ic_security,
            iconBgColor = R.color.pastel_purple,
            iconTint = R.color.icon_purple,
            title = getString(R.string.menu_security),
            subtitle = getString(R.string.sub_security),
            onClick = { findNavController().navigate(R.id.action_settings_to_securitySettings) }
        ))
        settingsLayout.addView(buildDivider())

        tvPrinterSub = TextView(requireContext())
        tvPrinterBadge = TextView(requireContext())
        settingsLayout.addView(buildMenuItem(
            iconRes = R.drawable.ic_print,
            iconBgColor = R.color.pastel_yellow,
            iconTint = R.color.icon_yellow,
            title = getString(R.string.menu_printer),
            subtitleView = tvPrinterSub.also { it.text = getString(R.string.sub_printer_disconnected) },
            badgeView = tvPrinterBadge,
            onClick = { showPrinterDialog() }
        ))
        settingsLayout.addView(buildDivider())

        tvBackupSub = TextView(requireContext())
        settingsLayout.addView(buildMenuItem(
            iconRes = R.drawable.ic_cloud_upload,
            iconBgColor = R.color.pastel_blue,
            iconTint = R.color.icon_blue,
            title = getString(R.string.menu_backup),
            subtitleView = tvBackupSub.also { it.text = getString(R.string.sub_backup_never) },
            onClick = { showBackupDialog() }
        ))

        container.addView(settingsCard)

        // --- SECTION 3: APLIKASI ---
        container.addView(buildSectionLabel(getString(R.string.section_aplikasi)))

        val appCard = buildCard()
        val appLayout = appCard.getChildAt(0) as LinearLayout

        tvVersionSub = TextView(requireContext())
        tvVersionBadge = TextView(requireContext())
        appLayout.addView(buildMenuItem(
            iconRes = R.drawable.ic_info,
            iconBgColor = R.color.pastel_green,
            iconTint = R.color.icon_green,
            title = getString(R.string.menu_version),
            subtitleView = tvVersionSub.also { it.text = "v1.0.0" },
            badgeView = tvVersionBadge,
            hideChevron = true,
            onClick = null
        ))
        appLayout.addView(buildDivider())

        appLayout.addView(buildMenuItem(
            iconRes = R.drawable.ic_help_outline,
            iconBgColor = R.color.pastel_blue,
            iconTint = R.color.icon_blue,
            title = getString(R.string.menu_help),
            subtitle = getString(R.string.sub_help),
            onClick = { showHelpDialog() }
        ))

        container.addView(appCard)

        // --- LOGOUT BUTTON ---
        val logoutBtn = com.google.android.material.button.MaterialButton(
            requireContext(),
            null,
            com.google.android.material.R.attr.materialButtonOutlinedStyle
        ).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dpToPx(56)
            ).apply { topMargin = dpToPx(16); bottomMargin = dpToPx(80) }
            text = getString(R.string.btn_logout_account)
            setTextColor(ContextCompat.getColor(requireContext(), R.color.danger))
            strokeColor = ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.danger))
            strokeWidth = dpToPx(1)
            cornerRadius = dpToPx(12)
            icon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_logout)
            iconTint = ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.danger))
            iconGravity = com.google.android.material.button.MaterialButton.ICON_GRAVITY_TEXT_START
            setOnClickListener { showLogoutConfirmation() }
        }
        container.addView(logoutBtn)
    }

    // ========================================================
    // OBSERVE STATE
    // ========================================================
    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collectLatest { state ->
                    // Hero
                    binding.tvBusinessName.text = if (state.businessName.isNotEmpty()) state.businessName else "RESAREAN LOGAM"

                    val initials = state.userName.ifEmpty { state.businessName }
                    if (initials.length >= 2) {
                        binding.tvAvatarInitials.text = initials.take(2).uppercase()
                    } else if (initials.isNotEmpty()) {
                        binding.tvAvatarInitials.text = initials.take(1).uppercase()
                    }

                    // Tampilkan foto profil jika ada
                    displayPhoto(state.photoPath)

                    binding.tvStatIncome.text = formatCurrency(state.totalIncome)
                    binding.tvStatTransactions.text = state.totalTransactions.toString()
                    binding.tvStatSuppliers.text = state.totalSuppliers.toString()

                    // Menu subtitles
                    tvUsahaSub.text = "${state.businessName} • ${state.whatsappNumber.ifEmpty { "No WA belum diatur" }}"
                    tvSupplierSub.text = getString(R.string.sub_active_suppliers, state.totalSuppliers)
                    tvSupplierBadge.text = state.totalSuppliers.toString()
                    tvInventorySub.text = getString(R.string.sub_material_types, state.inventoryCount)

                    switchNotif.isChecked = state.isNotificationEnabled
                    tvNotifSub.text = if (state.isNotificationEnabled)
                        getString(R.string.sub_notif_active) else getString(R.string.sub_notif_inactive)

                    switchTheme.isChecked = state.isDarkMode

                    if (state.printerStatus == PrinterStatus.CONNECTED) {
                        tvPrinterSub.text = getString(R.string.sub_printer_connected, "POS-58")
                        tvPrinterBadge.text = getString(R.string.badge_online)
                    } else {
                        tvPrinterSub.text = getString(R.string.sub_printer_disconnected)
                        tvPrinterBadge.text = getString(R.string.badge_offline)
                    }

                    tvBackupSub.text = if (state.lastBackupDate.isEmpty())
                        getString(R.string.sub_backup_never) else getString(R.string.sub_backup_last, state.lastBackupDate)

                    tvVersionSub.text = state.appVersion
                    tvVersionBadge.text = getString(R.string.badge_newest)
                }
            }
        }
    }

    // ========================================================
    // HELPER: Build a section label ("USAHA", "PENGATURAN", etc.)
    // ========================================================
    private fun buildSectionLabel(text: String): TextView {
        return TextView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dpToPx(8)
                marginStart = dpToPx(4)
            }
            this.text = text
            setTextColor(ContextCompat.getColor(requireContext(), R.color.neutral_grey))
            textSize = 11f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
    }

    // ========================================================
    // HELPER: Build a MaterialCard container
    // ========================================================
    private fun buildCard(): MaterialCardView {
        return MaterialCardView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dpToPx(16)
            }
            radius = dpToPx(16).toFloat()
            strokeWidth = dpToPx(1)
            strokeColor = ContextCompat.getColor(requireContext(), R.color.divider_color)
            cardElevation = 0f
            setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.card_background))
            clipToPadding = false 
        }.also { card ->
            val innerLayout = LinearLayout(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                orientation = LinearLayout.VERTICAL
            }
            card.addView(innerLayout)
        }
    }

    // ========================================================
    // HELPER: Build a single menu item row
    // ========================================================
    private fun buildMenuItem(
        iconRes: Int,
        iconBgColor: Int,
        iconTint: Int,
        title: String,
        subtitle: String? = null,
        subtitleView: TextView? = null,
        badgeView: TextView? = null,
        switchView: SwitchMaterial? = null,
        hideChevron: Boolean = false,
        onClick: (() -> Unit)?
    ): LinearLayout {
        val ctx = requireContext()

        val row = LinearLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dpToPx(64)
            )
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(16), 0, dpToPx(16), 0)
            if (onClick != null) {
                isClickable = true
                isFocusable = true
                val outValue = TypedValue()
                ctx.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)
                setBackgroundResource(outValue.resourceId)
                setOnClickListener { onClick() }
            }
        }

        // Icon box
        val iconCard = MaterialCardView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dpToPx(38), dpToPx(38))
            radius = dpToPx(10).toFloat()
            cardElevation = 0f
            setCardBackgroundColor(ContextCompat.getColor(ctx, iconBgColor))
        }
        val icon = ImageView(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(dpToPx(20), dpToPx(20))
            setImageResource(iconRes)
            setColorFilter(ContextCompat.getColor(ctx, iconTint))
        }
        // Center icon inside card
        val iconFrame = android.widget.FrameLayout(ctx).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        icon.layoutParams = android.widget.FrameLayout.LayoutParams(
            dpToPx(20), dpToPx(20), Gravity.CENTER
        )
        iconFrame.addView(icon)
        iconCard.addView(iconFrame)
        row.addView(iconCard)

        // Texts column
        val textLayout = LinearLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dpToPx(14)
            }
            orientation = LinearLayout.VERTICAL
        }
        val tvTitle = TextView(ctx).apply {
            text = title
            setTextColor(ContextCompat.getColor(ctx, R.color.text_main))
            textSize = 14f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        textLayout.addView(tvTitle)

        val tvSub = subtitleView ?: TextView(ctx).apply {
            text = subtitle ?: ""
        }
        tvSub.apply {
            setTextColor(ContextCompat.getColor(ctx, R.color.text_sub))
            textSize = 11f
            if (layoutParams == null) {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dpToPx(2) }
            } else {
                (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dpToPx(2)
                if (layoutParams == null) {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dpToPx(2) }
                }
            }
        }
        textLayout.addView(tvSub)
        row.addView(textLayout)

        // Badge (optional)
        if (badgeView != null) {
            badgeView.apply {
                setTextColor(Color.WHITE)
                textSize = 10f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setBackgroundResource(R.drawable.bg_badge_success)
                setPadding(dpToPx(6), dpToPx(2), dpToPx(6), dpToPx(2))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dpToPx(8) }
                visibility = View.VISIBLE
            }
            row.addView(badgeView)
        }

        // Switch (optional)
        if (switchView != null) {
            switchView.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            row.addView(switchView)
        }

        // Chevron
        if (!hideChevron && switchView == null) {
            val chevron = ImageView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(dpToPx(16), dpToPx(16)).apply {
                    gravity = Gravity.CENTER_VERTICAL
                }
                setImageResource(R.drawable.ic_chevron_right)
                setColorFilter(ContextCompat.getColor(ctx, R.color.text_sub))
            }
            row.addView(chevron)
        }

        return row
    }

    // ========================================================
    // HELPER: Build a divider line
    // ========================================================
    private fun buildDivider(): View {
        return View(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dpToPx(1)
            ).apply {
                marginStart = dpToPx(56) // sejajar teks
            }
            setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.divider_color))
        }
    }

    // ========================================================
    // DIALOGS
    // ========================================================
    private fun showEditProfileBottomSheet() {
        val bottomSheet = EditProfileBottomSheet()
        bottomSheet.onProfileSaved = {
            // Reload data setelah profil disimpan
            viewModel.reloadProfile()
        }
        bottomSheet.show(childFragmentManager, "EditProfileBottomSheet")
    }

    private fun showLogoutConfirmation() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.btn_logout_account)
            .setMessage(R.string.msg_confirm_logout)
            .setPositiveButton(R.string.btn_logout_account) { _, _ ->
                viewModel.logout()
                findNavController().navigate(R.id.action_settings_to_auth)
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun showPrinterDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.menu_printer))
            .setMessage("Fitur Printer Bluetooth memungkinkan Anda mencetak struk langsung dari aplikasi.\n\nPastikan printer Bluetooth Anda sudah menyala dan dalam jarak jangkauan.")
            .setPositiveButton("Cari Printer") { _, _ ->
                Toast.makeText(requireContext(), "Mencari printer Bluetooth...", Toast.LENGTH_SHORT).show()
                // TODO: Implementasi Bluetooth scan
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun showBackupDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.menu_backup))
            .setMessage("Sinkronisasi semua data transaksi, pemasok, dan inventori dengan cloud agar data di kedua HP selalu sama.\n\nPastikan koneksi internet tersedia.")
            .setPositiveButton("Sinkronkan Sekarang") { _, _ ->
                val progressDialog = AlertDialog.Builder(requireContext())
                    .setTitle("Sinkronisasi Data")
                    .setMessage("Sedang menyinkronkan data dengan cloud, mohon tunggu...")
                    .setCancelable(false)
                    .create()
                progressDialog.show()

                lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    val result = syncManager.syncNow()
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        progressDialog.dismiss()
                        if (result is com.scrapmetal.pro.utils.Resource.Success) {
                            Toast.makeText(requireContext(), "✅ Sinkronisasi berhasil! Data Anda sudah diperbarui.", Toast.LENGTH_LONG).show()
                            viewModel.loadProfileData()
                        } else {
                            val errorMsg = (result as? com.scrapmetal.pro.utils.Resource.Error)?.message ?: "Terjadi kesalahan"
                            Toast.makeText(requireContext(), "⚠️ Gagal sinkronisasi: $errorMsg", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun showHelpDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.menu_help))
            .setMessage(
                "📱 Panduan Penggunaan RESAREAN LOGAM\n\n" +
                "1. TRANSAKSI\n" +
                "   Ketuk tab Tambah (+) untuk membuat transaksi pembelian besi tua baru.\n\n" +
                "2. INVENTORI\n" +
                "   Kelola stok material besi tua Anda dari menu Inventori.\n\n" +
                "3. LAPORAN\n" +
                "   Lihat ringkasan penjualan harian/bulanan di tab Laporan.\n\n" +
                "4. PEMASOK\n" +
                "   Tambah dan kelola data pemasok dari menu Profil > Kelola Pemasok.\n\n" +
                "5. BACKUP\n" +
                "   Data otomatis tersinkronisasi ke cloud setiap 15 menit.\n\n" +
                "Butuh bantuan lebih? Hubungi kami via WhatsApp."
            )
            .setPositiveButton("Mengerti", null)
            .show()
    }

    // ========================================================
    // UTILS
    // ========================================================
    private fun formatCurrency(amount: Long): String {
        return "Rp" + NumberFormat.getNumberInstance(Locale("id", "ID")).format(amount)
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
