@file:OptIn(ExperimentalMaterial3Api::class)

package com.kuzeai.galeriatelegram

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

private data class Palabra(val texto: String, val caja: android.graphics.Rect, val linea: Int)

private data class Lectura(val qr: String?, val palabras: List<Palabra>, val tocada: Int)

private suspend fun <T> Task<T>.esperar(): T? = suspendCancellableCoroutine { sigue ->
    addOnCompleteListener { sigue.resume(if (it.isSuccessful) it.result else null) }
}

/** Lee el QR y el texto que hay en el punto (en píxeles de la foto). */
private suspend fun leer(foto: Bitmap, punto: Offset): Lectura = withContext(Dispatchers.Default) {
    val copia = foto.copy(Bitmap.Config.ARGB_8888, false)
    val imagen = InputImage.fromBitmap(copia, 0)
    val x = punto.x.toInt()
    val y = punto.y.toInt()
    val margen = maxOf(copia.width, copia.height) / 40
    fun toca(r: android.graphics.Rect?): Boolean =
        r != null && x >= r.left - margen && x <= r.right + margen && y >= r.top - margen && y <= r.bottom + margen

    val lectorQr = BarcodeScanning.getClient()
    val codigos = lectorQr.process(imagen).esperar()
    lectorQr.close()
    val lectorTexto = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    val texto = lectorTexto.process(imagen).esperar()
    lectorTexto.close()

    val palabras = ArrayList<Palabra>()
    var linea = 0
    texto?.textBlocks?.forEach { bloque ->
        bloque.lines.forEach { l ->
            l.elements.forEach { e -> e.boundingBox?.let { palabras.add(Palabra(e.text, it, linea)) } }
            linea++
        }
    }
    Lectura(
        codigos?.firstOrNull { toca(it.boundingBox) }?.rawValue,
        palabras,
        palabras.indexOfFirst { toca(it.caja) }
    )
}

/** Índice de la palabra más cercana al punto (en píxeles de la foto) y su distancia. */
private fun cercana(palabras: List<Palabra>, p: Offset): Pair<Int, Float> {
    var mejor = 0
    var menor = Float.MAX_VALUE
    palabras.forEachIndexed { i, w ->
        val dx = maxOf(w.caja.left - p.x, 0f, p.x - w.caja.right)
        val dy = maxOf(w.caja.top - p.y, 0f, p.y - w.caja.bottom)
        val d = dx * dx + dy * dy
        if (d < menor) { menor = d; mejor = i }
    }
    return mejor to kotlin.math.sqrt(menor)
}

private fun unir(palabras: List<Palabra>): String = buildString {
    palabras.forEachIndexed { i, w ->
        if (i > 0) append(if (w.linea == palabras[i - 1].linea) ' ' else '\n')
        append(w.texto)
    }
}

/** Palabras marcadas sobre la foto: se arrastra para elegir más; tocar fuera cierra. */
@Composable
private fun SeleccionTexto(
    foto: Bitmap, lectura: Lectura, punto: Offset,
    escala: Float, desp: Offset, tam: IntSize, cerrar: () -> Unit
) {
    val ctx = LocalContext.current
    val palabras = lectura.palabras
    var ini by remember(lectura) { mutableIntStateOf(lectura.tocada) }
    var fin by remember(lectura) { mutableIntStateOf(lectura.tocada) }
    val s = minOf(tam.width / foto.width.toFloat(), tam.height / foto.height.toFloat())
    val margen = Offset((tam.width - foto.width * s) / 2f, (tam.height - foto.height * s) / 2f)
    val centro = Offset(tam.width / 2f, tam.height / 2f)
    fun aPantalla(x: Float, y: Float) = (Offset(x, y) * s + margen - centro) * escala + centro + desp
    fun aFoto(o: Offset) = ((o - desp - centro) / escala + centro - margen) / s

    BackHandler(onBack = cerrar)
    Box(Modifier.fillMaxSize()) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(lectura, escala, desp, tam) {
                awaitEachGesture {
                    val abajo = awaitFirstDown()
                    abajo.consume()
                    val (primera, lejos) = cercana(palabras, aFoto(abajo.position))
                    val dentro = lejos * s * escala <= 24.dp.toPx()
                    if (dentro) { ini = primera; fin = primera }
                    var movido = false
                    do {
                        val ev = awaitPointerEvent()
                        ev.changes.forEach { c ->
                            if ((c.position - abajo.position).getDistance() > viewConfiguration.touchSlop) movido = true
                            if (dentro && movido && c.id == abajo.id) fin = cercana(palabras, aFoto(c.position)).first
                            c.consume()
                        }
                    } while (ev.changes.any { it.pressed })
                    if (!dentro && !movido) cerrar()
                }
            }
        ) {
            palabras.forEachIndexed { i, w ->
                val a = aPantalla(w.caja.left.toFloat(), w.caja.top.toFloat())
                val b = aPantalla(w.caja.right.toFloat(), w.caja.bottom.toFloat())
                val elegida = i in minOf(ini, fin)..maxOf(ini, fin)
                drawRect(
                    if (elegida) Color(0x804C8DF6) else Color(0x33FFFFFF),
                    a, Size(b.x - a.x, b.y - a.y)
                )
            }
        }
        Surface(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 140.dp),
            shape = MaterialTheme.shapes.extraLarge
        ) {
            Row(Modifier.padding(horizontal = 8.dp)) {
                TextButton(onClick = {
                    copiar(ctx, unir(palabras.subList(minOf(ini, fin), maxOf(ini, fin) + 1)))
                    cerrar()
                }) { Text(txt(R.string.s_lens_copy)) }
                TextButton(onClick = { ini = 0; fin = palabras.lastIndex }) { Text(txt(R.string.s_lens_all)) }
                TextButton(onClick = { buscarConGoogle(ctx, foto, punto) }) { Text(txt(R.string.s_lens_search_short)) }
                TextButton(onClick = cerrar) { Text("✕") }
            }
        }
    }
}

private fun copiar(ctx: Context, texto: String) {
    ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("", texto))
    Toast.makeText(ctx, txt(R.string.s_lens_copied), Toast.LENGTH_SHORT).show()
}

/** Manda a Google el recorte alrededor del punto. */
private fun buscarConGoogle(ctx: Context, foto: Bitmap, punto: Offset) {
    try {
        val lado = (minOf(foto.width, foto.height) * 0.5f).toInt().coerceAtLeast(1)
        val x = (punto.x.toInt() - lado / 2).coerceIn(0, foto.width - lado)
        val y = (punto.y.toInt() - lado / 2).coerceIn(0, foto.height - lado)
        val carpeta = File(ctx.cacheDir, "compartir").apply { mkdirs() }
        val archivo = File(carpeta, "buscar.jpg")
        archivo.outputStream().use { Bitmap.createBitmap(foto, x, y, lado, lado).compress(Bitmap.CompressFormat.JPEG, 92, it) }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", archivo)
        val envio = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            ctx.startActivity(Intent(envio).setPackage("com.google.android.googlequicksearchbox"))
        } catch (e: Exception) {
            ctx.startActivity(Intent.createChooser(envio, null))
        }
    } catch (e: Exception) {
        Toast.makeText(ctx, txt(R.string.s_could_not_open), Toast.LENGTH_SHORT).show()
    }
}

@Composable
internal fun Lente(foto: Bitmap, punto: Offset, escala: Float, desp: Offset, tam: IntSize, cerrar: () -> Unit) {
    val ctx = LocalContext.current
    val lectura by produceState<Lectura?>(null, foto, punto) {
        value = try { leer(foto, punto) } catch (e: Exception) { Lectura(null, emptyList(), -1) }
    }
    val leido = lectura
    if (leido == null) {
        Box(Modifier.fillMaxSize()) {
            LinearProgressIndicator(Modifier.align(Alignment.BottomCenter).padding(bottom = 140.dp))
        }
        return
    }
    if (leido.qr == null && leido.tocada >= 0) {
        SeleccionTexto(foto, leido, punto, escala, desp, tam, cerrar)
        return
    }
    ModalBottomSheet(onDismissRequest = cerrar) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val qr = leido.qr
            if (qr != null) {
                Text(qr, style = MaterialTheme.typography.bodyMedium, maxLines = 4)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (qr.startsWith("http://", true) || qr.startsWith("https://", true)) {
                        Button(onClick = {
                            try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(qr))) } catch (_: Exception) {}
                        }) { Text(txt(R.string.s_lens_open_link)) }
                    }
                    OutlinedButton(onClick = { copiar(ctx, qr) }) { Text(txt(R.string.s_lens_copy)) }
                }
            }
            OutlinedButton(onClick = { buscarConGoogle(ctx, foto, punto) }, modifier = Modifier.fillMaxWidth()) {
                Text(txt(R.string.s_lens_search))
            }
        }
    }
}
