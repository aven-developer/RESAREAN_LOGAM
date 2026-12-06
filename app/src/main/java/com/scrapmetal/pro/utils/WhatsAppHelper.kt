package com.scrapmetal.pro.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.scrapmetal.pro.data.local.dao.MaterialWithHistory
import java.text.NumberFormat
import java.util.Locale
import com.scrapmetal.pro.utils.toRupiah

object WhatsAppHelper {

    fun openWhatsApp(context: Context, phone: String, message: String = "") {
        try {
            // Pastikan phone formatnya 628... tanpa +
            var formattedPhone = phone.replace("+", "").replace(" ", "").replace("-", "")
            if (formattedPhone.startsWith("0")) {
                formattedPhone = "62" + formattedPhone.substring(1)
            }

            val url = "https://api.whatsapp.com/send?phone=$formattedPhone&text=${Uri.encode(message)}"
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse(url)
                setPackage("com.whatsapp")
            }
            
            // Coba buka menggunakan package WhatsApp resmi
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                // Jika tidak terinstal, gunakan browser fallback
                val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                context.startActivity(fallbackIntent)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Gagal membuka WhatsApp", Toast.LENGTH_SHORT).show()
        }
    }

    fun generatePriceMessage(materials: List<MaterialWithHistory>): String {
        val builder = java.lang.StringBuilder()
        builder.append("*Harga Besi Tua Kami Hari Ini:*\n\n")

        for (item in materials) {
            val priceStr = item.material.currentPrice.toRupiah()
            builder.append("• ${item.material.name}: $priceStr/${item.material.unit}\n")
        }

        builder.append("\n_Harga dapat berubah sewaktu-waktu._\nSilakan datang ke gudang kami!")
        return builder.toString()
    }
}
