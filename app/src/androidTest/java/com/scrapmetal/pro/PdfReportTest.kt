package com.scrapmetal.pro

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.scrapmetal.pro.presentation.report.PdfReportGenerator
import com.scrapmetal.pro.presentation.report.StockItemPdf
import com.scrapmetal.pro.presentation.report.StockReportData
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PdfReportTest {
    @Test
    fun testGenerateStockReport() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val generator = PdfReportGenerator(context)
        val data = StockReportData(
            businessName = "Test",
            businessAddress = "Test Address",
            businessPhone = "123",
            printDate = "23 Aug 2026",
            items = listOf(
                StockItemPdf("Besi", "Besi Tua", 10.5, 5000.0)
            )
        )
        val file = File(context.cacheDir, "test.pdf")
        val success = generator.generateStockReport(data, file)
        assert(success != null) { "Failed to generate report" }
    }
}
