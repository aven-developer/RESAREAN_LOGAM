package com.scrapmetal.pro.presentation.transaction

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.scrapmetal.pro.R
import com.scrapmetal.pro.data.local.entity.MaterialPriceEntity
import com.scrapmetal.pro.databinding.FragmentNewTransactionBinding
import com.scrapmetal.pro.presentation.price.EditPriceBottomSheet
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File
import java.text.NumberFormat
import java.util.Locale

@AndroidEntryPoint
class NewTransactionFragment : Fragment() {

    private var _binding: FragmentNewTransactionBinding? = null
    private val binding get() = _binding!!
    private val viewModel: NewTransactionViewModel by viewModels()
    private val formatter = NumberFormat.getCurrencyInstance(Locale("id", "ID"))
    private lateinit var cartAdapter: CartItemAdapter

    private var selectedMaterial: MaterialPriceEntity? = null
    private var customPriceOverride: Long? = null
    private var materialTextWatcher: android.text.TextWatcher? = null

    // URI for camera capture output
    private var cameraImageUri: Uri? = null

    // --- Activity Result Launchers ---

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) launchCamera()
            else showSnackbar("Izin kamera diperlukan untuk mengambil foto")
        }

    private val cameraLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            if (success) {
                val uri = cameraImageUri ?: return@registerForActivityResult
                viewModel.setPhotoPath(uri.toString())
                binding.ivPhotoPreview.setImageURI(uri)
                binding.ivPhotoPreview.visibility = View.VISIBLE
                binding.tvPhotoStatus.text = "✅ Foto berhasil diambil"
            }
        }

    private val galleryLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                viewModel.setPhotoPath(uri.toString())
                binding.ivPhotoPreview.setImageURI(uri)
                binding.ivPhotoPreview.visibility = View.VISIBLE
                binding.tvPhotoStatus.text = "✅ Foto dipilih dari galeri"
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentNewTransactionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupToolbar()
        setupCartRecyclerView()
        setupWeightWatcher()
        setupPaymentMethodToggle()
        setupListeners()
        observeViewModel()
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
    }

    private fun setupPaymentMethodToggle() {
        // Default: Tunai aktif
        binding.btnPayTunai.isEnabled = false
        binding.btnPayTransfer.isEnabled = true

        binding.btnPayTunai.setOnClickListener {
            viewModel.selectPaymentMethod("TUNAI")
            binding.btnPayTunai.isEnabled = false
            binding.btnPayTransfer.isEnabled = true
            binding.btnPayTransfer.setBackgroundColor(0)
            binding.tvSelectedPayment.text = "\u2705 Dipilih: Tunai"
        }

        binding.btnPayTransfer.setOnClickListener {
            viewModel.selectPaymentMethod("TRANSFER")
            binding.btnPayTransfer.isEnabled = false
            binding.btnPayTunai.isEnabled = true
            binding.tvSelectedPayment.text = "\u2705 Dipilih: Transfer Bank"
        }
    }

    private fun setupCartRecyclerView() {
        cartAdapter = CartItemAdapter { position ->
            viewModel.removeCartItem(position)
        }
        binding.rvCartItems.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = cartAdapter
            isNestedScrollingEnabled = false
        }
        cartAdapter.attachSwipeToDelete(binding.rvCartItems)
    }

    private fun recalculateSubtotal() {
        val weight = binding.etWeight.text.toString().toDoubleOrNull() ?: 0.0
        val price = if (binding.actvMaterial.text.toString().trim().equals("Lainnya", ignoreCase = true)) {
            binding.etCustomPrice.text.toString().toLongOrNull() ?: 0L
        } else {
            customPriceOverride ?: (selectedMaterial?.currentPrice ?: 0L)
        }

        if (price > 0L) {
            binding.tvPricePerKg.text = formatter.format(price)
        }

        if (weight > 0 && price > 0) {
            val subtotal = (weight * price).toLong()
            binding.tvSubtotal.text = formatter.format(subtotal)
        } else {
            binding.tvSubtotal.text = "—"
        }
    }

    private fun setupWeightWatcher() {
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                recalculateSubtotal()
            }
            override fun afterTextChanged(s: Editable?) {}
        }
        binding.etWeight.addTextChangedListener(watcher)
        binding.etCustomPrice.addTextChangedListener(watcher)
    }

    private fun setupListeners() {
        binding.toggleGroupType.addOnButtonCheckedListener { group, checkedId, isChecked ->
            if (isChecked) {
                val type = if (checkedId == R.id.btnSale) "SALE" else "PURCHASE"
                viewModel.setTransactionType(type)
            }
        }

        binding.btnEditPrice.setOnClickListener {
            val mat = selectedMaterial ?: return@setOnClickListener
            val currentPrice = customPriceOverride ?: mat.currentPrice
            val tempMat = mat.copy(currentPrice = currentPrice)
            EditPriceBottomSheet(tempMat) { newPrice ->
                customPriceOverride = newPrice
                binding.tvPricePerKg.text = formatter.format(newPrice)
                binding.tvSelectedPriceInfo.text = "Harga disesuaikan: ${formatter.format(newPrice)} / ${mat.unit}"
                recalculateSubtotal()
            }.show(childFragmentManager, "EditPriceBottomSheet")
        }

        binding.btnAddItem.setOnClickListener {
            val materialName = binding.actvMaterial.text.toString()
            if (materialName == "Lainnya") {
                val customName = binding.etCustomMaterial.text.toString().trim()
                val customPriceStr = binding.etCustomPrice.text.toString()
                val weightStr = binding.etWeight.text.toString()
                
                if (customName.isBlank()) {
                    showSnackbar("Masukkan nama material")
                    return@setOnClickListener
                }
                if (customPriceStr.isBlank()) {
                    showSnackbar("Masukkan harga")
                    return@setOnClickListener
                }
                if (weightStr.isBlank()) {
                    showSnackbar("Masukkan berat")
                    return@setOnClickListener
                }
                
                val customMaterial = com.scrapmetal.pro.data.local.entity.MaterialPriceEntity(
                    id = "mat_${System.currentTimeMillis()}_${customName.hashCode()}",
                    name = customName,
                    unit = "kg",
                    currentPrice = customPriceStr.toLong(),
                    updatedAt = System.currentTimeMillis()
                )
                viewModel.addCustomMaterial(customMaterial, weightStr)
                
                binding.etCustomMaterial.text?.clear()
                binding.etCustomPrice.text?.clear()
                binding.tilCustomMaterial.visibility = android.view.View.GONE
                binding.tilCustomPrice.visibility = android.view.View.GONE
                binding.tvSelectedPriceInfo.visibility = android.view.View.VISIBLE
                binding.tvPricePerKg.visibility = android.view.View.VISIBLE
                binding.btnEditPrice.visibility = android.view.View.GONE
            } else {
                val material = selectedMaterial
                if (material == null) {
                    showSnackbar("Pilih jenis material terlebih dahulu")
                    return@setOnClickListener
                }
                val weightStr = binding.etWeight.text.toString()
                if (weightStr.isBlank()) {
                    showSnackbar("Masukkan berat barang terlebih dahulu")
                    return@setOnClickListener
                }
                viewModel.addCartItem(material, weightStr, customPriceOverride)
            }
            
            // Reset semua input agar bisa tambah item berikutnya
            selectedMaterial = null
            customPriceOverride = null
            binding.btnEditPrice.visibility = android.view.View.GONE
            binding.actvMaterial.text?.clear()
            binding.etWeight.text?.clear()
            binding.tilWeight.hint = "Berat (kg)"
            binding.tilWeight.suffixText = "kg"
            binding.tvSelectedPriceInfo.text = "Pilih material untuk melihat harga"
            binding.tvPricePerKg.text = "—"
            binding.tvSubtotal.text = "—"
            binding.actvMaterial.requestFocus()
        }

        binding.btnSave.setOnClickListener {
            android.widget.Toast.makeText(requireContext(), "Tombol Simpan Ditekan!", android.widget.Toast.LENGTH_SHORT).show()
            viewModel.updateNotes(binding.etNotes.text.toString())
            viewModel.onSaveClicked(binding.actvSupplier.text.toString().trim())
        }

        // Tombol kamera
        binding.btnTakePhoto.setOnClickListener {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED
            ) {
                launchCamera()
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }

        // Tombol galeri
        binding.btnPickGallery.setOnClickListener {
            galleryLauncher.launch("image/*")
        }
    }

    private fun launchCamera() {
        val photoFile = File(requireContext().filesDir, "photos").also { it.mkdirs() }
            .let { File(it, "evidence_${System.currentTimeMillis()}.jpg") }

        val uri = FileProvider.getUriForFile(
            requireContext(),
            "${requireContext().packageName}.fileprovider",
            photoFile
        )
        cameraImageUri = uri
        cameraLauncher.launch(uri)
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {

                // Observe UI state
                launch {
                    viewModel.uiState.collectLatest { state ->
                        
                        // Update UI for transaction type
                        if (state.transactionType == "SALE") {
                            binding.tvSupplierLabel.text = "Informasi Pabrik / Pembeli"
                            binding.tilSupplier.hint = "Nama Pabrik / Pembeli"
                            binding.btnSave.text = "Simpan Transaksi Penjualan"
                        } else {
                            binding.tvSupplierLabel.text = "Informasi Penjual"
                            binding.tilSupplier.hint = "Nama Penjual / Pemasok"
                            binding.btnSave.text = "Simpan & Buat Struk Pembelian"
                        }

                        // Setup supplier autocomplete
                        if (binding.actvSupplier.adapter == null || binding.actvSupplier.adapter.count != state.suppliers.size) {
                            val supplierNames = state.suppliers.map { it.name }
                            val supplierAdapter = ArrayAdapter(requireContext(), R.layout.item_dropdown, android.R.id.text1, supplierNames)
                            binding.actvSupplier.setAdapter(supplierAdapter)
                        }
                        binding.actvSupplier.setOnItemClickListener { parent, _, position, _ ->
                            val selectedName = parent.getItemAtPosition(position) as String
                            val selected = state.suppliers.find { it.name == selectedName }
                            if (selected != null) {
                                viewModel.selectSupplier(selected.id, selected.name)
                            }
                        }

                        // Setup material autocomplete
                        val filteredMaterials = if (state.transactionType == "SALE") {
                            state.materials.filter { (state.inventoryStock[it.name.trim().lowercase()] ?: 0.0) > 0.0 }
                        } else {
                            state.materials
                        }

                        if (filteredMaterials.isEmpty()) {
                            binding.actvMaterial.isEnabled = false
                            binding.actvMaterial.setText(if (state.transactionType == "SALE") "Stok kosong untuk dijual" else "Belum ada material tersimpan")
                            binding.actvMaterial.setTextColor(ContextCompat.getColor(requireContext(), R.color.colorError))
                            binding.actvMaterial.setAdapter(null)
                        } else {
                            binding.actvMaterial.isEnabled = true
                            binding.actvMaterial.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary))
                            // Clear text if the current text is not in the filtered list
                            if (!filteredMaterials.any { it.name == binding.actvMaterial.text.toString() }) {
                                binding.actvMaterial.text?.clear()
                            }
                            val materialNames = filteredMaterials.map { it.name }.toMutableList()
                            materialNames.add("Lainnya")
                            val materialAdapter = ArrayAdapter(requireContext(), R.layout.item_dropdown, android.R.id.text1, materialNames)
                            binding.actvMaterial.setAdapter(materialAdapter)
                        }
                        
                        binding.actvMaterial.setOnFocusChangeListener { _, hasFocus ->
                            if (hasFocus && filteredMaterials.isNotEmpty()) binding.actvMaterial.showDropDown()
                        }
                        binding.actvMaterial.setOnClickListener { 
                            if (filteredMaterials.isNotEmpty()) binding.actvMaterial.showDropDown() 
                        }
                        
                        binding.actvMaterial.setOnItemClickListener { parent, _, position, _ ->
                            val selectedName = parent.getItemAtPosition(position) as String
                            if (selectedName.trim().equals("Lainnya", ignoreCase = true)) {
                                selectedMaterial = null
                                customPriceOverride = null
                                binding.tilCustomMaterial.visibility = android.view.View.VISIBLE
                                binding.tvSelectedPriceInfo.visibility = android.view.View.GONE
                                binding.layoutPriceDisplay.visibility = android.view.View.GONE
                                binding.tilCustomPrice.visibility = android.view.View.VISIBLE
                                // Ubah label berat menjadi pcs
                                binding.tilWeight.hint = "Jumlah (pcs)"
                                binding.tilWeight.suffixText = "pcs"
                                binding.etCustomMaterial.requestFocus()
                            } else {
                                val material = state.materials.find { it.name.trim().equals(selectedName.trim(), ignoreCase = true) }
                                if (material != null) {
                                    selectedMaterial = material
                                    customPriceOverride = null
                                    binding.tilCustomMaterial.visibility = android.view.View.GONE
                                    binding.tvSelectedPriceInfo.visibility = android.view.View.VISIBLE
                                    binding.layoutPriceDisplay.visibility = android.view.View.VISIBLE
                                    binding.tilCustomPrice.visibility = android.view.View.GONE
                                    binding.btnEditPrice.visibility = android.view.View.VISIBLE
                                    // Kembalikan label berat ke kg
                                    binding.tilWeight.hint = "Berat (kg)"
                                    binding.tilWeight.suffixText = "kg"
                                    
                                    binding.tvSelectedPriceInfo.text = "Harga: ${formatter.format(material.currentPrice)} / ${material.unit}"
                                    binding.tvPricePerKg.text = formatter.format(material.currentPrice)
                                    android.util.Log.d("NewTx", "Material dipilih: ${material.name}, harga: ${material.currentPrice}")
                                    recalculateSubtotal()
                                    binding.etWeight.requestFocus() // Pindah fokus ke input berat
                                } else {
                                    android.util.Log.w("NewTx", "Material '$selectedName' TIDAK ditemukan di daftar (${state.materials.size} material)")
                                }
                            }
                        }
                        
                        // Auto-select jika user mengetik nama secara manual tanpa klik dropdown
                        // Hapus TextWatcher lama agar tidak terjadi duplikasi
                        if (materialTextWatcher != null) {
                            binding.actvMaterial.removeTextChangedListener(materialTextWatcher)
                        }
                        // Capture latest materials ke variable lokal untuk TextWatcher
                        val latestMaterials = state.materials
                        materialTextWatcher = object : android.text.TextWatcher {
                            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                            override fun afterTextChanged(s: android.text.Editable?) {
                                val typedName = s?.toString() ?: ""
                                if (typedName.isNotBlank() && typedName.trim() != "Lainnya") {
                                    val exactMatch = latestMaterials.find { it.name.trim().equals(typedName.trim(), ignoreCase = true) }
                                    if (exactMatch != null && selectedMaterial?.id != exactMatch.id) {
                                        selectedMaterial = exactMatch
                                        customPriceOverride = null
                                        binding.tilCustomMaterial.visibility = android.view.View.GONE
                                        binding.tvSelectedPriceInfo.visibility = android.view.View.VISIBLE
                                        binding.layoutPriceDisplay.visibility = android.view.View.VISIBLE
                                        binding.tilCustomPrice.visibility = android.view.View.GONE
                                        binding.btnEditPrice.visibility = android.view.View.VISIBLE
                                        binding.tilWeight.hint = "Berat (kg)"
                                        binding.tilWeight.suffixText = "kg"
                                        
                                        binding.tvSelectedPriceInfo.text = "Harga: ${formatter.format(exactMatch.currentPrice)} / ${exactMatch.unit}"
                                        binding.tvPricePerKg.text = formatter.format(exactMatch.currentPrice)
                                        recalculateSubtotal()
                                    } else if (exactMatch == null) {
                                        // Reset jika teks tidak cocok dengan material manapun
                                        if (selectedMaterial != null) {
                                            selectedMaterial = null
                                            customPriceOverride = null
                                            binding.tvSelectedPriceInfo.text = "Pilih material untuk melihat harga"
                                            binding.tvPricePerKg.text = "—"
                                            binding.btnEditPrice.visibility = android.view.View.GONE
                                            recalculateSubtotal()
                                        }
                                    }
                                }
                            }
                        }
                        binding.actvMaterial.addTextChangedListener(materialTextWatcher)

                        // Update cart
                        cartAdapter.submitList(state.cartItems.toList())
                        val hasItems = state.cartItems.isNotEmpty()
                        binding.cvCartContainer.isVisible = hasItems
                        binding.cvTotal.isVisible = hasItems

                        if (hasItems) {
                            val totalWeightStr = String.format("%.2f", state.totalWeight)
                                .trimEnd('0').trimEnd('.')
                            binding.tvTotalWeight.text = "$totalWeightStr kg"
                            binding.tvTotalPrice.text = formatter.format(state.totalPrice)
                            val count = state.cartItems.size
                            binding.tvCartItemCount.text = "$count item"
                        }

                        // Update save button text + loading state
                        binding.btnSave.isEnabled = !state.isLoading
                        binding.btnSave.text = when {
                            state.isLoading -> "Menyimpan..."
                            state.cartItems.isNotEmpty() -> "Simpan ${state.cartItems.size} Item & Buat Struk"
                            else -> "Simpan & Buat Struk"
                        }
                    }
                }

                // Observe one-shot events
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            is TransactionEvent.ShowError -> {
                                AlertDialog.Builder(requireContext())
                                    .setTitle("Perhatian")
                                    .setMessage(event.message)
                                    .setPositiveButton("OK", null)
                                    .show()
                            }

                            is TransactionEvent.ShowToast -> {
                                AlertDialog.Builder(requireContext())
                                    .setTitle("Debug Sync")
                                    .setMessage(event.message)
                                    .setPositiveButton("OK", null)
                                    .show()
                            }

                            is TransactionEvent.ShowConfirmationDialog -> {
                                showConfirmationDialog(event.totalPrice)
                            }

                            is TransactionEvent.NavigateToReceipt -> {
                                try {
                                    findNavController().navigate(
                                        NewTransactionFragmentDirections.actionNewTransactionToPreview(
                                            receiptNumber = event.receiptNumber,
                                            supplierName = event.supplierName,
                                            totalWeight = event.totalWeight,
                                            totalPrice = event.totalPrice,
                                            itemLabels = event.itemLabels,
                                            paymentMethod = event.paymentMethod,
                                            transactionType = event.transactionType
                                        )
                                    )
                                    showSnackbar("Transaksi berhasil disimpan!")
                                } catch (e: Exception) {
                                    AlertDialog.Builder(requireContext())
                                        .setTitle("Error Navigasi")
                                        .setMessage(e.toString())
                                        .setPositiveButton("OK", null)
                                        .show()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun showConfirmationDialog(totalPrice: Long) {
        AlertDialog.Builder(requireContext())
            .setTitle("Konfirmasi Transaksi")
            .setMessage("Total transaksi ${formatter.format(totalPrice)}. Lanjutkan?")
            .setPositiveButton("Ya, Simpan") { _, _ ->
                viewModel.saveTransaction()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showSnackbar(message: String) {
        // Sembunyikan keyboard agar Snackbar tidak tertutup
        val imm = requireContext().getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
        imm.hideSoftInputFromWindow(view?.windowToken, 0)
        
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
