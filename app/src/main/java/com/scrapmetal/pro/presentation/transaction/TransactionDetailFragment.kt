package com.scrapmetal.pro.presentation.transaction

import android.Manifest
import android.app.AlertDialog
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.scrapmetal.pro.databinding.FragmentTransactionDetailBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

@AndroidEntryPoint
class TransactionDetailFragment : Fragment() {

    private var _binding: FragmentTransactionDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: TransactionDetailViewModel by viewModels()
    private lateinit var bluetoothPrinterManager: BluetoothPrinterManager
    private var generatedBitmap: Bitmap? = null

    private val requestBluetoothPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
            val allGranted = permissions.entries.all { it.value }
            if (allGranted) {
                showPrinterSelectionDialog()
            } else {
                Toast.makeText(requireContext(), "Izin Bluetooth ditolak", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTransactionDetailBinding.inflate(inflater, container, false)
        bluetoothPrinterManager = BluetoothPrinterManager(requireContext())
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }

        setupButtons()
        observeViewModel()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collectLatest { state ->
                    when {
                        state.isLoading -> {
                            binding.progressBar.visibility = View.VISIBLE
                            binding.scrollView.visibility = View.GONE
                            binding.tvError.visibility = View.GONE
                        }
                        state.error != null -> {
                            binding.progressBar.visibility = View.GONE
                            binding.scrollView.visibility = View.GONE
                            binding.tvError.visibility = View.VISIBLE
                            binding.tvError.text = state.error
                        }
                        state.transactionWithItems != null -> {
                            binding.progressBar.visibility = View.GONE
                            binding.tvError.visibility = View.GONE
                            binding.scrollView.visibility = View.VISIBLE

                            renderReceipt(state)
                            renderEvidencePhoto(state.photoPath)
                        }
                    }
                }
            }
        }
    }

    private fun renderReceipt(state: TransactionDetailUiState) {
        val tx = state.transactionWithItems!!.transaction
        val generator = ReceiptGenerator(requireContext())
        generatedBitmap = generator.generateReceipt(
            receiptNumber = tx.receiptNumber,
            supplierName = state.supplierName,
            items = state.receiptItems,
            totalWeight = tx.totalWeight,
            totalPrice = tx.totalPrice,
            paymentMethod = tx.paymentMethod,
            transactionType = tx.type
        )
        binding.ivReceipt.setImageBitmap(generatedBitmap)
    }

    private fun renderEvidencePhoto(photoPath: String?) {
        if (photoPath.isNullOrBlank()) {
            binding.cvEvidencePhoto.isVisible = false
            return
        }
        binding.cvEvidencePhoto.isVisible = true
        try {
            val uri = Uri.parse(photoPath)
            binding.ivEvidencePhoto.setImageURI(uri)
        } catch (e: Exception) {
            binding.cvEvidencePhoto.isVisible = false
        }
    }

    private fun setupButtons() {
        binding.btnPrint.setOnClickListener { checkBluetoothPermissionAndPrint() }
        binding.btnShareWA.setOnClickListener { shareViaWhatsApp() }
    }

    private fun shareViaWhatsApp() {
        val bitmap = generatedBitmap ?: run {
            Toast.makeText(requireContext(), "Struk belum tersedia", Toast.LENGTH_SHORT).show()
            return
        }
        val receiptNumber = viewModel.uiState.value.transactionWithItems?.transaction?.receiptNumber ?: "struk"
        try {
            val cachePath = File(requireContext().cacheDir, "images")
            cachePath.mkdirs()
            val file = File(cachePath, "receipt_${receiptNumber}.png")
            FileOutputStream(file).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }

            val contentUri = FileProvider.getUriForFile(
                requireContext(),
                "${requireContext().packageName}.fileprovider",
                file
            )

            val txType = viewModel.uiState.value.transactionWithItems?.transaction?.type ?: "PURCHASE"
            val receiptTitle = if (txType == "SALE") "Struk Penjualan" else "Struk Pembelian"
            
            val whatsappIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_TEXT, "$receiptTitle RESAREAN LOGAM - $receiptNumber")
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val packageManager = requireContext().packageManager
            if (whatsappIntent.resolveActivity(packageManager) != null) {
                startActivity(whatsappIntent)
            } else {
                val generalIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    putExtra(Intent.EXTRA_TEXT, "$receiptTitle RESAREAN LOGAM - $receiptNumber")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(generalIntent, "Bagikan Struk via"))
            }
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Gagal membagikan struk: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun checkBluetoothPermissionAndPrint() {
        val permissionsNeeded = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                permissionsNeeded.add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                permissionsNeeded.add(Manifest.permission.BLUETOOTH_SCAN)
            }
        } else {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.BLUETOOTH) != PackageManager.PERMISSION_GRANTED) {
                permissionsNeeded.add(Manifest.permission.BLUETOOTH)
            }
        }

        if (permissionsNeeded.isNotEmpty()) {
            requestBluetoothPermissionLauncher.launch(permissionsNeeded.toTypedArray())
        } else {
            showPrinterSelectionDialog()
        }
    }

    private fun showPrinterSelectionDialog() {
        val printers = bluetoothPrinterManager.getPairedPrinters()
        if (printers.isEmpty()) {
            Toast.makeText(requireContext(), "Tidak ada printer Bluetooth yang terpasang", Toast.LENGTH_LONG).show()
            return
        }
        val printerNames = printers.map { it.name ?: it.address }
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, printerNames)
        AlertDialog.Builder(requireContext())
            .setTitle("Pilih Printer Bluetooth")
            .setAdapter(adapter) { _, which ->
                printToDevice(printers[which])
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun printToDevice(device: BluetoothDevice) {
        val bitmap = generatedBitmap ?: return
        Toast.makeText(requireContext(), "Mencetak ke ${device.name}...", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            val success = bluetoothPrinterManager.printBitmap(device, bitmap)
            if (success) {
                Toast.makeText(requireContext(), "Berhasil mencetak struk", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(requireContext(), "Gagal mencetak. Pastikan printer menyala dan terhubung.", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
