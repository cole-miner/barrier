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
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.ceil

/** Physical print sizes offered to the user (edge length of the QR code itself). */
enum class PrintSize(val cm: Float, val label: String) {
    SMALL(3f, "Small: 3 cm (1.2\")"),
    MEDIUM(5f, "Medium: 5 cm (2\")"),
    LARGE(8f, "Large: 8 cm (3.1\")"),
    EXTRA_LARGE(12f, "Extra large: 12 cm (4.7\")"),
}

/**
 * Prints Barrier QR codes at an exact physical size, whatever paper is chosen.
 * Several codes are laid out in a grid, flowing onto extra pages if needed.
 *
 * Android printing works through a PrintDocumentAdapter: the print dialog calls
 * onLayout (e.g. when you change paper size) and then onWrite, where we draw
 * the pages into a PDF. PDF coordinates are in points (1/72 inch), which is what
 * lets us hit an exact size in centimetres.
 */
object QrPrinter {

    fun print(context: Context, actions: List<TriggerAction>, size: PrintSize) {
        val jobName = "Barrier " + actions.joinToString(" + ") { it.title } + " QR"
        context.getSystemService(PrintManager::class.java)
            .print(jobName, Adapter(context, actions, size), PrintAttributes.Builder().build())
    }

    /** Where each code goes on the paper; all values in points. */
    private class Layout(private val pageWidth: Float, pageHeight: Float, val qrSize: Float) {
        val titleSize = (qrSize * 0.09f).coerceIn(7f, 28f) // caption scales with the code
        val pad = titleSize * 0.5f                           // inside the dashed cut line
        val cellWidth = qrSize + 2 * pad
        val cellHeight = qrSize + titleSize * 2f + 2 * pad   // code + two caption lines

        val columns = fit(pageWidth, cellWidth)
        val rows = fit(pageHeight, cellHeight)
        val perPage = columns * rows

        fun pageCount(codes: Int) = ceil(codes / perPage.toFloat()).toInt().coerceAtLeast(1)

        /**
         * Top-left corner of the QR code itself (inside its cell) for slot [i] on a
         * page holding [count] codes. The grid is centred on the columns actually used.
         */
        fun qrOrigin(i: Int, count: Int): Pair<Float, Float> {
            val usedColumns = minOf(columns, count)
            val gridLeft = (pageWidth - (usedColumns * cellWidth + (usedColumns - 1) * GAP)) / 2f
            val col = i % columns
            val row = i / columns
            return Pair(
                gridLeft + col * (cellWidth + GAP) + pad,
                MARGIN + row * (cellHeight + GAP) + pad,
            )
        }

        private fun fit(available: Float, cell: Float) =
            ((available - 2 * MARGIN + GAP) / (cell + GAP)).toInt().coerceAtLeast(1)

        companion object {
            fun forPage(width: Float, height: Float, size: PrintSize): Layout {
                val qrSize = minOf(size.cm * 72f / 2.54f, width - 2 * MARGIN - 20f)
                return Layout(width, height, qrSize)
            }

            const val MARGIN = 36f // 0.5 inch around the page
            const val GAP = 18f    // 0.25 inch between cut lines
        }
    }

    private class Adapter(
        private val context: Context,
        private val actions: List<TriggerAction>,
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
            // Paper size comes in mils (1/1000 inch); convert to points.
            val media = newAttributes.mediaSize ?: PrintAttributes.MediaSize.NA_LETTER
            val layout = Layout.forPage(media.widthMils * 0.072f, media.heightMils * 0.072f, size)

            val info = PrintDocumentInfo.Builder("barrier-qr.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(layout.pageCount(actions.size))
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
                var pageIndex = 0
                var layout: Layout? = null
                var remaining = actions
                while (remaining.isNotEmpty()) {
                    val page = pdf.startPage(pageIndex++)
                    val l = layout ?: Layout.forPage(
                        page.info.pageWidth.toFloat(), page.info.pageHeight.toFloat(), size,
                    ).also { layout = it }
                    val onThisPage = remaining.take(l.perPage)
                    onThisPage.forEachIndexed { slot, action ->
                        val (x, y) = l.qrOrigin(slot, onThisPage.size)
                        drawCode(page.canvas, action, x, y, l)
                    }
                    pdf.finishPage(page)
                    remaining = remaining.drop(l.perPage)
                }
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

        /** One QR code with its caption and a dashed cut-out border, QR top-left at ([left], [top]). */
        private fun drawCode(canvas: Canvas, action: TriggerAction, left: Float, top: Float, l: Layout) {
            // Vector QR: one matrix cell per module, each dark one drawn as a rectangle.
            val matrix = QrCodes.encode(action.uri)
            val module = l.qrSize / matrix.width
            for (y in 0 until matrix.height) {
                for (x in 0 until matrix.width) {
                    if (matrix[x, y]) {
                        canvas.drawRect(
                            left + x * module, top + y * module,
                            left + (x + 1) * module, top + (y + 1) * module,
                            BLACK,
                        )
                    }
                }
            }

            val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = l.titleSize
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
            }
            val subtitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = l.titleSize * 0.6f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.MONOSPACE
            }
            val centerX = left + l.qrSize / 2f
            val titleBaseline = top + l.qrSize + l.titleSize * 1.1f
            val subtitleBaseline = titleBaseline + l.titleSize * 0.9f
            canvas.drawText("Barrier · ${action.title}", centerX, titleBaseline, title)
            canvas.drawText(action.uri, centerX, subtitleBaseline, subtitle)

            canvas.drawRect(
                left - l.pad, top - l.pad,
                left + l.qrSize + l.pad, top - l.pad + l.cellHeight,
                CUT_LINE,
            )
        }
    }

    private val BLACK = Paint().apply { color = Color.BLACK; style = Paint.Style.FILL }
    private val CUT_LINE = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.LTGRAY
        style = Paint.Style.STROKE
        strokeWidth = 0.75f
        pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
    }
}
