package com.kuzeai.galeriatelegram

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

/** Decide qué fotos son documentos leyendo su texto (ML Kit, en el celular). Cada foto se lee una vez.
 *  Orden: lo leído al subir, el archivo del celular, la miniatura para descartar y, solo si tiene texto y hay WiFi, la original. */
object Documentos {
    val version = MutableStateFlow(0)

    /** Fotos que faltan por leer. */
    val pendientes = MutableStateFlow(0)

    private val resultados = ConcurrentHashMap<String, Boolean>() // por id o por "nombre:tamaño"
    private val candado = Mutex()
    private val lector by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private val claves = listOf(
        "documento nacional", "identidad", "identity", "cedula", "pasaporte", "passport",
        "licencia de conduc", "driver license", "driving licence", "factura", "recibo",
        "certificado", "certifica que", "registraduria", "fecha de nacimiento", "date of birth", "<<<"
    )

    private fun archivo(ctx: Context) = File(ctx.filesDir, "documentos1.txt")

    private fun cargar(ctx: Context) {
        val f = archivo(ctx)
        if (resultados.isNotEmpty() || !f.exists()) return
        f.forEachLine { l ->
            resultados[l.substringBeforeLast('|')] = l.endsWith("|1")
        }
    }

    private fun anotar(ctx: Context, clave: String, si: Boolean) {
        resultados[clave] = si
        archivo(ctx).appendText("$clave|${if (si) 1 else 0}\n")
    }

    /** Añade a la copia del canal lo ya revisado, para no repetirlo al reinstalar. */
    fun agregarACopia(ctx: Context, json: String): String {
        cargar(ctx)
        if (resultados.isEmpty()) return json
        val o = org.json.JSONObject(json)
        for ((campo, valor) in listOf("docs_si" to true, "docs_no" to false)) {
            val a = org.json.JSONArray()
            resultados.filterValues { it == valor }.keys.sorted().forEach { a.put(it) }
            o.put(campo, a)
        }
        return o.toString()
    }

    fun restaurarDeCopia(ctx: Context, json: String) {
        try {
            cargar(ctx)
            val o = org.json.JSONObject(json)
            for ((campo, valor) in listOf("docs_si" to true, "docs_no" to false)) {
                val a = o.optJSONArray(campo) ?: continue
                for (i in 0 until a.length()) {
                    val clave = a.getString(i)
                    if (!resultados.containsKey(clave)) anotar(ctx, clave, valor)
                }
            }
            version.value++
        } catch (e: Exception) {
        }
    }

    private fun resultado(x: ItemGaleria) = resultados[x.id.toString()] ?: resultados["${x.nombre}:${x.tamano}"]

    /** Se llama al subir: la foto aún está en el celular y no hay que descargar nada después. */
    suspend fun alSubir(ctx: Context, ruta: String, nombre: String) {
        if (Portada.esVideo(nombre)) return
        try {
            cargar(ctx)
            val b = abrir(ruta) ?: return
            val si = leer(b) ?: return
            anotar(ctx, "$nombre:${File(ruta).length()}", si)
            version.value++
        } catch (e: Exception) {
        }
    }

    private fun abrir(ruta: String): Bitmap? {
        val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(ruta, medidas)
        var reducir = 1
        while (maxOf(medidas.outWidth, medidas.outHeight) / reducir > 2400) reducir *= 2
        return BitmapFactory.decodeFile(ruta, BitmapFactory.Options().apply { inSampleSize = reducir })
    }

    /** La foto en el celular, si todavía existe (mismo nombre y tamaño). */
    private fun enCelular(ctx: Context, x: ItemGaleria): Bitmap? = try {
        ctx.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.MediaColumns.DATA),
            "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.SIZE}=?",
            arrayOf(x.nombre, x.tamano.toString()), null
        )?.use { q -> if (q.moveToFirst()) q.getString(0)?.let { abrir(it) } else null }
    } catch (e: Exception) {
        null
    }

    /** La miniatura solo sirve para saber si hay letras. */
    private suspend fun tieneTexto(b: Bitmap): Boolean? {
        val grande = if (b.width < 900) Bitmap.createScaledBitmap(b, b.width * 3, b.height * 3, true) else b
        return suspendCancellableCoroutine { cont ->
            lector.process(InputImage.fromBitmap(grande, 0))
                .addOnSuccessListener { r -> cont.resume(r.text.isNotBlank()) }
                .addOnFailureListener { cont.resume(null) }
        }
    }

    private fun sirve(x: ItemGaleria) = !x.esVideo && x.partes == null && !esCaptura(x)

    fun lista(ctx: Context, items: List<ItemGaleria>): List<ItemGaleria> {
        cargar(ctx)
        return items.filter { sirve(it) && resultado(it) == true }
    }

    /** Un nombre de documento con algo de texto, o una página llena de texto. */
    private fun esDocumento(texto: String, lineas: Int): Boolean {
        val t = Normalizer.normalize(texto.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        return (lineas >= 4 && claves.any { it in t }) || (lineas >= 15 && t.length >= 300)
    }

    private suspend fun leer(b: Bitmap): Boolean? = suspendCancellableCoroutine { cont ->
        lector.process(InputImage.fromBitmap(b, 0))
            .addOnSuccessListener { r -> cont.resume(esDocumento(r.text, r.textBlocks.sumOf { it.lines.size })) }
            .addOnFailureListener { cont.resume(null) }
    }

    suspend fun procesar(ctx: Context, items: List<ItemGaleria>) {
        val red = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val c = TelegramAuth.cliente ?: return
        candado.withLock {
            withContext(Dispatchers.Default) {
                cargar(ctx)
                val faltan = items.filter { sirve(it) && resultado(it) == null }.sortedByDescending { it.fecha }
                pendientes.value = faltan.size
                try {
                    for (x in faltan) {
                        currentCoroutineContext().ensureActive()
                        var si: Boolean? = null
                        val local = enCelular(ctx, x)
                        if (local != null) si = leer(local)
                        else {
                            val mini = x.miniId?.let { Miniaturas.bitmap(c, it, 1600, false, true) }
                            if (mini != null && tieneTexto(mini) == false) si = false
                            // Con datos móviles se deja pendiente para cuando haya WiFi
                            else if (!red.isActiveNetworkMetered) {
                                val b = Miniaturas.bitmap(c, x.archivoId, 1600, false, true)
                                si = if (b != null) leer(b) else null
                                Limpieza.borrar(x.archivoId)
                            }
                        }
                        if (si != null) {
                            anotar(ctx, x.id.toString(), si)
                            if (si) version.value++
                        }
                        pendientes.value--
                    }
                } finally {
                    pendientes.value = 0
                    version.value++
                }
            }
        }
    }
}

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
