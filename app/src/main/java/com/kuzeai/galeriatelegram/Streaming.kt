package com.kuzeai.galeriatelegram

import dev.g000sha256.tdl.TdlClient
import dev.g000sha256.tdl.TdlResult
import java.io.IOException
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Servidor local (solo 127.0.0.1) que deja reproducir un video de Telegram mientras se baja por
 * tramos, en vez de descargarlo entero antes de verlo. Cada ~32 MB bajados borra lo que ya pasó,
 * así el video nunca ocupa mucho disco.
 */
object Streaming {
    private const val TRAMO = 2 * 1024 * 1024
    private const val PURGA = 32L * 1024 * 1024
    private val turno = Mutex()
    private val tamanos = ConcurrentHashMap<Int, Long>()
    private val acumulado = ConcurrentHashMap<Int, Long>()
    private val clave = ByteArray(8).also { SecureRandom().nextBytes(it) }
        .joinToString("") { "%02x".format(it) }
    @Volatile private var servidor: ServerSocket? = null
    private val alcanceLimpieza = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO
    )

    private val precargados = ConcurrentHashMap.newKeySet<Int>()

    /** true si el video ya se está preparando para abrirse (no hay que borrarle lo bajado). */
    fun enUso(fileId: Int): Boolean = precargados.contains(fileId)

    /** Deja listo el servidor local (y el motor de video del sistema) para que el primer video no pague su arranque. */
    fun calentar() {
        alcanceLimpieza.launch {
            iniciar()
            try { android.media.MediaPlayer().release() } catch (_: Exception) {}
        }
    }

    /** Empieza a preparar un video (archivo, servidor y primer tramo) antes de que se abra su página. */
    fun precargar(item: ItemGaleria) {
        if (!item.esVideo || !precargados.add(item.archivoId)) return
        val c = TelegramAuth.cliente ?: run { precargados.remove(item.archivoId); return }
        alcanceLimpieza.launch {
            val ps = item.partes
            if (ps != null) urlPartes(c, item.archivoId, ps) else url(c, item.archivoId)
            val primero = ps?.firstOrNull()?.archivoId ?: item.archivoId
            val tam = ps?.firstOrNull()?.tam ?: tamanos[item.archivoId] ?: return@launch
            leer(c, primero, 0, minOf(TRAMO.toLong(), tam).toInt())
        }
    }

    /** Baja en paralelo los primeros ~2 MB de un video (sin pasar por el servidor local) para que el fotograma salga de disco. */
    suspend fun precargarInicio(item: ItemGaleria, prioridad: Int) {
        if (!item.esVideo || item.partes != null) return
        val c = TelegramAuth.cliente ?: return
        val lim = if (item.tamano > 0L) minOf(2_000_000L, item.tamano) else 2_000_000L
        try {
            kotlinx.coroutines.withTimeoutOrNull(15_000L) {
                c.downloadFile(fileId = item.archivoId, priority = prioridad, offset = 0L, limit = lim, synchronous = true)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {}
    }

    /** Borra del disco lo que se bajó de este video (al salir de su página). */
    fun liberar(fileId: Int) {
        precargados.remove(fileId)
        tamanos.remove(fileId)
        acumulado.remove(fileId)
        val c = TelegramAuth.cliente ?: return
        alcanceLimpieza.launch { turno.withLock { Limpieza.borrarSeguro(c, fileId) } }
    }

    private val virtuales = ConcurrentHashMap<Int, List<Parte>>()

    fun liberar(item: ItemGaleria) {
        val ps = item.partes
        if (ps == null) { liberar(item.archivoId); return }
        virtuales.remove(item.archivoId)
        precargados.remove(item.archivoId)
        ps.forEach { liberar(it.archivoId) }
    }

    /** Video partido en trozos: se sirve como un solo archivo (el id del primer trozo es la clave). */
    suspend fun urlPartes(c: TdlClient, id: Int, partes: List<Parte>): String? {
        partes.forEach { tamanos[it.archivoId] = it.tam; acumulado[it.archivoId] = 0L }
        virtuales[id] = partes
        val puerto = iniciar() ?: return null
        return "http://127.0.0.1:$puerto/$clave/$id"
    }

    suspend fun url(c: TdlClient, fileId: Int): String? {
        val r = c.getFile(fileId = fileId)
        if (r !is TdlResult.Success) return null
        val total = maxOf(r.result.size, r.result.expectedSize)
        if (total <= 0L) return null
        tamanos[fileId] = total
        acumulado[fileId] = 0L
        val puerto = iniciar() ?: return null
        return "http://127.0.0.1:$puerto/$clave/$fileId"
    }

    @Volatile private var servidorLan: ServerSocket? = null

    /** IPv4 del teléfono en la Wi-Fi (para que la TV pueda pedirle el video). */
    private fun ipWifi(): String? = try {
        java.net.NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .sortedByDescending { it.name.startsWith("wlan") }
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { it is java.net.Inet4Address && it.isSiteLocalAddress }
            ?.hostAddress
    } catch (_: Exception) { null }

    @Synchronized
    private fun iniciarLan(): Int? {
        servidorLan?.let { if (!it.isClosed) return it.localPort }
        return try {
            val s = ServerSocket(0, 8)
            servidorLan = s
            thread(isDaemon = true, name = "stream-lan") {
                while (!s.isClosed) {
                    val cli = try { s.accept() } catch (_: IOException) { break }
                    thread(isDaemon = true, name = "stream-cliente-lan") { atender(cli) }
                }
            }
            s.localPort
        } catch (_: IOException) {
            null
        }
    }

    /** URL para la TV (Cast): el mismo video, pero servido en la Wi-Fi. La clave secreta va en la ruta. */
    suspend fun urlTv(c: TdlClient, item: ItemGaleria): String? {
        val ps = item.partes
        if (ps != null) urlPartes(c, item.archivoId, ps) ?: return null
        else url(c, item.archivoId) ?: return null
        val ip = ipWifi() ?: return null
        val puerto = iniciarLan() ?: return null
        return "http://$ip:$puerto/$clave/${item.archivoId}"
    }

    @Synchronized
    private fun iniciar(): Int? {
        servidor?.let { if (!it.isClosed) return it.localPort }
        return try {
            val s = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
            servidor = s
            thread(isDaemon = true, name = "stream-local") {
                while (!s.isClosed) {
                    val cli = try { s.accept() } catch (_: IOException) { break }
                    thread(isDaemon = true, name = "stream-cliente") { atender(cli) }
                }
            }
            s.localPort
        } catch (_: IOException) {
            null
        }
    }

    private fun atender(cli: Socket) {
        try {
            cli.use { s ->
                s.soTimeout = 60_000
                val lector = s.getInputStream().bufferedReader(Charsets.ISO_8859_1)
                val primera = lector.readLine() ?: return
                var rango: String? = null
                while (true) {
                    val l = lector.readLine() ?: break
                    if (l.isEmpty()) break
                    if (l.startsWith("Range:", ignoreCase = true)) rango = l.substring(6).trim()
                }
                val ruta = primera.split(" ").getOrNull(1)?.trim('/')?.split("/") ?: return
                if (ruta.size != 2 || ruta[0] != clave) return
                val fileId = ruta[1].toIntOrNull() ?: return
                val partes = virtuales[fileId]
                val total = if (partes != null) partes.sumOf { it.tam } else (tamanos[fileId] ?: return)
                val salida = s.getOutputStream().buffered()

                var ini = 0L
                var fin = total - 1
                var parcial = false
                if (rango != null && rango.startsWith("bytes=")) {
                    val x = rango.removePrefix("bytes=").substringBefore(',').split("-")
                    val a = x.getOrNull(0)?.trim().orEmpty()
                    val b = x.getOrNull(1)?.trim().orEmpty()
                    if (a.isEmpty()) {
                        val n = b.toLongOrNull() ?: return
                        ini = maxOf(0L, total - n)
                    } else {
                        ini = a.toLongOrNull() ?: return
                        if (b.isNotEmpty()) fin = minOf(fin, b.toLongOrNull() ?: return)
                    }
                    parcial = true
                }
                if (ini >= total || ini > fin) {
                    salida.write(
                        ("HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */$total\r\n" +
                            "Content-Length: 0\r\nConnection: close\r\n\r\n").toByteArray(Charsets.ISO_8859_1)
                    )
                    salida.flush()
                    return
                }
                val cab = StringBuilder()
                cab.append(if (parcial) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
                cab.append("Content-Type: video/mp4\r\nAccept-Ranges: bytes\r\ntransferMode.dlna.org: Streaming\r\ncontentFeatures.dlna.org: DLNA.ORG_OP=01;DLNA.ORG_CI=0\r\n")
                if (parcial) cab.append("Content-Range: bytes $ini-$fin/$total\r\n")
                cab.append("Content-Length: ${fin - ini + 1}\r\nConnection: close\r\n\r\n")
                salida.write(cab.toString().toByteArray(Charsets.ISO_8859_1))
                if (primera.startsWith("HEAD")) {
                    salida.flush()
                    return
                }
                val c = TelegramAuth.cliente ?: return
                var pos = ini
                while (pos <= fin) {
                    val n = minOf(TRAMO.toLong(), fin - pos + 1).toInt()
                    val datos = (if (partes == null) leer(c, fileId, pos, n) else {
                        var inicio = 0L
                        var p = partes[0]
                        for (x in partes) { p = x; if (pos < inicio + x.tam) break; inicio += x.tam }
                        leer(c, p.archivoId, pos - inicio, minOf(n.toLong(), inicio + p.tam - pos).toInt())
                    }) ?: return
                    if (datos.isEmpty()) return
                    salida.write(datos)
                    pos += datos.size
                }
                salida.flush()
            }
        } catch (_: Exception) {
            // el reproductor cerró la conexión (por ejemplo al saltar a otro minuto)
        }
    }

    /** Baja solo [desde, desde+cuanto) y lo lee del archivo parcial de TDLib. */
    private fun leer(c: TdlClient, fileId: Int, desde: Long, cuanto: Int): ByteArray? = runBlocking {
        turno.withLock {
            if (tamanos[fileId] == null) return@withLock null
            // Entre tramo y tramo no hay descargas en curso: es seguro borrar lo ya reproducido
            if ((acumulado[fileId] ?: 0L) >= PURGA) {
                Limpieza.borrarSeguro(c, fileId)
                acumulado[fileId] = 0L
            }
            val r = c.downloadFile(
                fileId = fileId, priority = 32, offset = desde, limit = cuanto.toLong(), synchronous = true
            )
            if (r !is TdlResult.Success) return@withLock null
            val f = r.result
            val l = f.local
            if (l.path.isEmpty()) return@withLock null
            val ini = if (l.isDownloadingCompleted) 0L else l.downloadOffset
            val fin = if (l.isDownloadingCompleted) maxOf(f.size, f.expectedSize)
            else l.downloadOffset + l.downloadedPrefixSize
            if (desde < ini || desde >= fin) return@withLock null
            val n = minOf(cuanto.toLong(), fin - desde).toInt()
            val bytes = RandomAccessFile(l.path, "r").use { raf ->
                raf.seek(desde)
                ByteArray(n).also { raf.readFully(it) }
            }
            acumulado[fileId] = (acumulado[fileId] ?: 0L) + n
            bytes
        }
    }
}
