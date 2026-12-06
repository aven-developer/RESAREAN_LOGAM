package com.scrapmetal.pro.domain.usecase.report

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Environment
import com.scrapmetal.pro.utils.Resource
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

open class ExportReportUseCase @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend operator fun invoke(reportType: String, data: Any? = null): Resource<String> {
        val supportedFormats = listOf("PDF", "EXCEL", "CSV")
        if (reportType.uppercase() !in supportedFormats) {
            return Resource.Error("Format $reportType tidak didukung")
        }

        return try {
            val documentsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            val extension = when (reportType.uppercase()) {
                "PDF" -> "pdf"
                "EXCEL" -> "csv" // Fallback to CSV for Excel for now without external heavy library
                else -> "csv"
            }
            
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(documentsDir, "Laporan_${reportType}_$timestamp.$extension")

            when (reportType.uppercase()) {
                "PDF" -> generatePdf(file, data)
                "EXCEL", "CSV" -> generateCsv(file, data)
            }

            Resource.Success("Exported $reportType successfully to ${file.absolutePath}")
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Gagal mengekspor laporan")
        }
    }

    private fun generatePdf(file: File, data: Any?) {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 size
        val page = document.startPage(pageInfo)
        
        val canvas: Canvas = page.canvas
        val paint = Paint()
        
        // Title
        paint.color = Color.BLACK
        paint.textSize = 24f
        paint.isFakeBoldText = true
        canvas.drawText("Laporan ScrapMetal Pro", 50f, 80f, paint)
        
        // Date
        paint.textSize = 14f
        paint.isFakeBoldText = false
        val dateFormat = SimpleDateFormat("dd MMMM yyyy HH:mm", Locale("id", "ID"))
        canvas.drawText("Tanggal Cetak: ${dateFormat.format(Date())}", 50f, 110f, paint)
        
        // Content
        paint.textSize = 12f
        var yPosition = 160f
        
        val contentLines = data.toString().split("\n")
        for (line in contentLines) {
            // Very simple text wrapping / pagination could be added here
            canvas.drawText(line, 50f, yPosition, paint)
            yPosition += 20f
            
            if (yPosition > 800f) {
                // To avoid drawing off-page in this simple example
                canvas.drawText("... lanjut di halaman berikutnya (dipotong)", 50f, yPosition, paint)
                break
            }
        }
        
        document.finishPage(page)
        
        FileOutputStream(file).use { out ->
            document.writeTo(out)
        }
        document.close()
    }
    
    private fun generateCsv(file: File, data: Any?) {
        // Simple CSV generation
        val content = data.toString()
        file.writeText("Data\n\"$content\"")
    }
}
