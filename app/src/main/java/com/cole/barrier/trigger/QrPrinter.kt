package com.cole.barrier.trigger

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.FileOutputStream
import java.io.IOException

/** Physical print sizes offered to the user (edge length of the QR code itself). */
enum class PrintSize(val cm: Float, val label: String) {
    SMALL(3f, "Small: 3 cm (1.2\")"),
    MEDIUM(5f, "Medium: 5 cm (2\")"),
    LARGE(8f, "Large: 8 cm (3.1\")"),
    EXTRA_LARGE(12f, "Extra large: 12 cm (4.7\")"),
}

/**
 * Prints a Barrier QR code at an exact physical size, whatever paper is chosen.
 *
 * Android printing works through a PrintDocumentAdapter: the print dialog calls
 * onLayout (e.g. when you change paper size) and then onWrite, where we draw
 * the page into a PDF. PDF coordinates are in points (1/72 inch), which is what
 * lets us hit an exact size in centimetres.
 */
object QrPrinter {

    fun print(context: Context, action: TriggerAction, size: PrintSize) {
        val printManager = context.getSystemService(PrintManager::class.java)
        printManager.print(
            "Barrier ${action.title} QR code",
            Adapter(context, action, size),
            PrintAttributes.Builder().build(),
        )
    }

    private class Adapter(
        private val context: Context,
        private val action: TriggerAction,
        private val size: PrintSize,
    ) : PrintDocumentAdapter() {

        private var attributes: PrintAttributes? = null

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?,
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            attributes = newAttributes
            val info = PrintDocumentInfo.Builder("barrier-${action.name.lowercase()}.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(1)
                .build()
            callback.onLayoutFinished(info, newAttributes != oldAttributes)
        }

        override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback,
        ) {
            val pdf = PrintedPdfDocument(context, attributes ?: return callback.onWriteFailed("No page layout"))
            try {
                val page = pdf.startPage(0)
                drawPage(page.canvas, page.info.pageWidth.toFloat())
                pdf.finishPage(page)
                if (cancellationSignal?.isCanceled == true) {
                    callback.onWriteCancelled()
                    return
                }
                FileOutputStream(destination.fileDescriptor).use { pdf.writeTo(it) }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: IOException) {
                callback.onWriteFailed(e.message)
            } finally {
                pdf.close()
            }
        }

        /** Draws one QR (centred near the top) with caption and a dashed cut-out border. */
        private fun drawPage(canvas: Canvas, pageWidth: Float) {
            val pointsPerCm = 72f / 2.54f
            val qrSize = minOf(size.cm * pointsPerCm, pageWidth - 72f) // keep ≥ 0.5" side margins
            val left = (pageWidth - qrSize) / 2f
            val top = 72f // 1 inch from the top edge

            // Vector QR: encode at size 0 so ZXing returns one matrix cell per
            // module, then draw each dark module as a rectangle.
            val matrix = QRCodeWriter().encode(
                action.uri, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 2),
            )
            val module = qrSize / matrix.width
            val black = Paint().apply { color = Color.BLACK; style = Paint.Style.FILL }
            for (y in 0 until matrix.height) {
                for (x in 0 until matrix.width) {
                    if (matrix[x, y]) {
                        canvas.drawRect(
                            left + x * module, top + y * module,
                            left + (x + 1) * module, top + (y + 1) * module,
                            black,
                        )
                    }
                }
            }

            // Caption scales with the code so small stickers stay proportional.
            val titleSize = (qrSize * 0.09f).coerceIn(7f, 28f)
            val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = titleSize
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
            }
            val subtitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = titleSize * 0.6f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.MONOSPACE
            }
            val centerX = pageWidth / 2f
            val titleBaseline = top + qrSize + titleSize * 1.1f
            val subtitleBaseline = titleBaseline + titleSize * 0.9f
            canvas.drawText("Barrier · ${action.title}", centerX, titleBaseline, title)
            canvas.drawText(action.uri, centerX, subtitleBaseline, subtitle)

            // Light dashed border to cut along.
            val pad = titleSize * 0.5f
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.LTGRAY
                style = Paint.Style.STROKE
                strokeWidth = 0.75f
                pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
            }
            canvas.drawRect(left - pad, top - pad, left + qrSize + pad, subtitleBaseline + pad, border)
        }
    }
}
