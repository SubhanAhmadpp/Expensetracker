package com.example.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.local.CategoryEntity
import com.example.data.preferences.AppLanguage
import com.example.domain.CurrencyFormatter
import com.example.domain.DateHelper
import com.example.domain.ExpenseFilterEngine
import com.example.domain.FilteredReportSummary
import com.example.localization.stringsFor
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets

object ReportExporter {

    fun writeCsvToStream(
        outputStream: OutputStream,
        summary: FilteredReportSummary,
        categories: List<CategoryEntity>,
        filterLabel: String,
        currencyCode: String,
        language: AppLanguage
    ) {
        val strings = stringsFor(language)
        val categoriesByKey = categories.associateBy { it.key }

        // UTF-8 BOM for Excel compatibility with English & Urdu text
        outputStream.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
        OutputStreamWriter(outputStream, StandardCharsets.UTF_8).use { writer ->
            writer.appendLine(csvRow(listOf(strings.appTitle, filterLabel)))
            writer.appendLine(csvRow(listOf(strings.grandTotal, CurrencyFormatter.format(summary.grandTotal, currencyCode))))
            writer.appendLine(csvRow(listOf(strings.entriesCount(summary.entries.size))))
            writer.appendLine()

            // Category totals section
            writer.appendLine(csvRow(listOf(strings.categoryWiseTotals, strings.entriesCount(0).replace("0", "#"), strings.amountLabel, "%")))
            summary.categoryTotals.forEach { cat ->
                writer.appendLine(
                    csvRow(
                        listOf(
                            cat.displayName,
                            cat.entryCount.toString(),
                            CurrencyFormatter.format(cat.totalAmount, currencyCode),
                            "%.1f%%".format(cat.percentage)
                        )
                    )
                )
            }
            writer.appendLine()

            // Detailed items section
            writer.appendLine(
                csvRow(
                    listOf(
                        strings.dateLabel,
                        strings.dayLabel,
                        strings.categoryLabel,
                        strings.noteLabel,
                        "${strings.amountLabel} ($currencyCode)"
                    )
                )
            )
            summary.entries.forEach { entry ->
                val (catName, _, _) = ExpenseFilterEngine.resolveCategoryMeta(
                    categoryKey = entry.categoryKey,
                    snapshotName = entry.categoryNameSnapshot,
                    categoriesByKey = categoriesByKey,
                    language = language
                )
                val dow = DateHelper.dayOfWeek(entry.dateEpochDay)
                writer.appendLine(
                    csvRow(
                        listOf(
                            DateHelper.formatIsoDate(entry.dateEpochDay),
                            DateHelper.dayName(dow, language),
                            catName,
                            entry.note,
                            "%.2f".format(entry.amount)
                        )
                    )
                )
            }
            writer.flush()
        }
    }

    private fun csvRow(fields: List<String>): String {
        return fields.joinToString(",") { raw ->
            val escaped = raw.replace("\"", "\"\"")
            "\"$escaped\""
        }
    }

    fun writePdfToStream(
        outputStream: OutputStream,
        summary: FilteredReportSummary,
        categories: List<CategoryEntity>,
        filterLabel: String,
        currencyCode: String,
        language: AppLanguage
    ) {
        val strings = stringsFor(language)
        val categoriesByKey = categories.associateBy { it.key }
        val document = PdfDocument()

        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val contentWidth = pageWidth - margin * 2

        val headerBgPaint = Paint().apply { color = Color.parseColor("#0C4D39") }
        val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D1FAE5")
            textSize = 10.5f
        }
        val boxBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#ECFDF5")
        }
        val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 10f
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 9.5f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 1f
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas: Canvas = page.canvas

        fun startNewPage() {
            document.finishPage(page)
            pageNumber += 1
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
        }

        // Top Banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 76f, headerBgPaint)
        canvas.drawText(strings.appTitle, margin, 34f, headerTitlePaint)
        canvas.drawText(
            "${strings.navReports} • $filterLabel",
            margin,
            55f,
            headerSubPaint
        )

        var y = 96f

        // Grand Total Highlight Box
        val summaryRect = RectF(margin, y, pageWidth - margin, y + 54f)
        canvas.drawRoundRect(summaryRect, 10f, 10f, boxBgPaint)
        canvas.drawText(strings.grandTotal, margin + 16f, y + 22f, mutedPaint)
        canvas.drawText(
            CurrencyFormatter.format(summary.grandTotal, currencyCode),
            margin + 16f,
            y + 42f,
            sectionTitlePaint.apply { textSize = 15f }
        )
        sectionTitlePaint.textSize = 13f
        val countText = strings.entriesCount(summary.entries.size)
        val countWidth = bodyBoldPaint.measureText(countText)
        canvas.drawText(countText, pageWidth - margin - 16f - countWidth, y + 34f, bodyBoldPaint)

        y += 76f

        // Category Totals Section
        if (summary.categoryTotals.isNotEmpty()) {
            canvas.drawText(strings.categoryWiseTotals, margin, y, sectionTitlePaint)
            y += 16f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 16f

            summary.categoryTotals.forEach { cat ->
                if (y > pageHeight - 60f) {
                    startNewPage()
                    y = margin + 16f
                }
                canvas.drawText(
                    "${cat.displayName} (${cat.entryCount})",
                    margin,
                    y,
                    bodyPaint
                )
                val amtStr = "${CurrencyFormatter.format(cat.totalAmount, currencyCode)} (${"%.1f".format(cat.percentage)}%)"
                val w = bodyBoldPaint.measureText(amtStr)
                canvas.drawText(amtStr, pageWidth - margin - w, y, bodyBoldPaint)
                y += 18f
            }
            y += 10f
        }

        // Detailed Expenses Table
        if (y > pageHeight - 100f) {
            startNewPage()
            y = margin + 16f
        }
        canvas.drawText(strings.detailedList, margin, y, sectionTitlePaint)
        y += 14f

        fun drawTableHeader() {
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 14f
            canvas.drawText(strings.dateLabel, margin, y, bodyBoldPaint)
            canvas.drawText(strings.categoryLabel, margin + 125f, y, bodyBoldPaint)
            canvas.drawText(strings.noteLabel, margin + 245f, y, bodyBoldPaint)
            val amtHdr = strings.amountLabel
            canvas.drawText(amtHdr, pageWidth - margin - bodyBoldPaint.measureText(amtHdr), y, bodyBoldPaint)
            y += 8f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 16f
        }

        drawTableHeader()

        summary.entries.forEach { entry ->
            if (y > pageHeight - 48f) {
                startNewPage()
                y = margin + 16f
                drawTableHeader()
            }
            val (catName, _, _) = ExpenseFilterEngine.resolveCategoryMeta(
                categoryKey = entry.categoryKey,
                snapshotName = entry.categoryNameSnapshot,
                categoriesByKey = categoriesByKey,
                language = language
            )
            val dow = DateHelper.shortDayName(DateHelper.dayOfWeek(entry.dateEpochDay), language)
            val dateText = "${DateHelper.formatIsoDate(entry.dateEpochDay)} ($dow)"
            val noteText = entry.note.ifBlank { "-" }.let { if (it.length > 26) it.take(25) + "…" else it }
            val catTrunc = if (catName.length > 18) catName.take(17) + "…" else catName
            val amtText = CurrencyFormatter.format(entry.amount, currencyCode)

            canvas.drawText(dateText, margin, y, bodyPaint)
            canvas.drawText(catTrunc, margin + 125f, y, bodyPaint)
            canvas.drawText(noteText, margin + 245f, y, mutedPaint)
            canvas.drawText(amtText, pageWidth - margin - bodyBoldPaint.measureText(amtText), y, bodyBoldPaint)
            y += 18f
        }

        // Footer page number
        val pageLabel = "Page $pageNumber"
        canvas.drawText(pageLabel, (pageWidth - mutedPaint.measureText(pageLabel)) / 2f, pageHeight - 20f, mutedPaint)

        document.finishPage(page)
        document.writeTo(outputStream)
        document.close()
    }
}
