package com.kuzeai.galeriatelegram

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Junta las fotos elegidas en un PDF (una por página) dentro de Descargas. */
internal suspend fun crearPdf(ctx: Context, items: List<ItemGaleria>) {
    val c = TelegramAuth.cliente
    val fotos = items.filter { !it.esVideo && it.partes == null }
    var ok = false
    if (Build.VERSION.SDK_INT >= 29 && c != null && fotos.isNotEmpty()) {
        Toast.makeText(ctx, txt(R.string.s_docs_pdf_working), Toast.LENGTH_SHORT).show()
        val rutas = fotos.map { bajarArchivo(c, it.archivoId) {} }
        ok = rutas.all { it != null } && withContext(Dispatchers.IO) {
            val pdf = PdfDocument()
            try {
                rutas.forEachIndexed { i, ruta -> agregarPagina(pdf, ruta!!, i + 1) }
                val datos = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "Documentos_${System.currentTimeMillis()}.pdf")
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/TeleGalería")
                }
                val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, datos)!!
                ctx.contentResolver.openOutputStream(uri)!!.use { pdf.writeTo(it) }
                true
            } catch (e: Exception) {
                false
            } finally {
                pdf.close()
            }
        }
    }
    Toast.makeText(ctx, txt(if (ok) R.string.s_docs_pdf_ok else R.string.s_docs_pdf_fail), Toast.LENGTH_LONG).show()
}

private fun agregarPagina(pdf: PdfDocument, ruta: String, numero: Int) {
    val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(ruta, medidas)
    var reducir = 1
    while (maxOf(medidas.outWidth, medidas.outHeight) / reducir > 2400) reducir *= 2
    var b = BitmapFactory.decodeFile(ruta, BitmapFactory.Options().apply { inSampleSize = reducir })
    // Las fotos de cámara guardan el giro aparte
    val giro = when (ExifInterface(ruta).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    if (giro != 0f) {
        b = android.graphics.Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postRotate(giro) }, true)
    }
    val ancho = 595
    val alto = (ancho.toLong() * b.height / b.width).toInt()
    val pagina = pdf.startPage(PdfDocument.PageInfo.Builder(ancho, alto, numero).create())
    pagina.canvas.drawBitmap(b, null, Rect(0, 0, ancho, alto), null)
    pdf.finishPage(pagina)
    b.recycle()
}
