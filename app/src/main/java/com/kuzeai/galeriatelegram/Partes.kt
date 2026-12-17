package com.kuzeai.galeriatelegram

import dev.g000sha256.tdl.TdlClient
import java.io.OutputStream
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Baja los trozos de un video partido, en orden, y los escribe en [out] como un solo archivo.
 * Cada trozo se borra de la caché de la app apenas se copia (solo hace falta espacio para uno).
 * El avance cuenta la descarga (mitad) y la copia (mitad) de cada trozo; si una descarga falla se reintenta.
 */
internal suspend fun copiarPartes(
    c: TdlClient,
    partes: List<Parte>,
    out: OutputStream,
    alAvance: (Float) -> Unit
): Boolean = coroutineScope {
    val total = partes.sumOf { it.tam }.coerceAtLeast(1L)
    var previo = 0L
    val buf = ByteArray(256 * 1024)
    for (p in partes) {
        val colector = launch {
            c.fileUpdates.collect { u ->
                val f = u.file
                if (f.id == p.archivoId) {
                    val t = maxOf(f.size, f.expectedSize, 1L)
                    val dl = (f.local.downloadedSize.toFloat() / t).coerceIn(0f, 1f)
                    alAvance(((previo + p.tam * 0.5f * dl) / total).coerceIn(0f, 1f))
                }
            }
        }
        var ruta: String? = null
        try {
            for (intento in 1..3) {
                ruta = Miniaturas.rutaArchivo(c, p.archivoId)
                if (ruta != null) break
                delay(3_000)
            }
        } finally {
            colector.cancel()
        }
        if (ruta == null) {
            partes.forEach { Limpieza.borrarSeguro(c, it.archivoId) }
            return@coroutineScope false
        }
        var copiado = 0L
        java.io.File(ruta).inputStream().use { ent ->
            while (true) {
                val n = ent.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                copiado += n
                alAvance(((previo + p.tam * (0.5f + 0.5f * copiado.toFloat() / p.tam.coerceAtLeast(1L))) / total).coerceIn(0f, 1f))
            }
        }
        previo += p.tam
        Limpieza.borrarSeguro(c, p.archivoId)
    }
    true
}
