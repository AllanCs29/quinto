package com.example.routineapp.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.provider.MediaStore
import com.example.routineapp.data.RoutineItem
import java.io.OutputStream
import java.time.LocalDate

object PdfExporter {
    fun exportToday(ctx: Context, items: List<RoutineItem>): Boolean {
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4-ish
        val page = pdf.startPage(pageInfo)
        val c: Canvas = page.canvas
        val p = Paint().apply { textSize = 14f }
        var y = 40f
        p.isFakeBoldText = true
        c.drawText("RoutineApp - " + LocalDate.now().toString(), 40f, y, p)
        p.isFakeBoldText = false
        y += 20f
        items.forEachIndexed { i, it ->
            val line = "${it.time ?: "—"}  ${it.title}"
            c.drawText(line, 40f, y, p)
            y += 18f
        }
        pdf.finishPage(page)

        val filename = "Routine_${LocalDate.now()}.pdf"
        val resolver = ctx.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, filename)
            put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
        }
        val uri = if (Build.VERSION.SDK_INT >= 29) {
            resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
        } else {
            resolver.insert(MediaStore.Files.getContentUri("external"), contentValues)
        } ?: return false

        resolver.openOutputStream(uri)?.use { out ->
            pdf.writeTo(out)
        } ?: return false
        pdf.close()
        return true
    }
}
