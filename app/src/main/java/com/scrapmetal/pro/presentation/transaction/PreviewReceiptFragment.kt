package com.scrapmetal.pro.presentation.transaction

import android.Manifest
import android.app.AlertDialog
import android.bluetooth.BluetoothDevice
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.scrapmetal.pro.databinding.FragmentPreviewReceiptBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

@AndroidEntryPoint
class PreviewReceiptFragment : Fragment() {

    private var _binding: FragmentPreviewReceiptBinding? = null
    private val binding get() = _binding!!

    private val args: PreviewReceiptFragmentArgs by navArgs()
    private lateinit var generatedBitmap: Bitmap
    private lateinit var bluetoothPrinterManager: BluetoothPrinterManager

    // Permission launcher for Bluetooth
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
        _binding = FragmentPreviewReceiptBinding.inflate(inflater, container, false)
        bluetoothPrinterManager = BluetoothPrinterManager(requireContext())
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }

        generateAndDisplayReceipt()
        setupButtons()
    }

    private fun generateAndDisplayReceipt() {
        val generator = ReceiptGenerator(requireContext())
        generatedBitmap = generator.generateReceipt(
            receiptNumber = args.receiptNumber,
            supplierName = args.supplierName,
            items = args.itemLabels.toList(),
            totalWeight = args.totalWeight.toDouble(),
            totalPrice = args.totalPrice,
            paymentMethod = args.paymentMethod,
            transactionType = args.transactionType
        )

        binding.ivReceipt.setImageBitmap(generatedBitmap)
    }

    private fun setupButtons() {
        binding.btnShareWA.setOnClickListener { shareViaWhatsApp() }
        binding.btnSaveGallery.setOnClickListener { saveToGallery() }
        binding.btnPrint.setOnClickListener { checkBluetoothPermissionAndPrint() }
        
        binding.btnDone.setOnClickListener {
            findNavController().popBackStack(
                destinationId = findNavController().graph.startDestinationId,
                inclusive = false
            )
        }
    }

    private fun shareViaWhatsApp() {
        try {
            // Save bitmap to cache dir
            val cachePath = File(requireContext().cacheDir, "images")
            cachePath.mkdirs()
            val file = File(cachePath, "receipt_${args.receiptNumber}.png")
            val stream = FileOutputStream(file)
            generatedBitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            stream.flush()
            stream.close()

            // Share via FileProvider
            val contentUri = FileProvider.getUriForFile(
                requireContext(),
                "${requireContext().packageName}.fileprovider",
                file
            )

            val receiptTitle = if (args.transactionType == "SALE") "Struk Penjualan" else "Struk Pembelian"
            
            // Coba langsung ke WhatsApp, fallback ke general share
            val whatsappIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_TEXT, "$receiptTitle RESAREAN LOGAM - ${args.receiptNumber}")
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val packageManager = requireContext().packageManager
            if (whatsappIntent.resolveActivity(packageManager) != null) {
                startActivity(whatsappIntent)
            } else {
                // WhatsApp tidak ada, gunakan general share
                val generalIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    putExtra(Intent.EXTRA_TEXT, "$receiptTitle RESAREAN LOGAM - ${args.receiptNumber}")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(generalIntent, "Bagikan Struk via"))
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(requireContext(), "Gagal membagikan struk: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun saveToGallery() {
        try {
            val resolver = requireContext().contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "Struk_${args.receiptNumber}.png")
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/ScrapMetalPro")
                }
            }

            val imageUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            if (imageUri != null) {
                resolver.openOutputStream(imageUri).use { outputStream ->
                    if (outputStream != null) {
                        generatedBitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
                        Toast.makeText(requireContext(), "Struk disimpan ke Galeri", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(requireContext(), "Gagal menyimpan struk", Toast.LENGTH_SHORT).show()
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

        // Filter: You can optionally filter by device class or name
        val printerNames = printers.map { it.name ?: it.address }
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, printerNames)

        AlertDialog.Builder(requireContext())
            .setTitle("Pilih Printer Bluetooth")
            .setAdapter(adapter) { _, which ->
                val selectedPrinter = printers[which]
                printToDevice(selectedPrinter)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun printToDevice(device: BluetoothDevice) {
        Toast.makeText(requireContext(), "Mencetak ke ${device.name}...", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            val success = bluetoothPrinterManager.printBitmap(device, generatedBitmap)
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
