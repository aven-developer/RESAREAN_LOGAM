package com.scrapmetal.pro.presentation.report

import android.content.Context
import com.itextpdf.io.font.constants.StandardFonts
import com.itextpdf.kernel.colors.DeviceRgb
import com.itextpdf.kernel.colors.WebColors
import com.itextpdf.kernel.font.PdfFontFactory
import com.itextpdf.kernel.font.PdfFont
import com.itextpdf.kernel.geom.PageSize
import com.itextpdf.kernel.pdf.PdfDocument
import com.itextpdf.kernel.pdf.PdfWriter
import com.itextpdf.kernel.pdf.canvas.PdfCanvas
import com.itextpdf.kernel.events.IEventHandler
import com.itextpdf.kernel.events.Event
import com.itextpdf.kernel.events.PdfDocumentEvent
import com.itextpdf.layout.Document
import com.itextpdf.layout.borders.Border
import com.itextpdf.layout.borders.SolidBorder
import com.itextpdf.layout.element.Cell
import com.itextpdf.layout.element.Div
import com.itextpdf.layout.element.Paragraph
import com.itextpdf.layout.element.Table
import com.itextpdf.layout.properties.TextAlignment
import com.itextpdf.layout.properties.UnitValue
import com.itextpdf.layout.properties.VerticalAlignment
import com.scrapmetal.pro.utils.toRupiah
import java.io.File
import java.text.NumberFormat
import java.util.Locale

data class TransactionPdfItemModel(
    val name: String,
    val weight: Double,
    val price: Long
)

data class TransactionPdfModel(
    val dateLabel: String,
    val receiptNumber: String,
    val supplierName: String,
    val items: List<TransactionPdfItemModel>,
    val totalAmount: Long
)

data class ReportData(
    val businessName: String,
    val businessAddress: String,
    val businessPhone: String,
    val periodLabel: String,
    val printDate: String,
    val totalIncome: Long,
    val totalWeight: Double,
    val transactionCount: Int,
    val materialSummary: List<MaterialSummary>,
    val dailyHistory: List<DailyIncome>,
    val transactions: List<TransactionPdfModel>
)

data class MaterialSummary(
    val name: String,
    val supplierName: String,
    val totalWeight: Double,
    val pricePerKg: Long,
    val totalIncome: Long
)

data class DailyIncome(
    val date: String,
    val amount: Long
)

data class StockItemPdf(
    val name: String,
    val category: String,
    val stockKg: Double,
    val pricePerKg: Double
)

data class StockReportData(
    val businessName: String,
    val businessAddress: String,
    val businessPhone: String,
    val printDate: String,
    val items: List<StockItemPdf>
)

class PdfReportGenerator(private val context: Context) {

    private val colorPrimary = WebColors.getRGBColor("#1F4E3D")
    private val colorAccent = WebColors.getRGBColor("#F5A623")
    private val colorBackground = WebColors.getRGBColor("#F4FAF6")
    private val colorWhite = WebColors.getRGBColor("#FFFFFF")
    private val colorBlack = WebColors.getRGBColor("#212121")
    private val colorGray = WebColors.getRGBColor("#757575")
    private val colorSuccess = WebColors.getRGBColor("#4CAF50")
    
    private lateinit var fontNormal: PdfFont
    private lateinit var fontBold: PdfFont

    init {
        try {
            fontNormal = PdfFontFactory.createFont(StandardFonts.HELVETICA)
            fontBold = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun generate(data: ReportData, outputFile: File, typeFilter: String? = null): Boolean {
        return try {


            val writer = PdfWriter(outputFile)
            val pdfDoc = PdfDocument(writer)
            
            // Set margins (top=0f, bottom=50f, left=0f, right=0f)
            // Left & Right margin 0 for full-width header block, we use Div to pad the rest
            val doc = Document(pdfDoc, PageSize.A4)
            doc.setMargins(0f, 0f, 50f, 0f)

            // Register Footer Page Event
            pdfDoc.addEventHandler(PdfDocumentEvent.END_PAGE, FooterHandler(data.businessName, data.printDate, fontNormal))

            // Add Content
            addHeader(doc, data, typeFilter)
            
            // Body container with left and right margins (40f)
            val body = Div().setPaddingLeft(40f).setPaddingRight(40f).setMarginTop(15f)
            
            addSummaryCards(body, data, typeFilter)
            

            
            body.add(createSectionTitle("🧾 DAFTAR TRANSAKSI"))
            addTransactionTable(body, data.transactions)
            
            addSignatureSection(body)
            
            doc.add(body)

            doc.close()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun addHeader(container: Document, data: ReportData, typeFilter: String?) {
        val table = Table(UnitValue.createPercentArray(floatArrayOf(1f, 1f)))
        table.setWidth(UnitValue.createPercentValue(100f))
        table.setBackgroundColor(colorPrimary)
        
        val leftCell = Cell().setBorder(Border.NO_BORDER).setPadding(20f)
        leftCell.add(Paragraph(data.businessName).setFont(fontBold).setFontSize(16f).setFontColor(colorWhite))
        leftCell.add(Paragraph("${data.businessAddress}\nTelp/WA: ${data.businessPhone}").setFont(fontNormal).setFontSize(9f).setFontColor(WebColors.getRGBColor("#B2DFDB")).setFixedLeading(12f))
        
        val rightCell = Cell().setBorder(Border.NO_BORDER).setPadding(20f).setTextAlignment(TextAlignment.RIGHT)
        
        val headerTitle = when (typeFilter) {
            "PURCHASE" -> "LAPORAN PENGELUARAN"
            "SALE" -> "LAPORAN PEMASUKAN"
            else -> "LAPORAN TRANSAKSI"
        }
        
        rightCell.add(Paragraph(headerTitle).setFont(fontBold).setFontSize(12f).setFontColor(colorWhite))
        rightCell.add(Paragraph("Periode: ${data.periodLabel}\nTanggal Cetak: ${data.printDate}").setFont(fontNormal).setFontSize(9f).setFontColor(WebColors.getRGBColor("#B2DFDB")).setFixedLeading(12f))
        
        table.addCell(leftCell)
        table.addCell(rightCell)
        container.add(table)
        
        val accentLine = Table(UnitValue.createPercentArray(floatArrayOf(1f))).setWidth(UnitValue.createPercentValue(100f))
        accentLine.addCell(Cell().setBackgroundColor(colorAccent).setHeight(3f).setBorder(Border.NO_BORDER))
        container.add(accentLine)
        
        container.add(Paragraph("\n"))
    }

    private fun addSectionTitle(container: Document, title: String) {
        container.add(
            Paragraph(title)
                .setFont(fontBold)
                .setFontSize(11f)
                .setFontColor(colorPrimary)
                .setMarginBottom(8f)
        )
    }

    private fun addSummaryCards(container: Div, data: ReportData, typeFilter: String?) {
        val summaryTable = Table(UnitValue.createPercentArray(floatArrayOf(1f, 1f, 1f)))
        summaryTable.setWidth(UnitValue.createPercentValue(100f))
        
        val greenBg = WebColors.getRGBColor("#F4FAF6")
        val blueBg = WebColors.getRGBColor("#E3F2FD")
        val purpleBg = WebColors.getRGBColor("#F3E5F5")
        
        val greenText = WebColors.getRGBColor("#2E7D32")
        val blueText = WebColors.getRGBColor("#1565C0")
        val purpleText = WebColors.getRGBColor("#6A1B9A")

        val totalIncomeTitle = if (typeFilter == "PURCHASE") "TOTAL PENGELUARAN" else "TOTAL PENDAPATAN"
        summaryTable.addCell(createSummaryCard(totalIncomeTitle, formatRupiah(data.totalIncome), greenBg, greenText))
        val weightStr = String.format("%.2f kg", data.totalWeight).replace(".00", "")
        summaryTable.addCell(createSummaryCard("TOTAL BERAT", weightStr, blueBg, blueText))
        summaryTable.addCell(createSummaryCard("JML TRANSAKSI", "${data.transactionCount} Transaksi", purpleBg, purpleText))

        container.add(summaryTable)
    }

    private fun createSummaryCard(label: String, value: String, bgColor: DeviceRgb, textColor: DeviceRgb): Cell {
        val cell = Cell()
            .setBackgroundColor(bgColor)
            .setPadding(10f)
            .setBorder(SolidBorder(WebColors.getRGBColor("#E0E0E0"), 0.5f))
            .setTextAlignment(TextAlignment.CENTER)

        cell.add(Paragraph(label).setFont(fontNormal).setFontSize(8f).setFontColor(colorGray).setMarginBottom(4f))
        cell.add(Paragraph(value).setFont(fontBold).setFontSize(13f).setFontColor(textColor))
        return cell
    }

    private fun addMaterialTable(container: Div, materials: List<MaterialSummary>, typeFilter: String?) {
        val table = Table(UnitValue.createPercentArray(floatArrayOf(1f, 4f, 2f, 2.5f, 3f)))
        table.setWidth(UnitValue.createPercentValue(100f))

        val incomeTitle = if (typeFilter == "PURCHASE") "Total Pengeluaran" else "Total Pendapatan"
        val columns = arrayOf("No", "Jenis Material", "Berat (kg)", "Harga/kg", incomeTitle)
        columns.forEachIndexed { idx, colTitle ->
            val cell = Cell().setBackgroundColor(colorPrimary).setPadding(8f).setBorder(Border.NO_BORDER)
            val p = Paragraph(colTitle).setFont(fontBold).setFontSize(9f).setFontColor(colorWhite)
            if (idx >= 2) {
                cell.setTextAlignment(TextAlignment.RIGHT)
                p.setTextAlignment(TextAlignment.RIGHT)
            } else {
                cell.setTextAlignment(TextAlignment.LEFT)
                p.setTextAlignment(TextAlignment.LEFT)
            }
            cell.add(p)
            table.addHeaderCell(cell)
        }

        var totalWeight = 0.0
        var totalAmount = 0L

        materials.forEachIndexed { index, material ->
            totalWeight += material.totalWeight
            totalAmount += material.totalIncome
            val rowColor = if (index % 2 == 0) colorWhite else colorBackground
            val paddingVal = 7f

            table.addCell(Cell().setBackgroundColor(rowColor).setPadding(paddingVal).setBorder(Border.NO_BORDER).add(Paragraph((index + 1).toString()).setFont(fontNormal).setFontSize(9f).setFontColor(colorBlack)))
            table.addCell(Cell().setBackgroundColor(rowColor).setPadding(paddingVal).setBorder(Border.NO_BORDER).add(Paragraph(material.name).setFont(fontNormal).setFontSize(9f).setFontColor(colorBlack)))
            val weightStr = String.format("%.2f", material.totalWeight).trimEnd('0').trimEnd('.') + " kg"
            table.addCell(Cell().setBackgroundColor(rowColor).setPadding(paddingVal).setBorder(Border.NO_BORDER).setTextAlignment(TextAlignment.RIGHT).add(Paragraph(weightStr).setFont(fontNormal).setFontSize(9f).setFontColor(colorBlack).setTextAlignment(TextAlignment.RIGHT)))
            table.addCell(Cell().setBackgroundColor(rowColor).setPadding(paddingVal).setBorder(Border.NO_BORDER).setTextAlignment(TextAlignment.RIGHT).add(Paragraph(formatRupiah(material.pricePerKg)).setFont(fontNormal).setFontSize(9f).setFontColor(colorBlack).setTextAlignment(TextAlignment.RIGHT)))
            table.addCell(Cell().setBackgroundColor(rowColor).setPadding(paddingVal).setBorder(Border.NO_BORDER).setTextAlignment(TextAlignment.RIGHT).add(Paragraph(formatRupiah(material.totalIncome)).setFont(fontBold).setFontSize(9f).setFontColor(colorSuccess).setTextAlignment(TextAlignment.RIGHT)))
        }

        val totalBg = WebColors.getRGBColor("#FFF3CD")
        val borderBottom = SolidBorder(colorPrimary, 1f)

        // Label Total (colspan 2 instead of 3)
        table.addCell(
            Cell(1, 2)
                .setBackgroundColor(totalBg)
                .setPadding(8f)
                .setBorder(Border.NO_BORDER)
                .setBorderBottom(borderBottom)
                .add(Paragraph("TOTAL").setFont(fontBold).setFontSize(9.5f).setFontColor(colorBlack))
        )
        // Total Weight
        val totalWeightStr = String.format("%.2f", totalWeight).trimEnd('0').trimEnd('.') + " kg"
        table.addCell(
            Cell()
                .setBackgroundColor(totalBg)
                .setPadding(8f)
                .setBorder(Border.NO_BORDER)
                .setBorderBottom(borderBottom)
                .setTextAlignment(TextAlignment.RIGHT)
                .add(Paragraph(totalWeightStr).setFont(fontBold).setFontSize(9.5f).setFontColor(colorBlack).setTextAlignment(TextAlignment.RIGHT))
        )
        // Empty price
        table.addCell(
            Cell()
                .setBackgroundColor(totalBg)
                .setPadding(8f)
                .setBorder(Border.NO_BORDER)
                .setBorderBottom(borderBottom)
                .add(Paragraph("-").setFont(fontNormal).setFontSize(9f).setFontColor(colorGray).setTextAlignment(TextAlignment.CENTER))
        )
        // Total Amount
        table.addCell(
            Cell()
                .setBackgroundColor(totalBg)
                .setPadding(8f)
                .setBorder(Border.NO_BORDER)
                .setBorderBottom(borderBottom)
                .setTextAlignment(TextAlignment.RIGHT)
                .add(Paragraph(formatRupiah(totalAmount)).setFont(fontBold).setFontSize(10f).setFontColor(colorSuccess).setTextAlignment(TextAlignment.RIGHT))
        )

        container.add(table)
    }

    private fun addBarChart(container: Div, history: List<DailyIncome>, typeFilter: String?) {
        if (history.isEmpty()) {
            val emptyPara = Paragraph("Belum ada data riwayat harian")
                .setFont(fontNormal)
                .setFontSize(9.5f)
                .setFontColor(colorGray)
                .setItalic()
                .setMarginLeft(8f)
            container.add(emptyPara)
            return
        }

        // Table layout for bar chart: Tanggal (2f) | Bar (6f) | Nilai Rp (3f)
        val chartTable = Table(UnitValue.createPercentArray(floatArrayOf(2f, 6f, 3f)))
        chartTable.setWidth(UnitValue.createPercentValue(100f))

        val maxVal = history.maxOfOrNull { it.amount } ?: 1L
        val sumVal = history.sumOf { it.amount }
        val averageVal = if (history.isNotEmpty()) sumVal / history.size else 0L

        history.forEach { item ->
            // Date cell
            val dateCell = Cell()
                .setBorder(Border.NO_BORDER)
                .setPadding(4f)
                .setVerticalAlignment(VerticalAlignment.MIDDLE)
                .add(Paragraph(item.date).setFont(fontNormal).setFontSize(9f).setFontColor(colorBlack))
            chartTable.addCell(dateCell)

            // Bar cell
            val barCell = Cell()
                .setBorder(Border.NO_BORDER)
                .setPadding(4f)
                .setVerticalAlignment(VerticalAlignment.MIDDLE)

            // Proportional width calculation
            val maxBarWidthPoints = 250f
            val proportion = item.amount.toFloat() / maxVal.toFloat()
            val barWidth = maxOf(3f, proportion * maxBarWidthPoints) // at least 3pt wide

            val barColor = if (item.amount >= averageVal) colorSuccess else colorGray
            val bar = Div()
                .setBackgroundColor(barColor)
                .setHeight(8f)
                .setWidth(UnitValue.createPointValue(barWidth))
            barCell.add(bar)
            chartTable.addCell(barCell)

            // Amount cell
            val amountCell = Cell()
                .setBorder(Border.NO_BORDER)
                .setPadding(4f)
                .setTextAlignment(TextAlignment.RIGHT)
                .setVerticalAlignment(VerticalAlignment.MIDDLE)
                .add(Paragraph(formatRupiah(item.amount)).setFont(fontBold).setFontSize(9f).setFontColor(colorBlack).setTextAlignment(TextAlignment.RIGHT))
            chartTable.addCell(amountCell)
        }

        container.add(chartTable)
    }

    private fun addTransactionTable(container: Div, transactions: List<TransactionPdfModel>) {
        if (transactions.isEmpty()) {
            container.add(Paragraph("Belum ada transaksi pada periode ini.")
                .setFont(fontNormal).setFontSize(9.5f).setFontColor(colorGray).setItalic().setMarginLeft(8f))
            return
        }

        val table = Table(UnitValue.createPercentArray(floatArrayOf(1f, 2.5f, 3.5f, 2f, 2.5f, 3f)))
        table.setWidth(UnitValue.createPercentValue(100f))

        val headers = arrayOf("No", "Nama", "Material", "Berat", "Harga/kg", "Total Nilai")
        headers.forEachIndexed { idx, title ->
            val cell = Cell().setBackgroundColor(colorPrimary).setPadding(8f).setBorder(Border.NO_BORDER)
            val p = Paragraph(title).setFont(fontBold).setFontSize(9f).setFontColor(colorWhite)
            if (idx >= 3) {
                cell.setTextAlignment(TextAlignment.RIGHT)
                p.setTextAlignment(TextAlignment.RIGHT)
            } else {
                cell.setTextAlignment(TextAlignment.LEFT)
                p.setTextAlignment(TextAlignment.LEFT)
            }
            cell.add(p)
            table.addHeaderCell(cell)
        }

        transactions.forEachIndexed { index, tx ->
            val rowColor = if (index % 2 == 0) colorWhite else colorBackground
            val paddingVal = 7f

            tx.items.forEachIndexed { itemIndex, item ->
                // Only show No, Nama on the first item
                val noStr = if (itemIndex == 0) (index + 1).toString() else ""
                val namaStr = if (itemIndex == 0) tx.supplierName else ""
                
                // Only show Total Nilai on the last item
                val totalStr = if (itemIndex == tx.items.size - 1) formatRupiah(tx.totalAmount) else ""

                table.addCell(Cell().setBackgroundColor(rowColor).setPadding(paddingVal).setBorder(Border.NO_BORDER)
                    .add(Paragraph(noStr).setFont(fontNormal).setFontSize(9f).setFontColor(colorBlack)))
                    
                table.addCell(Cell().setBackgroundColor(rowColor).setPadding(paddingVal).setBorder(Border.NO_BORDER)
                    .add(Paragraph(namaStr).setFont(fontNormal).setFontSize(9f).setFontColor(colorBlack)))
                    
                table.addCell(Cell().setBackgroundColor(rowColor).setPadding(paddingVal).setBorder(Border.NO_BORDER)
                    .add(Paragraph(item.name).setFont(fontNormal).setFontSize(9f).setFontColor(colorBlack)))
                    
                val weightStr = String.format("%.2f", item.weight).trimEnd('0').trimEnd('.') + " kg"
                table.addCell(Cell().setBackgroundColor(rowColor).setPadding(paddingVal).setBorder(Border.NO_BORDER).setTextAlignment(TextAlignment.RIGHT)
                    .add(Paragraph(weightStr).setFont(fontNormal).setFontSize(9f).setFontColor(colorBlack).setTextAlignment(TextAlignment.RIGHT)))

                table.addCell(Cell().setBackgroundColor(rowColor).setPadding(paddingVal).setBorder(Border.NO_BORDER).setTextAlignment(TextAlignment.RIGHT)
                    .add(Paragraph(formatRupiah(item.price)).setFont(fontNormal).setFontSize(9f).setFontColor(colorBlack).setTextAlignment(TextAlignment.RIGHT)))
                    
                val totalCell = Cell().setBackgroundColor(rowColor).setPadding(paddingVal).setBorder(Border.NO_BORDER).setTextAlignment(TextAlignment.RIGHT)
                if (totalStr.isNotEmpty()) {
                    totalCell.add(Paragraph(totalStr).setFont(fontBold).setFontSize(9f).setFontColor(colorSuccess).setTextAlignment(TextAlignment.RIGHT))
                }
                table.addCell(totalCell)
            }
        }
        
        container.add(table)
    }

    private fun addSignatureSection(container: Div) {
        val space = Div().setHeight(25f)
        container.add(space)

        // Notes Box
        val notesBox = Table(1)
            .setWidth(UnitValue.createPercentValue(100f))
            .setBorder(SolidBorder(WebColors.getRGBColor("#E0E0E0"), 0.5f))
            .setBackgroundColor(colorBackground)
            .setPadding(8f)

        notesBox.addCell(
            Cell()
                .setBorder(Border.NO_BORDER)
                .add(Paragraph("Catatan: Laporan ini dibuat otomatis oleh Resarean Logam.")
                    .setFont(fontNormal)
                    .setFontSize(8.5f)
                    .setFontColor(colorGray)
                    .setItalic())
        )
        container.add(notesBox)

        val space2 = Div().setHeight(20f)
        container.add(space2)

        // Signature Areas (2 columns)
        val sigTable = Table(UnitValue.createPercentArray(2))
        sigTable.setWidth(UnitValue.createPercentValue(100f))

        // Left Signature: Operator
        val leftSig = Cell()
            .setBorder(Border.NO_BORDER)
            .setTextAlignment(TextAlignment.CENTER)
            .add(Paragraph("Dibuat oleh,").setFont(fontNormal).setFontSize(9.5f).setFontColor(colorBlack))
            .add(Paragraph("\n\n\n").setFont(fontNormal).setFontSize(9.5f))
            .add(Paragraph("( Kasir / Operator )").setFont(fontBold).setFontSize(9.5f).setFontColor(colorBlack))
        sigTable.addCell(leftSig)

        // Right Signature: Owner
        val rightSig = Cell()
            .setBorder(Border.NO_BORDER)
            .setTextAlignment(TextAlignment.CENTER)
            .add(Paragraph("Mengetahui,").setFont(fontNormal).setFontSize(9.5f).setFontColor(colorBlack))
            .add(Paragraph("\n\n\n").setFont(fontNormal).setFontSize(9.5f))
            .add(Paragraph("( Pemilik Usaha )").setFont(fontBold).setFontSize(9.5f).setFontColor(colorBlack))
        sigTable.addCell(rightSig)

        container.add(sigTable)
    }

    private fun formatRupiah(amount: Long): String {
        return amount.toRupiah()
    }

    private fun createSectionTitle(text: String): Paragraph {
        return Paragraph(text)
            .setFont(fontBold)
            .setFontSize(11f)
            .setFontColor(colorPrimary)
            .setMarginTop(18f)
            .setMarginBottom(8f)
    }

    // ========== LAPORAN STOK BARANG ==========

    fun generateStockReport(data: StockReportData, outputFile: File): String? {
        return try {
            val writer = PdfWriter(outputFile)
            val pdfDoc = PdfDocument(writer)
            val doc = Document(pdfDoc, PageSize.A4)
            doc.setMargins(0f, 0f, 50f, 0f)

            val printDate = data.printDate
            pdfDoc.addEventHandler(PdfDocumentEvent.END_PAGE, FooterHandler(data.businessName, printDate, fontNormal))

            // Header
            val headerTable = Table(UnitValue.createPercentArray(floatArrayOf(1f, 1f)))
            headerTable.setWidth(UnitValue.createPercentValue(100f))
            headerTable.setBackgroundColor(colorPrimary)

            val leftCell = Cell().setBorder(Border.NO_BORDER).setPadding(20f)
            leftCell.add(Paragraph(data.businessName).setFont(fontBold).setFontSize(16f).setFontColor(colorWhite))
            leftCell.add(Paragraph("${data.businessAddress}\nTelp/WA: ${data.businessPhone}").setFont(fontNormal).setFontSize(9f).setFontColor(WebColors.getRGBColor("#B2DFDB")).setFixedLeading(12f))

            val rightCell = Cell().setBorder(Border.NO_BORDER).setPadding(20f).setTextAlignment(TextAlignment.RIGHT)
            rightCell.add(Paragraph("LAPORAN STOK BARANG").setFont(fontBold).setFontSize(12f).setFontColor(colorWhite))
            rightCell.add(Paragraph("Tanggal Cetak: $printDate").setFont(fontNormal).setFontSize(9f).setFontColor(WebColors.getRGBColor("#B2DFDB")).setFixedLeading(12f))

            headerTable.addCell(leftCell)
            headerTable.addCell(rightCell)
            doc.add(headerTable)

            // Body
            val body = Div().setPaddingLeft(40f).setPaddingRight(40f).setMarginTop(15f)

            // Summary Cards
            val summaryTable = Table(UnitValue.createPercentArray(3))
            summaryTable.setWidth(UnitValue.createPercentValue(100f)).setMarginBottom(15f)

            val greenBg = WebColors.getRGBColor("#E8F5E9")
            val greenText = WebColors.getRGBColor("#2E7D32")
            val blueBg = WebColors.getRGBColor("#E3F2FD")
            val blueText = WebColors.getRGBColor("#1565C0")
            val purpleBg = WebColors.getRGBColor("#F3E5F5")
            val purpleText = WebColors.getRGBColor("#6A1B9A")

            val totalNilai = data.items.sumOf { (it.stockKg * it.pricePerKg).toLong() }
            val totalBerat = data.items.sumOf { it.stockKg }

            summaryTable.addCell(createSummaryCard("TOTAL NILAI STOK", formatRupiah(totalNilai), greenBg, greenText))
            val weightStr = String.format("%.2f kg", totalBerat).replace(".00", "")
            summaryTable.addCell(createSummaryCard("TOTAL BERAT STOK", weightStr, blueBg, blueText))
            summaryTable.addCell(createSummaryCard("JUMLAH JENIS BARANG", "${data.items.size} Item", purpleBg, purpleText))

            body.add(summaryTable)

            // Stock Table
            body.add(createSectionTitle("📦 DAFTAR STOK BARANG"))

            val table = Table(UnitValue.createPercentArray(floatArrayOf(1f, 3.5f, 2.5f, 2f, 2.5f, 3f)))
            table.setWidth(UnitValue.createPercentValue(100f))

            val headers = arrayOf("No", "Nama Barang", "Kategori", "Stok (kg)", "Harga/kg", "Total Nilai")
            headers.forEachIndexed { idx, title ->
                val cell = Cell().setBackgroundColor(colorPrimary).setPadding(8f).setBorder(Border.NO_BORDER)
                val p = Paragraph(title).setFont(fontBold).setFontSize(9f).setFontColor(colorWhite)
                if (idx >= 3) {
                    cell.setTextAlignment(TextAlignment.RIGHT)
                    p.setTextAlignment(TextAlignment.RIGHT)
                } else {
                    cell.setTextAlignment(TextAlignment.LEFT)
                    p.setTextAlignment(TextAlignment.LEFT)
                }
                cell.add(p)
                table.addHeaderCell(cell)
            }

            var grandTotalWeight = 0.0
            var grandTotalValue = 0L

            data.items.forEachIndexed { index, item ->
                val rowColor = if (index % 2 == 0) colorWhite else colorBackground
                val paddingVal = 7f
                val itemTotalValue = (item.stockKg * item.pricePerKg).toLong()

                grandTotalWeight += item.stockKg
                grandTotalValue += itemTotalValue

                table.addCell(Cell().setBackgroundColor(rowColor).setPadding(paddingVal).setBorder(Border.NO_BORDER)
                    .add(Paragraph((index + 1).toString()).setFont(fontNormal).setFontSize(9f).setFontColor(colorBlack)))
                table.addCell(Cell().setBackgroundColor(rowColor).setPadding(paddingVal).setBorder(Border.NO_BORDER)
                    .add(Paragraph(item.name).setFont(fontNormal).setFontSize(9f).setFontColor(colorBlack)))
                table.addCell(Cell().setBackgroundColor(rowColor).setPadding(paddingVal).setBorder(Border.NO_BORDER)
                    .add(Paragraph(item.category).setFont(fontNormal).setFontSize(9f).setFontColor(colorBlack)))

                val stokStr = String.format("%.2f", item.stockKg).trimEnd('0').trimEnd('.') + " kg"
                table.addCell(Cell().setBackgroundColor(rowColor).setPadding(paddingVal).setBorder(Border.NO_BORDER).setTextAlignment(TextAlignment.RIGHT)
                    .add(Paragraph(stokStr).setFont(fontNormal).setFontSize(9f).setFontColor(colorBlack).setTextAlignment(TextAlignment.RIGHT)))

                table.addCell(Cell().setBackgroundColor(rowColor).setPadding(paddingVal).setBorder(Border.NO_BORDER).setTextAlignment(TextAlignment.RIGHT)
                    .add(Paragraph(formatRupiah(item.pricePerKg.toLong())).setFont(fontNormal).setFontSize(9f).setFontColor(colorBlack).setTextAlignment(TextAlignment.RIGHT)))

                table.addCell(Cell().setBackgroundColor(rowColor).setPadding(paddingVal).setBorder(Border.NO_BORDER).setTextAlignment(TextAlignment.RIGHT)
                    .add(Paragraph(formatRupiah(itemTotalValue)).setFont(fontBold).setFontSize(9f).setFontColor(colorSuccess).setTextAlignment(TextAlignment.RIGHT)))
            }

            // Total Row
            val totalBg = WebColors.getRGBColor("#FFF3CD")
            val borderBottom = SolidBorder(colorPrimary, 1f)

            table.addCell(Cell(1, 3).setBackgroundColor(totalBg).setPadding(8f).setBorder(Border.NO_BORDER).setBorderBottom(borderBottom)
                .add(Paragraph("TOTAL").setFont(fontBold).setFontSize(9.5f).setFontColor(colorBlack)))

            val totalWeightStr = String.format("%.2f", grandTotalWeight).trimEnd('0').trimEnd('.') + " kg"
            table.addCell(Cell().setBackgroundColor(totalBg).setPadding(8f).setBorder(Border.NO_BORDER).setBorderBottom(borderBottom).setTextAlignment(TextAlignment.RIGHT)
                .add(Paragraph(totalWeightStr).setFont(fontBold).setFontSize(9.5f).setFontColor(colorBlack).setTextAlignment(TextAlignment.RIGHT)))

            table.addCell(Cell().setBackgroundColor(totalBg).setPadding(8f).setBorder(Border.NO_BORDER).setBorderBottom(borderBottom).setTextAlignment(TextAlignment.RIGHT)
                .add(Paragraph("").setFont(fontBold).setFontSize(9.5f)))

            table.addCell(Cell().setBackgroundColor(totalBg).setPadding(8f).setBorder(Border.NO_BORDER).setBorderBottom(borderBottom).setTextAlignment(TextAlignment.RIGHT)
                .add(Paragraph(formatRupiah(grandTotalValue)).setFont(fontBold).setFontSize(9.5f).setFontColor(colorPrimary).setTextAlignment(TextAlignment.RIGHT)))

            body.add(table)

            addSignatureSection(body)

            doc.add(body)
            doc.close()
            null
        } catch (e: Exception) {
            e.printStackTrace()
            e.message ?: "Terjadi kesalahan (Exception)"
        }
    }

    // Page Event Handler for Footers
    private class FooterHandler(
        private val businessName: String,
        private val printDate: String,
        private val font: PdfFont
    ) : IEventHandler {
        override fun handleEvent(event: Event) {
            val docEvent = event as PdfDocumentEvent
            val pdfDoc = docEvent.document
            val page = docEvent.page
            val pageNumber = pdfDoc.getPageNumber(page)

            val canvas = PdfCanvas(page.newContentStreamAfter(), page.resources, pdfDoc)
            val y = page.pageSize.bottom + 20f

            // Add clean header/footer thin line
            canvas.setStrokeColor(DeviceRgb(31, 78, 61))
            canvas.setLineWidth(0.5f)
            canvas.moveTo(40.0, (y + 10f).toDouble())
            canvas.lineTo((page.pageSize.right - 40f).toDouble(), (y + 10f).toDouble())
            canvas.stroke()

            // Left footer
            canvas.beginText()
                .setFontAndSize(font, 7.5f)
                .setFillColor(DeviceRgb(117, 117, 117))
                .moveText(40.0, y.toDouble())
                .showText("Resarean Logam  •  $businessName  •  $printDate")
                .endText()

            // Right footer
            canvas.beginText()
                .setFontAndSize(font, 7.5f)
                .setFillColor(DeviceRgb(117, 117, 117))
                .moveText((page.pageSize.right - 95f).toDouble(), y.toDouble())
                .showText("Halaman $pageNumber")
                .endText()
        }
    }
}
