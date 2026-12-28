@file:OptIn(ExperimentalMaterial3Api::class)

package com.kuzeai.galeriatelegram

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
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

private data class Lectura(val qr: String?, val texto: String?, val todo: String)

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

    Lectura(
        codigos?.firstOrNull { toca(it.boundingBox) }?.rawValue,
        texto?.textBlocks?.firstOrNull { toca(it.boundingBox) }?.text,
        texto?.text.orEmpty()
    )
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
internal fun HojaLente(foto: Bitmap, punto: Offset, cerrar: () -> Unit) {
    val ctx = LocalContext.current
    val lectura by produceState<Lectura?>(null, foto, punto) {
        value = try { leer(foto, punto) } catch (e: Exception) { Lectura(null, null, "") }
    }
    ModalBottomSheet(onDismissRequest = cerrar) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val l = lectura
            if (l == null) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                val qr = l.qr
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
                val texto = l.texto
                if (texto != null) {
                    SelectionContainer(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                        Text(texto, style = MaterialTheme.typography.bodyLarge)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { copiar(ctx, texto) }) { Text(txt(R.string.s_lens_copy)) }
                        OutlinedButton(onClick = { copiar(ctx, l.todo) }) { Text(txt(R.string.s_lens_copy_all)) }
                    }
                }
            }
            OutlinedButton(onClick = { buscarConGoogle(ctx, foto, punto) }, modifier = Modifier.fillMaxWidth()) {
                Text(txt(R.string.s_lens_search))
            }
        }
    }
}
