package com.example.data.pdf

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.local.EntrySource
import com.example.data.local.EntryType
import com.example.data.local.TimeEntryEntity
import com.example.data.preferences.UserProfile
import com.example.util.DateTimeUtils
import com.example.util.YearMonthKey
import java.io.ByteArrayOutputStream

enum class PdfReportScope {
    MONTH,
    YEAR,
    ALL
}

data class ReportPdfData(
    val scope: PdfReportScope,
    val periodLabel: String,
    val entries: List<TimeEntryEntity>,
    val periodWorkMinutes: Int,
    val periodSdMinutes: Int,
    val periodNetMinutes: Int,
    val cumulativeBalanceAtPeriodEnd: Int,
    val currentTotalBalance: Int,
    val userProfile: UserProfile = UserProfile(),
    val generatedAtMillis: Long = System.currentTimeMillis()
)

data class MonthlyPdfData(
    val month: YearMonthKey,
    val entries: List<TimeEntryEntity>,
    val monthWorkMinutes: Int,
    val monthSdMinutes: Int,
    val monthNetMinutes: Int,
    val cumulativeBalanceAtMonthEnd: Int,
    val currentTotalBalance: Int,
    val userProfile: UserProfile = UserProfile(),
    val generatedAtMillis: Long = System.currentTimeMillis()
)

object MonthlyPdfExporter {

    private const val PAGE_WIDTH = 595 // A4 in points (72 dpi)
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 36f
    private const val MARGIN_BOTTOM = 46f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_H * 2

    private val colorPrimary = Color.parseColor("#1E3A5F")
    private val colorPrimarySoft = Color.parseColor("#EFF6FF")
    private val colorSlateText = Color.parseColor("#0F172A")
    private val colorMutedText = Color.parseColor("#475569")
    private val colorBorder = Color.parseColor("#CBD5E1")
    private val colorRowAlt = Color.parseColor("#F8FAFC")
    private val colorWork = Color.parseColor("#047857")
    private val colorSd = Color.parseColor("#B45309")
    private val colorSdRow = Color.parseColor("#FFFBEB")

    fun generateMonthlyPdfBytes(data: MonthlyPdfData): ByteArray {
        return generateReportPdfBytes(
            ReportPdfData(
                scope = PdfReportScope.MONTH,
                periodLabel = data.month.formatGermanLabel(),
                entries = data.entries,
                periodWorkMinutes = data.monthWorkMinutes,
                periodSdMinutes = data.monthSdMinutes,
                periodNetMinutes = data.monthNetMinutes,
                cumulativeBalanceAtPeriodEnd = data.cumulativeBalanceAtMonthEnd,
                currentTotalBalance = data.currentTotalBalance,
                userProfile = data.userProfile,
                generatedAtMillis = data.generatedAtMillis
            )
        )
    }

    fun generateReportPdfBytes(data: ReportPdfData): ByteArray {
        val document = PdfDocument()
        val sortedEntries = data.entries.sortedWith(
            compareBy<TimeEntryEntity> { it.dateEpochDay }.thenBy { it.createdAtMillis }
        )

        val paints = PdfPaints()
        val hasProfile = data.userProfile.hasAnyData

        // First paginate rows so we know total page count for clean "Seite X / Y" footers
        val rows = sortedEntries.map { entry -> buildRowModel(entry, paints.cellBody) }
        val pages = paginateRows(rows, hasProfile = hasProfile)
        val totalPages = pages.size.coerceAtLeast(1)

        pages.forEachIndexed { pageIndex, pageRows ->
            val pageNumber = pageIndex + 1
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            var cursorY = if (pageNumber == 1) {
                drawFirstPageHeaderAndSummary(canvas, data, paints)
            } else {
                drawContinuationHeader(canvas, data, paints)
            }

            cursorY = drawTableHeader(canvas, cursorY, paints)

            if (pageRows.isEmpty() && pageNumber == 1) {
                drawEmptyTableMessage(canvas, cursorY, data.scope, paints)
            } else {
                pageRows.forEachIndexed { rowIdx, row ->
                    cursorY = drawTableRow(canvas, cursorY, row, rowIdx % 2 == 1, paints)
                }
            }

            drawFooter(canvas, pageNumber, totalPages, data.scope, data.generatedAtMillis, paints)
            document.finishPage(page)
        }

        return ByteArrayOutputStream().use { output ->
            document.writeTo(output)
            document.close()
            output.toByteArray()
        }
    }

    private data class TableRowModel(
        val dateText: String,
        val typeText: String,
        val timeRangeText: String,
        val breakText: String,
        val signedText: String,
        val noteLines: List<String>,
        val isSd: Boolean,
        val rowHeight: Float
    )

    private fun buildRowModel(entry: TimeEntryEntity, notePaint: Paint): TableRowModel {
        val isSd = entry.entryType == EntryType.SD_BOOKING
        val dateText = DateTimeUtils.formatEpochDayGermanShort(entry.dateEpochDay)
        val typeText = when {
            isSd -> "SD-Buchung"
            entry.entrySource == EntrySource.CLOCK -> "Stempeluhr"
            else -> "Manuell"
        }
        val timeRangeText = when {
            isSd -> DateTimeUtils.formatUnsignedHoursMinutes(entry.grossMinutes, " h")
            entry.startTimeMinutes != null && entry.endTimeMinutes != null ->
                "${DateTimeUtils.formatMinutesOfDay(entry.startTimeMinutes)}–${DateTimeUtils.formatMinutesOfDay(entry.endTimeMinutes)}"
            else -> DateTimeUtils.formatUnsignedHoursMinutes(entry.grossMinutes, " h")
        }
        val breakText = if (!isSd && entry.breakMinutes > 0) "${entry.breakMinutes} Min." else "–"
        val signedText = DateTimeUtils.formatSignedHoursMinutes(entry.signedMinutes, " h")
        val noteLines = wrapText(entry.note.ifBlank { "–" }, notePaint, 180f).take(3)
        val rowHeight = (16f + (noteLines.size - 1) * 12f).coerceAtLeast(24f) + 6f

        return TableRowModel(
            dateText = dateText,
            typeText = typeText,
            timeRangeText = timeRangeText,
            breakText = breakText,
            signedText = signedText,
            noteLines = noteLines,
            isSd = isSd,
            rowHeight = rowHeight
        )
    }

    private fun paginateRows(
        rows: List<TableRowModel>,
        hasProfile: Boolean
    ): List<List<TableRowModel>> {
        if (rows.isEmpty()) return listOf(emptyList())

        val result = mutableListOf<List<TableRowModel>>()
        var currentList = mutableListOf<TableRowModel>()
        val firstPageTopOffset = if (hasProfile) 308f else 266f
        var availableHeight = PAGE_HEIGHT - MARGIN_BOTTOM - firstPageTopOffset
        var usedHeight = 0f

        for (row in rows) {
            if (currentList.isNotEmpty() && usedHeight + row.rowHeight > availableHeight) {
                result.add(currentList)
                currentList = mutableListOf()
                usedHeight = 0f
                availableHeight = PAGE_HEIGHT - MARGIN_BOTTOM - 108f // Subsequent pages space
            }
            currentList.add(row)
            usedHeight += row.rowHeight
        }
        result.add(currentList)
        return result
    }

    private fun drawFirstPageHeaderAndSummary(
        canvas: Canvas,
        data: ReportPdfData,
        paints: PdfPaints
    ): Float {
        // Top Header Band
        val headerRect = RectF(MARGIN_H, 32f, PAGE_WIDTH - MARGIN_H, 108f)
        canvas.drawRoundRect(headerRect, 10f, 10f, paints.headerFill)

        canvas.drawText("ZeitKonto", MARGIN_H + 18f, 62f, paints.headerTitle)

        val subtitlePrefix = when (data.scope) {
            PdfReportScope.MONTH -> "Monatsübersicht"
            PdfReportScope.YEAR -> "Jahresübersicht"
            PdfReportScope.ALL -> "Gesamtübersicht"
        }
        val subtitleText = truncateToWidth(
            "$subtitlePrefix · ${data.periodLabel}",
            paints.headerSubtitle,
            CONTENT_WIDTH - 190f
        )
        canvas.drawText(subtitleText, MARGIN_H + 18f, 84f, paints.headerSubtitle)

        val dateLabel = "Erstellt am ${DateTimeUtils.formatDateTimeGerman(data.generatedAtMillis)}"
        val dateWidth = paints.headerMeta.measureText(dateLabel)
        canvas.drawText(dateLabel, PAGE_WIDTH - MARGIN_H - 18f - dateWidth, 62f, paints.headerMeta)

        val badgeLabel = "Rein lokale Zeiterfassung"
        val badgeWidth = paints.headerMeta.measureText(badgeLabel)
        canvas.drawText(badgeLabel, PAGE_WIDTH - MARGIN_H - 18f - badgeWidth, 82f, paints.headerMeta)

        // Optional User Profile Metadata Band
        val kpiTop = if (data.userProfile.hasAnyData) {
            drawProfileBand(canvas, data.userProfile, topY = 116f, paints = paints)
            162f
        } else {
            122f
        }

        // 4 KPI Cards
        val kpiHeight = 76f
        val gap = 8f
        val cardWidth = (CONTENT_WIDTH - gap * 3) / 4f

        val workLabel = when (data.scope) {
            PdfReportScope.MONTH -> "Arbeitszeit (Monat)"
            PdfReportScope.YEAR -> "Arbeitszeit (Jahr)"
            PdfReportScope.ALL -> "Arbeitszeit (Gesamt)"
        }
        val sdLabel = when (data.scope) {
            PdfReportScope.MONTH -> "SD gebucht (Monat)"
            PdfReportScope.YEAR -> "SD gebucht (Jahr)"
            PdfReportScope.ALL -> "SD gebucht (Gesamt)"
        }

        drawKpiBox(
            canvas = canvas,
            left = MARGIN_H,
            top = kpiTop,
            width = cardWidth,
            height = kpiHeight,
            label = workLabel,
            value = DateTimeUtils.formatSignedHoursMinutes(data.periodWorkMinutes, " h"),
            subValue = DateTimeUtils.formatDecimalHoursGerman(data.periodWorkMinutes),
            valueColor = colorWork,
            paints = paints
        )

        drawKpiBox(
            canvas = canvas,
            left = MARGIN_H + (cardWidth + gap),
            top = kpiTop,
            width = cardWidth,
            height = kpiHeight,
            label = sdLabel,
            value = if (data.periodSdMinutes > 0) {
                DateTimeUtils.formatSignedHoursMinutes(-data.periodSdMinutes, " h")
            } else {
                "0:00 h"
            },
            subValue = DateTimeUtils.formatDecimalHoursGerman(data.periodSdMinutes),
            valueColor = if (data.periodSdMinutes > 0) colorSd else colorMutedText,
            paints = paints
        )

        if (data.scope == PdfReportScope.ALL) {
            val workCount = data.entries.count { it.entryType == EntryType.WORK }
            val sdCount = data.entries.count { it.entryType == EntryType.SD_BOOKING }
            drawKpiBox(
                canvas = canvas,
                left = MARGIN_H + (cardWidth + gap) * 2,
                top = kpiTop,
                width = cardWidth,
                height = kpiHeight,
                label = "Buchungen",
                value = "${data.entries.size}",
                subValue = "$workCount Arbeit · $sdCount SD",
                valueColor = colorSlateText,
                paints = paints
            )
        } else {
            val netLabel = when (data.scope) {
                PdfReportScope.MONTH -> "Monatssaldo"
                PdfReportScope.YEAR -> "Jahressaldo"
                PdfReportScope.ALL -> "Gesamtsaldo"
            }
            drawKpiBox(
                canvas = canvas,
                left = MARGIN_H + (cardWidth + gap) * 2,
                top = kpiTop,
                width = cardWidth,
                height = kpiHeight,
                label = netLabel,
                value = DateTimeUtils.formatSignedHoursMinutes(data.periodNetMinutes, " h"),
                subValue = DateTimeUtils.formatDecimalHoursGerman(data.periodNetMinutes, includeSign = true),
                valueColor = if (data.periodNetMinutes >= 0) colorPrimary else colorSd,
                paints = paints
            )
        }

        val totalSub = if (data.cumulativeBalanceAtPeriodEnd != data.currentTotalBalance) {
            "Aktuell: ${DateTimeUtils.formatSignedHoursMinutes(data.currentTotalBalance, " h")}"
        } else {
            DateTimeUtils.formatDecimalHoursGerman(data.cumulativeBalanceAtPeriodEnd, includeSign = true)
        }
        drawKpiBox(
            canvas = canvas,
            left = MARGIN_H + (cardWidth + gap) * 3,
            top = kpiTop,
            width = cardWidth,
            height = kpiHeight,
            label = "Gesamtsaldo",
            value = DateTimeUtils.formatSignedHoursMinutes(data.cumulativeBalanceAtPeriodEnd, " h"),
            subValue = totalSub,
            valueColor = colorPrimary,
            highlight = true,
            paints = paints
        )

        // Section Heading
        val sectionY = kpiTop + kpiHeight + 26f
        canvas.drawText(
            "Einzelbuchungen (${data.entries.size})",
            MARGIN_H,
            sectionY,
            paints.sectionHeading
        )

        return sectionY + 12f
    }

    private fun drawProfileBand(
        canvas: Canvas,
        profile: UserProfile,
        topY: Float,
        paints: PdfPaints
    ) {
        val fields = buildList {
            if (profile.name.isNotBlank()) add("NAME" to profile.name.trim())
            if (profile.company.isNotBlank()) add("UNTERNEHMEN" to profile.company.trim())
            if (profile.department.isNotBlank()) add("ABTEILUNG" to profile.department.trim())
        }
        if (fields.isEmpty()) return

        val bandHeight = 36f
        val rect = RectF(MARGIN_H, topY, PAGE_WIDTH - MARGIN_H, topY + bandHeight)
        canvas.drawRoundRect(rect, 7f, 7f, paints.altRowFill)
        canvas.drawRoundRect(rect, 7f, 7f, paints.kpiStroke)

        val colWidth = CONTENT_WIDTH / fields.size
        fields.forEachIndexed { index, (label, value) ->
            val colLeft = MARGIN_H + index * colWidth
            if (index > 0) {
                canvas.drawLine(
                    colLeft,
                    topY + 7f,
                    colLeft,
                    topY + bandHeight - 7f,
                    paints.borderLine
                )
            }
            val textMaxWidth = (colWidth - 20f).coerceAtLeast(40f)
            canvas.drawText(label, colLeft + 10f, topY + 13f, paints.profileLabel)
            canvas.drawText(
                truncateToWidth(value, paints.profileValue, textMaxWidth),
                colLeft + 10f,
                topY + 28f,
                paints.profileValue
            )
        }
    }

    private fun drawContinuationHeader(
        canvas: Canvas,
        data: ReportPdfData,
        paints: PdfPaints
    ): Float {
        val scopeLabel = when (data.scope) {
            PdfReportScope.MONTH -> "Monatsübersicht ${data.periodLabel}"
            PdfReportScope.YEAR -> "Jahresübersicht ${data.periodLabel}"
            PdfReportScope.ALL -> "Gesamtübersicht"
        }
        val profilePart = data.userProfile.name.trim().takeIf { it.isNotEmpty() }?.let { " · $it" }.orEmpty()
        val headerText = truncateToWidth(
            "ZeitKonto · $scopeLabel$profilePart (Fortsetzung)",
            paints.sectionHeading,
            CONTENT_WIDTH
        )
        canvas.drawText(headerText, MARGIN_H, 52f, paints.sectionHeading)
        canvas.drawLine(MARGIN_H, 62f, PAGE_WIDTH - MARGIN_H, 62f, paints.borderLine)
        return 76f
    }

    private fun drawKpiBox(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        label: String,
        value: String,
        subValue: String,
        valueColor: Int,
        highlight: Boolean = false,
        paints: PdfPaints
    ) {
        val rect = RectF(left, top, left + width, top + height)
        canvas.drawRoundRect(
            rect,
            8f,
            8f,
            if (highlight) paints.kpiHighlightFill else paints.kpiFill
        )
        canvas.drawRoundRect(rect, 8f, 8f, paints.kpiStroke)

        val maxTextWidth = (width - 18f).coerceAtLeast(40f)
        canvas.drawText(
            truncateToWidth(label, paints.kpiLabel, maxTextWidth),
            left + 10f,
            top + 19f,
            paints.kpiLabel
        )

        val valuePaint = Paint(paints.kpiValue).apply { color = valueColor }
        canvas.drawText(
            truncateToWidth(value, valuePaint, maxTextWidth),
            left + 10f,
            top + 44f,
            valuePaint
        )

        canvas.drawText(
            truncateToWidth(subValue, paints.kpiSub, maxTextWidth),
            left + 10f,
            top + 62f,
            paints.kpiSub
        )
    }

    private fun drawTableHeader(canvas: Canvas, topY: Float, paints: PdfPaints): Float {
        val headerHeight = 24f
        val rect = RectF(MARGIN_H, topY, PAGE_WIDTH - MARGIN_H, topY + headerHeight)
        canvas.drawRect(rect, paints.tableHeaderFill)

        val textY = topY + 16f
        canvas.drawText("Datum", colX(0), textY, paints.tableHeaderText)
        canvas.drawText("Typ", colX(1), textY, paints.tableHeaderText)
        canvas.drawText("Zeit / Brutto", colX(2), textY, paints.tableHeaderText)
        canvas.drawText("Pause", colX(3), textY, paints.tableHeaderText)
        canvas.drawText("Netto", colX(4), textY, paints.tableHeaderText)
        canvas.drawText("Notiz", colX(5), textY, paints.tableHeaderText)

        return topY + headerHeight
    }

    private fun drawTableRow(
        canvas: Canvas,
        topY: Float,
        row: TableRowModel,
        isAlt: Boolean,
        paints: PdfPaints
    ): Float {
        val rect = RectF(MARGIN_H, topY, PAGE_WIDTH - MARGIN_H, topY + row.rowHeight)
        when {
            row.isSd -> canvas.drawRect(rect, paints.sdRowFill)
            isAlt -> canvas.drawRect(rect, paints.altRowFill)
        }
        canvas.drawLine(MARGIN_H, topY + row.rowHeight, PAGE_WIDTH - MARGIN_H, topY + row.rowHeight, paints.borderLine)

        val baseTextY = topY + 16f
        canvas.drawText(row.dateText, colX(0), baseTextY, paints.cellBody)
        canvas.drawText(
            row.typeText,
            colX(1),
            baseTextY,
            if (row.isSd) paints.cellSdBold else paints.cellBody
        )
        canvas.drawText(row.timeRangeText, colX(2), baseTextY, paints.cellBody)
        canvas.drawText(row.breakText, colX(3), baseTextY, paints.cellMuted)
        canvas.drawText(
            row.signedText,
            colX(4),
            baseTextY,
            if (row.isSd) paints.cellSdBold else paints.cellWorkBold
        )

        var noteY = baseTextY
        row.noteLines.forEach { line ->
            canvas.drawText(line, colX(5), noteY, paints.cellBody)
            noteY += 12f
        }

        return topY + row.rowHeight
    }

    private fun drawEmptyTableMessage(
        canvas: Canvas,
        topY: Float,
        scope: PdfReportScope,
        paints: PdfPaints
    ) {
        val message = when (scope) {
            PdfReportScope.MONTH -> "Keine Arbeitszeit- oder SD-Buchungen in diesem Monat vorhanden."
            PdfReportScope.YEAR -> "Keine Arbeitszeit- oder SD-Buchungen in diesem Jahr vorhanden."
            PdfReportScope.ALL -> "Noch keine Arbeitszeit- oder SD-Buchungen vorhanden."
        }
        canvas.drawText(
            message,
            MARGIN_H + 8f,
            topY + 26f,
            paints.cellMuted
        )
    }

    private fun drawFooter(
        canvas: Canvas,
        pageNumber: Int,
        totalPages: Int,
        scope: PdfReportScope,
        generatedAtMillis: Long,
        paints: PdfPaints
    ) {
        val lineY = PAGE_HEIGHT - 34f
        canvas.drawLine(MARGIN_H, lineY, PAGE_WIDTH - MARGIN_H, lineY, paints.borderLine)

        val scopeFooter = when (scope) {
            PdfReportScope.MONTH -> "Monatlicher Nachweis"
            PdfReportScope.YEAR -> "Jährlicher Nachweis"
            PdfReportScope.ALL -> "Gesamtnachweis"
        }
        val leftFooter = "ZeitKonto · $scopeFooter (${DateTimeUtils.formatDateTimeGerman(generatedAtMillis)})"
        canvas.drawText(leftFooter, MARGIN_H, PAGE_HEIGHT - 18f, paints.footer)

        val rightFooter = "Seite $pageNumber / $totalPages"
        val rightWidth = paints.footer.measureText(rightFooter)
        canvas.drawText(rightFooter, PAGE_WIDTH - MARGIN_H - rightWidth, PAGE_HEIGHT - 18f, paints.footer)
    }

    private fun colX(index: Int): Float = when (index) {
        0 -> MARGIN_H + 6f       // Datum (~64pt)
        1 -> MARGIN_H + 74f      // Typ (~68pt)
        2 -> MARGIN_H + 146f     // Zeit / Brutto (~78pt)
        3 -> MARGIN_H + 226f     // Pause (~48pt)
        4 -> MARGIN_H + 278f     // Netto (~60pt)
        else -> MARGIN_H + 340f  // Notiz (~183pt)
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val words = text.replace("\n", " ").split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return listOf("–")

        val lines = mutableListOf<String>()
        var currentLine = StringBuilder()

        for (word in words) {
            val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
            if (paint.measureText(candidate) <= maxWidth) {
                currentLine = StringBuilder(candidate)
            } else {
                if (currentLine.isNotEmpty()) {
                    lines.add(currentLine.toString())
                }
                currentLine = StringBuilder(truncateToWidth(word, paint, maxWidth))
            }
        }
        if (currentLine.isNotEmpty()) {
            lines.add(currentLine.toString())
        }
        return lines
    }

    private fun truncateToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }

    private class PdfPaints {
        val headerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            style = Paint.Style.FILL
        }
        val headerTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val headerSubtitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DBEAFE")
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val headerMeta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val profileLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMutedText
            textSize = 7.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val profileValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorSlateText
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val kpiFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val kpiHighlightFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimarySoft
            style = Paint.Style.FILL
        }
        val kpiStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorBorder
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val kpiLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMutedText
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val kpiValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorSlateText
            textSize = 14.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val kpiSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMutedText
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val sectionHeading = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorSlateText
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tableHeaderFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E2E8F0")
            style = Paint.Style.FILL
        }
        val tableHeaderText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorPrimary
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val altRowFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorRowAlt
            style = Paint.Style.FILL
        }
        val sdRowFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorSdRow
            style = Paint.Style.FILL
        }
        val borderLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorBorder
            strokeWidth = 0.6f
        }
        val cellBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorSlateText
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val cellMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMutedText
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val cellWorkBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorWork
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cellSdBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorSd
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val footer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorMutedText
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }
}
