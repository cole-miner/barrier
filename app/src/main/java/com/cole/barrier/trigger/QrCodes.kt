package com.cole.barrier.trigger

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Generates Barrier QR codes for the screen and the share sheet (printing: see QrPrinter). */
object QrCodes {

    /**
     * ZXing turns text into a BitMatrix: a grid of black/white cells. With
     * [sizePx] = 0 you get one cell per QR module (used for vector printing).
     */
    fun encode(content: String, sizePx: Int = 0): BitMatrix = QRCodeWriter().encode(
        content,
        BarcodeFormat.QR_CODE,
        sizePx,
        sizePx,
        mapOf(EncodeHintType.MARGIN to 2), // the blank "quiet zone" border scanners need
    )

    fun qrBitmap(content: String, sizePx: Int): Bitmap {
        val matrix = encode(content, sizePx)
        val pixels = IntArray(sizePx * sizePx) { i ->
            if (matrix[i % sizePx, i / sizePx]) Color.BLACK else Color.WHITE
        }
        return Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
    }

    /**
     * QR code plus a caption ("Barrier · Lock" and the URI) underneath,
     * so a printed sheet makes clear which code does what.
     */
    fun printableBitmap(action: TriggerAction): Bitmap {
        val qrSize = 900
        val captionHeight = 220
        val result = createBitmap(qrSize, qrSize + captionHeight)
        val canvas = Canvas(result)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(qrBitmap(action.uri, qrSize), 0f, 0f, null)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 72f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 40f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText("Barrier · ${action.title}", qrSize / 2f, qrSize + 90f, titlePaint)
        canvas.drawText(action.uri, qrSize / 2f, qrSize + 160f, subtitlePaint)
        return result
    }

    /**
     * Saves the printable PNG to our cache folder and opens the Android share
     * sheet (save to Photos/Drive, send to yourself, etc.).
     *
     * Other apps can't read our private files directly, so we hand them a
     * temporary content:// link via FileProvider (configured in the manifest
     * and res/xml/file_paths.xml) plus a one-off read permission.
     */
    suspend fun share(context: Context, action: TriggerAction) {
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "qr").apply { mkdirs() }
            File(dir, "barrier-${action.name.lowercase()}.png").also { f ->
                f.outputStream().use { printableBitmap(action).compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri) // lets the share sheet show a preview
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Barrier ${action.title} QR code"))
    }
}
