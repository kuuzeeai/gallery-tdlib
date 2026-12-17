package com.kuzeai.galeriatelegram

import dev.g000sha256.tdl.TdlClient
import java.io.OutputStream

/**
 * Baja los trozos de un video partido, en orden, y los escribe en [out] como un solo archivo.
 * Cada trozo se borra de la caché de la app apenas se copia (solo hace falta espacio para uno).
 */
internal suspend fun copiarPartes(
    c: TdlClient,
    partes: List<Parte>,
    out: OutputStream,
    alAvance: (Float) -> Unit
): Boolean {
    val total = partes.sumOf { it.tam }.coerceAtLeast(1L)
    var hecho = 0L
    val buf = ByteArray(256 * 1024)
    for (p in partes) {
        val ruta = Miniaturas.rutaArchivo(c, p.archivoId) ?: return false
        java.io.File(ruta).inputStream().use { ent ->
            while (true) {
                val n = ent.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                hecho += n
                alAvance((hecho.toFloat() / total).coerceIn(0f, 1f))
            }
        }
        Limpieza.borrarSeguro(c, p.archivoId)
    }
    return true
}
