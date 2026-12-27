package com.example.util

import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import java.text.DecimalFormat
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Offline, zero-permission exporter for Dukaan Dost Yearly Hisaab reports.
 * Generates multi-page A4 PDF documents via [PdfDocument] and real multi-sheet
 * `.xlsx` workbooks via [ZipOutputStream].
 */
object HisaabExporter {

    private val numFormat = DecimalFormat("0.00")

    fun writePdfToStream(
        report: YearlyHisaabReport,
        businessName: String,
        periodLabel: String,
        currencyCode: String,
        outputStream: OutputStream
    ) {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val contentRight = pageWidth - margin

        val titlePaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 18f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val headingPaint = Paint().apply {
            color = Color.parseColor("#0F766E")
            textSize = 13f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 10f
            isAntiAlias = true
        }
        val boldBodyPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 10f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 9f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
        }

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = margin + 12f

        fun newPageIfNeeded(requiredHeight: Float = 24f) {
            if (y + requiredHeight > pageHeight - margin) {
                canvas.drawText("Page $pageNumber", contentRight - 42f, pageHeight - 18f, mutedPaint)
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = margin + 12f
            }
        }

        fun drawKeyValue(label: String, value: String, bold: Boolean = false) {
            newPageIfNeeded(18f)
            val p = if (bold) boldBodyPaint else bodyPaint
            canvas.drawText(label, margin, y, p)
            val valueWidth = p.measureText(value)
            canvas.drawText(value, contentRight - valueWidth, y, p)
            y += 16f
        }

        fun drawSection(title: String) {
            newPageIfNeeded(34f)
            y += 8f
            canvas.drawText(title, margin, y, headingPaint)
            y += 6f
            canvas.drawLine(margin, y, contentRight, y, linePaint)
            y += 14f
        }

        // Header
        canvas.drawText("${businessName.ifBlank { "Dukaan Dost" }} — Yearly Hisaab", margin, y, titlePaint)
        y += 18f
        canvas.drawText("Period: $periodLabel  |  Currency: $currencyCode", margin, y, mutedPaint)
        y += 14f
        canvas.drawLine(margin, y, contentRight, y, linePaint)
        y += 10f

        // P&L Statement
        val pnl = report.pnl
        drawSection("1. Profit & Loss Summary")
        drawKeyValue("Gross Sales", fmt(pnl.grossSalesPkr, currencyCode))
        drawKeyValue("Less: Sales Discounts", fmt(-pnl.salesDiscountsPkr, currencyCode))
        drawKeyValue("Less: Sales Returns", fmt(-pnl.salesReturnsPkr, currencyCode))
        drawKeyValue("Net Sales Revenue", fmt(pnl.netSalesRevenuePkr, currencyCode), bold = true)
        drawKeyValue("Less: Cost of Goods Sold (COGS)", fmt(-pnl.costOfGoodsSoldPkr, currencyCode))
        drawKeyValue("Gross Profit", fmt(pnl.grossProfitPkr, currencyCode), bold = true)
        drawKeyValue("Less: Operating Expenses", fmt(-pnl.operatingExpensesPkr, currencyCode))
        drawKeyValue("Operating Profit", fmt(pnl.operatingProfitPkr, currencyCode), bold = true)
        drawKeyValue("Add: Other Income", fmt(pnl.otherIncomePkr, currencyCode))
        drawKeyValue("Less: Non-Operating Expenses", fmt(-pnl.nonOperatingExpensesPkr, currencyCode))
        drawKeyValue("Net Profit / (Loss)", fmt(pnl.netProfitPkr, currencyCode), bold = true)

        if (pnl.unknownCostSalesCount > 0) {
            newPageIfNeeded(18f)
            canvas.drawText(
                "Note: ${pnl.unknownCostSalesCount} legacy sale(s) had unknown unit cost and are excluded from COGS.",
                margin,
                y,
                mutedPaint
            )
            y += 14f
        }

        // Balance Snapshot
        drawSection("2. Balance & Cash Flow Snapshot")
        drawKeyValue("Inventory Value (on hand)", fmt(report.inventoryValuePkr, currencyCode))
        drawKeyValue("Customer Receivables (Udhaar)", fmt(report.customerReceivablesPkr, currencyCode))
        drawKeyValue("Supplier Payables", fmt(report.supplierPayablesPkr, currencyCode))
        drawKeyValue("Customer Payments Received (non-revenue)", fmt(report.totalCustomerPaymentsPkr, currencyCode))
        drawKeyValue("Supplier Payments Made (non-expense)", fmt(report.totalSupplierPaymentsPkr, currencyCode))
        drawKeyValue("Owner Investments", fmt(report.totalOwnerInvestmentsPkr, currencyCode))
        drawKeyValue("Owner Withdrawals", fmt(report.totalOwnerWithdrawalsPkr, currencyCode))

        // Account Reconciliation
        drawSection("3. Account Opening & Closing Reconciliation")
        if (report.accountReconciliation.isEmpty()) {
            drawKeyValue("No account activity recorded", "—")
        } else {
            report.accountReconciliation.forEach { acc ->
                drawKeyValue(
                    "${acc.accountName} (Open ${fmtShort(acc.openingBalancePkr)} | In ${fmtShort(acc.totalInflowsPkr)} | Out ${fmtShort(acc.totalOutflowsPkr)})",
                    "Close ${fmt(acc.closingBalancePkr, currencyCode)}",
                    bold = false
                )
            }
        }

        // Monthly Comparison
        drawSection("4. Monthly Profit & Loss (${report.period.displayYear})")
        val monthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        report.monthlyRows.forEach { row ->
            drawKeyValue(
                "${monthNames[row.monthZeroIndexed]}  |  Rev ${fmtShort(row.netRevenuePkr)}  |  COGS ${fmtShort(row.cogsPkr)}  |  OpEx ${fmtShort(row.operatingExpensesPkr)}",
                "Net ${fmt(row.netProfitPkr, currencyCode)}"
            )
        }

        // Chronological Ledger
        drawSection("5. Transaction Ledger (${report.ledger.size} entries)")
        if (report.ledger.isEmpty()) {
            drawKeyValue("No transactions in selected period", "—")
        } else {
            report.ledger.forEach { entry ->
                newPageIfNeeded(18f)
                val line = "${entry.dateLabel}  [${entry.type.name}]  ${entry.title.take(32)}"
                val amt = fmt(entry.amountPkr, currencyCode)
                canvas.drawText(line, margin, y, bodyPaint)
                canvas.drawText(amt, contentRight - bodyPaint.measureText(amt), y, bodyPaint)
                y += 14f
            }
        }

        canvas.drawText("Page $pageNumber", contentRight - 42f, pageHeight - 18f, mutedPaint)
        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun writeXlsxToStream(
        report: YearlyHisaabReport,
        businessName: String,
        periodLabel: String,
        currencyCode: String,
        outputStream: OutputStream
    ) {
        val monthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

        val pnlRows = buildList {
            add(listOf("Business", businessName.ifBlank { "Dukaan Dost" }))
            add(listOf("Period", periodLabel))
            add(listOf("Currency", currencyCode))
            add(listOf("", ""))
            add(listOf("Metric", "Amount"))
            add(listOf("Gross Sales", report.pnl.grossSalesPkr))
            add(listOf("Sales Discounts", -report.pnl.salesDiscountsPkr))
            add(listOf("Sales Returns", -report.pnl.salesReturnsPkr))
            add(listOf("Net Sales Revenue", report.pnl.netSalesRevenuePkr))
            add(listOf("Cost of Goods Sold", -report.pnl.costOfGoodsSoldPkr))
            add(listOf("Gross Profit", report.pnl.grossProfitPkr))
            add(listOf("Operating Expenses", -report.pnl.operatingExpensesPkr))
            add(listOf("Operating Profit", report.pnl.operatingProfitPkr))
            add(listOf("Other Income", report.pnl.otherIncomePkr))
            add(listOf("Non-Operating Expenses", -report.pnl.nonOperatingExpensesPkr))
            add(listOf("Net Profit / (Loss)", report.pnl.netProfitPkr))
            add(listOf("Unknown-Cost Legacy Sales Count", report.pnl.unknownCostSalesCount.toDouble()))
            add(listOf("", ""))
            add(listOf("Inventory Value", report.inventoryValuePkr))
            add(listOf("Customer Receivables", report.customerReceivablesPkr))
            add(listOf("Supplier Payables", report.supplierPayablesPkr))
            add(listOf("Customer Payments Received", report.totalCustomerPaymentsPkr))
            add(listOf("Supplier Payments Made", report.totalSupplierPaymentsPkr))
            add(listOf("Owner Investments", report.totalOwnerInvestmentsPkr))
            add(listOf("Owner Withdrawals", report.totalOwnerWithdrawalsPkr))
        }

        val monthlySheet = buildList {
            add(listOf("Month", "Net Revenue", "COGS", "Gross Profit", "Operating Expenses", "Other Income", "Non-Op Expenses", "Net Profit", "Legacy Unknown-Cost Count"))
            report.monthlyRows.forEach { r ->
                add(
                    listOf(
                        monthNames[r.monthZeroIndexed],
                        r.netRevenuePkr,
                        r.cogsPkr,
                        r.grossProfitPkr,
                        r.operatingExpensesPkr,
                        r.otherIncomePkr,
                        r.nonOperatingExpensesPkr,
                        r.netProfitPkr,
                        r.unknownCostSalesCount.toDouble()
                    )
                )
            }
        }

        val accountsSheet = buildList {
            add(listOf("Account", "Opening Balance", "Inflows", "Outflows", "Closing Balance", "Recorded Balance", "Variance"))
            report.accountReconciliation.forEach { a ->
                add(
                    listOf(
                        a.accountName,
                        a.openingBalancePkr,
                        a.totalInflowsPkr,
                        a.totalOutflowsPkr,
                        a.closingBalancePkr,
                        a.currentRecordedBalancePkr,
                        a.variancePkr
                    )
                )
            }
        }

        val ledgerSheet = buildList {
            add(listOf("Date", "Type", "Reference", "Title", "Party / Account", "Method", "Amount", "Cash Delta", "Note"))
            report.ledger.forEach { e ->
                add(
                    listOf(
                        e.dateLabel,
                        e.type.name,
                        e.reference,
                        e.title,
                        e.partyOrAccount,
                        e.paymentMethod?.label ?: "",
                        e.amountPkr,
                        e.cashDeltaPkr,
                        e.note
                    )
                )
            }
        }

        val sheets = listOf(
            "Profit & Loss" to pnlRows,
            "Monthly" to monthlySheet,
            "Accounts" to accountsSheet,
            "Ledger" to ledgerSheet
        )

        ZipOutputStream(outputStream).use { zip ->
            zipEntry(zip, "[Content_Types].xml", contentTypesXml(sheets.size))
            zipEntry(zip, "_rels/.rels", rootRelsXml())
            zipEntry(zip, "xl/workbook.xml", workbookXml(sheets.map { it.first }))
            zipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml(sheets.size))
            zipEntry(zip, "xl/styles.xml", stylesXml())
            sheets.forEachIndexed { idx, (_, rows) ->
                zipEntry(zip, "xl/worksheets/sheet${idx + 1}.xml", worksheetXml(rows))
            }
        }
    }

    private fun zipEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("</Types>")
    }

    private fun rootRelsXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private fun workbookXml(names: List<String>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("<sheets>")
        names.forEachIndexed { idx, name ->
            append("""<sheet name="${xmlEscape(name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
        }
        append("</sheets></workbook>")
    }

    private fun workbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("</Relationships>")
    }

    private fun stylesXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<fonts count="1"><font><sz val="11"/><name val="Calibri"/></font></fonts>""" +
            """<fills count="1"><fill><patternFill patternType="none"/></fill></fills>""" +
            """<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/></cellXfs>""" +
            """</styleSheet>"""

    private fun worksheetXml(rows: List<List<Any>>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIdx, cols ->
            append("""<row r="${rIdx + 1}">""")
            cols.forEachIndexed { cIdx, cellVal ->
                val ref = "${colLetter(cIdx)}${rIdx + 1}"
                when (cellVal) {
                    is Number -> append("""<c r="$ref"><v>${String.format(Locale.US, "%.2f", cellVal.toDouble())}</v></c>""")
                    else -> {
                        val text = xmlEscape(cellVal.toString())
                        append("""<c r="$ref" t="inlineStr"><is><t xml:space="preserve">$text</t></is></c>""")
                    }
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    private fun xmlEscape(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\n' || ch == '\r' || ch == '\t') append(ch)
            }
        }
    }

    private fun fmt(value: Double, currency: String): String = "$currency ${numFormat.format(value)}"
    private fun fmtShort(value: Double): String = numFormat.format(value)
}
