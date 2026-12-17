package com.kuzeai.galeriatelegram

import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Build
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import dev.g000sha256.tdl.TdlResult
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Junta los datos del archivo y del teléfono para saber por qué un video no se reproduce. */
internal suspend fun diagnosticarVideo(archivoId: Int, nombre: String, ruta: String, que: Int, extra: Int): String {
    val t = StringBuilder()
    t.appendLine("Archivo: $nombre")
    t.appendLine("Error: what=$que extra=$extra")
    t.appendLine("Telefono: ${Build.MODEL}, Android ${Build.VERSION.RELEASE}")
    t.appendLine("Origen: " + if (ruta.startsWith("http")) "por tramos" else "archivo local")
    var local = if (ruta.startsWith("http")) "" else ruta
    val r = TelegramAuth.cliente?.getFile(fileId = archivoId)
    if (r is TdlResult.Success) {
        val f = r.result
        t.appendLine("Telegram: ${f.size} bytes, bajados ${f.local.downloadedSize}, completo=${f.local.isDownloadingCompleted}")
        if (local.isEmpty()) local = f.local.path
    }
    return withContext(Dispatchers.IO) {
        val archivo = File(local)
        if (archivo.exists()) {
            t.appendLine("En disco: ${archivo.length()} bytes")
            runCatching {
                val cab = ByteArray(12)
                archivo.inputStream().use { it.read(cab) }
                t.appendLine("Cabecera: " + String(cab, Charsets.ISO_8859_1).map { if (it in ' '..'~') it else '.' }.joinToString(""))
            }
        } else {
            t.appendLine("En disco: no existe")
        }
        if (archivo.exists()) runCatching { t.appendLine("Cajas:" + cajas(archivo)) }
        val x = MediaExtractor()
        try {
            x.setDataSource(ruta)
            t.appendLine("Pistas: ${x.trackCount}")
            for (i in 0 until x.trackCount) {
                val f = x.getTrackFormat(i)
                fun n(k: String) = if (f.containsKey(k)) runCatching { f.getInteger(k) }.getOrNull() else null
                val mime = f.getString(MediaFormat.KEY_MIME) ?: "?"
                val us = if (f.containsKey(MediaFormat.KEY_DURATION)) f.getLong(MediaFormat.KEY_DURATION) else -1L
                t.appendLine("- $mime ${n("width") ?: ""}x${n("height") ?: ""} perfil=${n("profile")} nivel=${n("level")} ms=${us / 1000}")
                val decodificador = runCatching { MediaCodecList(MediaCodecList.REGULAR_CODECS).findDecoderForFormat(f) }.getOrNull()
                t.appendLine("  decodificador: ${decodificador ?: "NINGUNO"}")
            }
        } catch (e: Exception) {
            t.appendLine("No se pudo leer: ${e.message}")
        } finally {
            x.release()
        }
        t.toString()
    }
}

@Composable
internal fun DialogoDiagnostico(texto: String?, alCerrar: () -> Unit) {
    if (texto == null) return
    val portapapeles = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(txt(R.string.s_video_diag)) },
        text = { Text(texto, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = {
            TextButton(onClick = { portapapeles.setText(AnnotatedString(texto)); alCerrar() }) { Text(txt(R.string.s_copy_diag)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text("OK") } }
    )
}

/** Lista las partes del MP4 (y el códec declarado) para ver qué le falta. */
private fun cajas(archivo: File): String {
    val t = StringBuilder()
    val dentro = setOf("moov", "trak", "mdia", "minf", "stbl", "mvex", "moof", "traf")
    java.io.RandomAccessFile(archivo, "r").use { r ->
        var lineas = 0
        fun leer(ini: Long, fin: Long, nivel: Int) {
            var p = ini
            while (p + 8 <= fin && lineas < 40) {
                r.seek(p)
                var largo = r.readInt().toLong() and 0xffffffffL
                val b = ByteArray(4).also { r.readFully(it) }
                val tipo = String(b, Charsets.ISO_8859_1)
                var cab = 8L
                if (largo == 1L) { largo = r.readLong(); cab = 16L }
                if (largo == 0L) largo = fin - p
                if (largo < cab) return
                var extra = ""
                if (tipo == "stsd" && largo >= cab + 16) {
                    r.seek(p + cab + 12)
                    extra = " " + String(ByteArray(4).also { r.readFully(it) }, Charsets.ISO_8859_1)
                }
                t.append("\n").append("  ".repeat(nivel)).append(tipo).append(' ').append(largo).append(extra)
                if (p + largo > fin) t.append(" (CORTADA)")
                lineas++
                if (tipo in dentro) leer(p + cab, minOf(p + largo, fin), nivel + 1)
                p += largo
            }
        }
        leer(0L, r.length(), 0)
    }
    return t.toString()
}
