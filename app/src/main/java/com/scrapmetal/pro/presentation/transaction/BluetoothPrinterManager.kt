package com.scrapmetal.pro.presentation.transaction

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.OutputStream
import java.util.UUID

class BluetoothPrinterManager(private val context: Context) {

    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothManager.adapter
    }

    // SPP UUID untuk printer Bluetooth (Standar)
    private val PRINTER_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    @SuppressLint("MissingPermission") // Pemanggilan harus sudah melalui check permission di Fragment/Activity
    fun getPairedPrinters(): List<BluetoothDevice> {
        val pairedDevices = bluetoothAdapter?.bondedDevices
        // Filter nama yang umumnya printer, atau return semua paired devices
        return pairedDevices?.toList() ?: emptyList()
    }

    @SuppressLint("MissingPermission")
    suspend fun printBitmap(device: BluetoothDevice, bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
        var socket: BluetoothSocket? = null
        try {
            socket = device.createRfcommSocketToServiceRecord(PRINTER_UUID)
            socket.connect()
            
            val outputStream = socket.outputStream
            
            // ESC/POS Initialization
            outputStream.write(byteArrayOf(0x1B, 0x40)) // Init
            outputStream.write(byteArrayOf(0x1B, 0x61, 0x01)) // Center Align

            // Convert Bitmap to ESC/POS bytes
            val imageData = decodeBitmapToEscPos(bitmap)
            outputStream.write(imageData)

            // Feed paper and cut
            outputStream.write(byteArrayOf(0x0A, 0x0A, 0x0A, 0x0A)) // Line feeds
            // outputStream.write(byteArrayOf(0x1D, 0x56, 0x41, 0x00)) // Partial cut (opsional, tidak semua printer support)

            outputStream.flush()
            true
        } catch (e: IOException) {
            e.printStackTrace()
            false
        } finally {
            try {
                socket?.close()
            } catch (e: Exception) {
                // Ignore
            }
        }
    }

    /**
     * Konversi sederhana Bitmap ke format GS v 0 (Raster bit image)
     */
    private fun decodeBitmapToEscPos(bitmap: Bitmap): ByteArray {
        val width = bitmap.width
        val height = bitmap.height
        
        // Raster width in bytes
        val xL = ((width + 7) / 8) % 256
        val xH = ((width + 7) / 8) / 256
        val yL = height % 256
        val yH = height / 256

        val command = byteArrayOf(0x1D, 0x76, 0x30, 0x00, xL.toByte(), xH.toByte(), yL.toByte(), yH.toByte())
        
        val byteWidth = (width + 7) / 8
        val imageData = ByteArray(height * byteWidth)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val pixel = bitmap.getPixel(x, y)
                // Deteksi hitam/gelap
                val isDark = (Color.red(pixel) + Color.green(pixel) + Color.blue(pixel)) / 3 < 128
                
                if (isDark) {
                    val byteIndex = y * byteWidth + x / 8
                    val bitIndex = 7 - (x % 8)
                    imageData[byteIndex] = (imageData[byteIndex].toInt() or (1 shl bitIndex)).toByte()
                }
            }
        }

        return command + imageData
    }
}
