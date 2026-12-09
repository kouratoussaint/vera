package com.fasosoft.vera.vehicle

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.fasosoft.vera.feature.assistant.pro.GarageReport
import java.io.OutputStream

/**
 * Met le rapport garagiste (F29) en page A4, noir sur blanc, avec les outils d'Android : aucune
 * bibliothèque en plus. Les lignes trop longues passent à la ligne, les pages s'ajoutent seules.
 */
class ReportPdf(private val report: GarageReport) {
    private val document = PdfDocument()
    private val title = paint(TITLE_SIZE, bold = true)
    private val heading = paint(HEADING_SIZE, bold = true)
    private val body = paint(BODY_SIZE, bold = false)
    private val small = paint(SMALL_SIZE, bold = false).apply { color = Color.DKGRAY }
    private var page: PdfDocument.Page? = null
    private var y = 0f

    fun write(output: OutputStream) {
        try {
            text(report.title, title, TITLE_SIZE * LINE_SPACING)
            report.sections.forEach { section ->
                y += SECTION_GAP
                text(section.title, heading, HEADING_SIZE * LINE_SPACING)
                section.lines.forEach { text(it, body, BODY_SIZE * LINE_SPACING) }
            }
            y += SECTION_GAP
            text(report.footer, small, SMALL_SIZE * LINE_SPACING)
            page?.let(document::finishPage)
            document.writeTo(output)
        } finally {
            document.close()
        }
    }

    private fun text(value: String, paint: Paint, lineHeight: Float) {
        wrap(value, paint).forEach { line ->
            val canvas = ensureRoom(lineHeight)
            y += lineHeight
            canvas.drawText(line, MARGIN, y, paint)
        }
    }

    private fun ensureRoom(lineHeight: Float): android.graphics.Canvas {
        val current = page
        if (current != null && y + lineHeight <= PAGE_HEIGHT - MARGIN) return current.canvas
        current?.let(document::finishPage)
        val number = document.pages.size + 1
        val next = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, number).create())
        page = next
        y = MARGIN
        return next.canvas
    }

    /** Coupe aux espaces pour tenir dans la largeur de la page. */
    private fun wrap(value: String, paint: Paint): List<String> {
        val width = PAGE_WIDTH - 2 * MARGIN
        val lines = mutableListOf<String>()
        var line = ""
        value.split(' ').forEach { word ->
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) <= width || line.isEmpty()) {
                line = candidate
            } else {
                lines += line
                line = word
            }
        }
        lines += line
        return lines
    }

    private companion object {
        /** A4 en points (1/72 de pouce). */
        const val PAGE_WIDTH = 595
        const val PAGE_HEIGHT = 842
        const val MARGIN = 48f
        const val TITLE_SIZE = 18f
        const val HEADING_SIZE = 13f
        const val BODY_SIZE = 10.5f
        const val SMALL_SIZE = 9f
        const val LINE_SPACING = 1.4f
        const val SECTION_GAP = 10f

        fun paint(size: Float, bold: Boolean) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = size
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
    }
}
