package com.kuzeai.galeriatelegram

import android.content.Context
import android.provider.MediaStore.Files.FileColumns
import dev.g000sha256.tdl.TdlClient
import dev.g000sha256.tdl.TdlResult
import dev.g000sha256.tdl.dto.*
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Tamaño máximo de cada trozo (Telegram admite 2000 MiB; queda margen). */
private const val TROZO = 1_900L * 1024 * 1024

private data class Archivo(val id: Long, val ruta: String, val nombre: String)

object Subidor {

    private const val LIMITE_PRUEBA = 5

    data class Progreso(
        val corriendo: Boolean = false,
        val total: Int = 0,
        val subidos: Int = 0,
        val errores: Int = 0,
        val actual: String = "",
        val mensaje: String? = null,
        val falta: Long = -1
    )

    val progreso = MutableStateFlow(Progreso())
    val resultados = ConcurrentHashMap<Long, String>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var trabajo: Job? = null

    @Volatile private var rutaActual = ""
    @Volatile private var bytesTotal = 0L
    @Volatile private var bytesHechos = 0L
    private var medidor: Job? = null

    /** Calcula cuánto falta según la velocidad real de subida. */
    private fun medir(c: TdlClient, total: Long) {
        bytesTotal = total
        bytesHechos = 0L
        val inicio = android.os.SystemClock.elapsedRealtime()
        medidor?.cancel()
        medidor = scope.launch {
            c.fileUpdates.collect { u ->
                val f = u.file
                if (f.local.path == rutaActual && f.remote.isUploadingActive) {
                    val enviados = bytesHechos + f.remote.uploadedSize
                    val t = android.os.SystemClock.elapsedRealtime() - inicio
                    if (t > 3000 && enviados > 0) {
                        val s = (bytesTotal - enviados).coerceAtLeast(0) * t / enviados / 1000
                        progreso.update { it.copy(falta = s) }
                    }
                }
            }
        }
    }

    fun iniciar(ctx: Context, limite: Int = LIMITE_PRUEBA, maxBytes: Long = Long.MAX_VALUE) {
        if (trabajo?.isActive == true) return
        val app = ctx.applicationContext
        progreso.value = Progreso(corriendo = true)
        trabajo = scope.launch {
            try {
                subirTodo(app, limite, maxBytes)
                BorradoAuto.ejecutar(app)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                aviso(txt(R.string.s_error_0, e.message))
            } finally {
                medidor?.cancel()
                progreso.update { it.copy(corriendo = false, actual = "") }
            }
        }
    }

    /** Sube los archivos elegidos a mano, aunque estén en carpetas ignoradas. */
    fun subirElegidos(ctx: Context, uris: List<android.net.Uri>) {
        if (uris.isEmpty() || trabajo?.isActive == true) return
        val app = ctx.applicationContext
        progreso.value = Progreso(corriendo = true, total = uris.size)
        trabajo = scope.launch {
            var ok = 0
            var errores = 0
            var ultimoError: String? = null
            try {
                val c = TelegramAuth.cliente
                if (c == null) {
                    aviso(txt(R.string.s_telegram_is_not_ready))
                    return@launch
                }
                val canal = obtenerCanal(app, c) ?: return@launch
                medir(c, uris.sumOf { u ->
                    app.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)
                        ?.use { if (it.moveToFirst()) it.getLong(0) else 0L } ?: 0L
                })
                for (uri in uris) {
                    currentCoroutineContext().ensureActive()
                    var copia: File? = null
                    try {
                        copia = copiar(app, uri)
                        progreso.update { it.copy(actual = copia.name) }
                        rutaActual = copia.path
                        val arch = Archivo(System.currentTimeMillis(), copia.path, copia.name)
                        val fallo = if (copia.length() > TROZO) enviarPartido(app, c, canal, arch) else enviar(c, canal, arch)
                        bytesHechos += copia.length()
                        if (fallo == null) {
                            ok++
                            registrarHuella(app, copia.path)
                            Documentos.alSubir(app, copia.path, copia.name)
                        } else {
                            errores++
                            ultimoError = fallo
                            aviso(fallo)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        errores++
                        ultimoError = txt(R.string.s_error_0, e.message)
                        aviso(txt(R.string.s_error_0, e.message))
                    } finally {
                        copia?.parentFile?.deleteRecursively()
                    }
                    progreso.update { it.copy(subidos = ok, errores = errores) }
                }
                aviso(txt(R.string.s_finished_0_uploaded_1_failed, ok, errores) + (if (ultimoError != null) "\nÚltimo error: $ultimoError" else ""))
            } finally {
                medidor?.cancel()
                progreso.update { it.copy(corriendo = false, actual = "") }
            }
        }
    }

    /** Copia temporal con el nombre original (TDLib necesita una ruta). */
    private fun copiar(ctx: Context, uri: android.net.Uri): File {
        val nombre = ctx.contentResolver.query(
            uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null
        )?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "archivo_${System.currentTimeMillis()}"
        val carpeta = File(ctx.cacheDir, "manual/${System.nanoTime()}").apply { mkdirs() }
        val destino = File(carpeta, nombre.replace('/', '_'))
        ctx.contentResolver.openInputStream(uri)!!.use { entrada ->
            destino.outputStream().use { entrada.copyTo(it) }
        }
        return destino
    }

    suspend fun esperar() {
        trabajo?.join()
    }

    fun detener() {
        trabajo?.cancel()
    }

    private fun aviso(texto: String) {
        progreso.update { it.copy(mensaje = texto) }
    }

    private suspend fun subirTodo(ctx: Context, limite: Int, maxBytes: Long) {
        val c = TelegramAuth.cliente
        if (c == null) {
            aviso(txt(R.string.s_telegram_is_not_ready))
            return
        }
        progreso.value = Progreso(corriendo = true, mensaje = txt(R.string.s_looking_for_your_files))
        val canal = obtenerCanal(ctx, c) ?: return
        val ya = leerSubidos(ctx)
        val archivos = listar(ctx)
        val huellas = leerHuellas(ctx)
        migrarHuellas(ctx, archivos, ya, huellas)
        val pendientes = archivos.filter { it.id !in ya && File(it.ruta).length() <= maxBytes }.take(limite)
        progreso.value = Progreso(
            corriendo = true,
            total = pendientes.size,
            mensaje = if (pendientes.isEmpty()) txt(R.string.s_no_new_files) else null
        )
        medir(c, pendientes.sumOf { File(it.ruta).length() })
        var ok = 0
        var errores = 0
        var seguidos = 0
        var ultimoError: String? = null
        for (a in pendientes) {
            currentCoroutineContext().ensureActive()
            val h = huella(a.ruta)
            if (h != null && h in huellas) {
                // Mismo contenido ya subido (archivo movido, renombrado o copiado): no se vuelve a subir
                marcar(ctx, a.id, null)
                bytesTotal -= File(a.ruta).length()
                progreso.update { it.copy(total = it.total - 1) }
                continue
            }
            progreso.update { it.copy(actual = a.nombre) }
            rutaActual = a.ruta
            val grande = File(a.ruta).length() > TROZO
            val fallo = if (grande) enviarPartido(ctx, c, canal, a) else enviar(c, canal, a)
            if (!grande) bytesHechos += File(a.ruta).length()
            if (fallo == null) {
                ok++
                seguidos = 0
                marcar(ctx, a.id, h)
                if (h != null) huellas.add(h)
                Documentos.alSubir(ctx, a.ruta, a.nombre)
            } else {
                errores++
                seguidos++
                ultimoError = fallo
                aviso(fallo)
                if (seguidos >= 5) return
            }
            progreso.update { it.copy(subidos = ok, errores = errores) }
        }
        if (pendientes.isNotEmpty()) aviso(txt(R.string.s_finished_0_uploaded_1_failed, ok, errores) + (if (ultimoError != null) "\nÚltimo error: $ultimoError" else ""))
    }

    private suspend fun obtenerCanal(ctx: Context, c: TdlClient): Long? {
        val prefs = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)
        val guardado = prefs.getLong("canal_id", 0L)
        if (guardado != 0L) {
            val existe = c.getChat(chatId = guardado)
            if (existe is TdlResult.Success) return guardado
        }
        buscarCanalExistente(ctx, c)?.let { return it }
        val r = c.createNewSupergroupChat(
            title = "Mi Galería",
            isForum = false,
            isChannel = true,
            description = "Fotos y videos subidos por TeleGalería",
            location = null,
            messageAutoDeleteTime = 0,
            forImport = false
        )
        return when (r) {
            is TdlResult.Success -> {
                prefs.edit().putLong("canal_id", r.result.id).apply()
                r.result.id
            }
            is TdlResult.Failure -> {
                aviso(txt(R.string.s_could_not_create_the_channel, r.message))
                null
            }
        }
    }

    private suspend fun enviarCon(c: TdlClient, canal: Long, a: Archivo, p: PortadaVideo?, leyenda: String? = null): String? {
        repeat(3) {
            val r = c.sendMessage(
                chatId = canal,
                inputMessageContent = InputMessageDocument(
                    document = InputDocument(
                        document = InputFileLocal(path = a.ruta),
                        thumbnail = if (p != null) InputThumbnail(thumbnail = InputFileLocal(path = p.archivo.path), width = p.ancho, height = p.alto) else null,
                        disableContentTypeDetection = true
                    ),
                    caption = if (leyenda != null) FormattedText(text = leyenda, entities = emptyArray()) else null
                )
            )
            when (r) {
                is TdlResult.Failure -> {
                    if (r.code != 429) return txt(R.string.s_error_0_1, r.code, r.message)
                    delay(30_000)
                }
                is TdlResult.Success -> {
                    val id = r.result.id
                    for (i in 1..7200) {
                        val res = resultados.remove(id)
                        if (res != null) return if (res.isEmpty()) null else res
                        delay(500); if (i == 7200) return txt(R.string.s_no_confirmation_from_telegra)
                    }
                }
            }
        }
        return txt(R.string.s_telegram_asked_to_wait_too_l)
    }

    /** Videos de más de ~1,9 GB: se parten en trozos, cada uno con su leyenda "#parte g=… n=i/N nombre=… tam=…". */
    private suspend fun enviarPartido(ctx: Context, c: TdlClient, canal: Long, a: Archivo): String? {
        val origen = File(a.ruta)
        val tam = origen.length()
        val n = ((tam + TROZO - 1) / TROZO).toInt()
        val carpeta = ctx.cacheDir
        if (carpeta.usableSpace < TROZO + 100_000_000L) return "Sin espacio para partir el video (hacen falta ~2 GB libres)"
        val grupo = "${a.id}-$tam"
        val buf = ByteArray(1 shl 20)
        val portada = Portada.crear(a.ruta)
        try {
        RandomAccessFile(origen, "r").use { raf ->
            for (i in 1..n) {
                currentCoroutineContext().ensureActive()
                val tmp = File(carpeta, "%s.parte%03d".format(a.nombre, i))
                try {
                    raf.seek((i - 1) * TROZO)
                    var falta = minOf(TROZO, tam - (i - 1) * TROZO)
                    tmp.outputStream().buffered(1 shl 20).use { o ->
                        while (falta > 0) {
                            val k = raf.read(buf, 0, minOf(buf.size.toLong(), falta).toInt())
                            if (k < 0) break
                            o.write(buf, 0, k); falta -= k
                        }
                    }
                    progreso.update { it.copy(actual = "${a.nombre} ($i/$n)") }
                    rutaActual = tmp.path
                    val fallo = enviarCon(c, canal, a.copy(ruta = tmp.path, nombre = tmp.name), if (i == 1) portada else null,
                        "#parte g=$grupo n=$i/$n nombre=${a.nombre} tam=$tam")
                    bytesHechos += tmp.length()
                    if (fallo != null) return fallo
                } finally {
                    tmp.delete()
                }
            }
        }
        } finally {
            portada?.archivo?.delete()
        }
        return null
    }

    private suspend fun enviar(c: TdlClient, canal: Long, a: Archivo): String? {
        val p = if (Portada.esVideo(a.nombre)) Portada.crear(a.ruta) else null
        try {
            return enviarCon(c, canal, a, p)
        } finally {
            p?.archivo?.delete()
        }
    }

    private fun listar(ctx: Context): List<Archivo> {
        val lista = ArrayList<Archivo>()
        val ignoradas = CarpetasIgnoradas.leer(ctx)
        val uri = android.provider.MediaStore.Files.getContentUri("external")
        val proyeccion = arrayOf(FileColumns._ID, FileColumns.DATA, FileColumns.DISPLAY_NAME)
        val filtro = "${FileColumns.MEDIA_TYPE} IN (${FileColumns.MEDIA_TYPE_IMAGE}, ${FileColumns.MEDIA_TYPE_VIDEO})"
        ctx.contentResolver.query(uri, proyeccion, filtro, null, "${FileColumns.DATE_ADDED} DESC")?.use { c ->
            val iId = c.getColumnIndexOrThrow(FileColumns._ID)
            val iRuta = c.getColumnIndexOrThrow(FileColumns.DATA)
            val iNombre = c.getColumnIndexOrThrow(FileColumns.DISPLAY_NAME)
            while (c.moveToNext()) {
                val ruta = c.getString(iRuta) ?: continue
                val archivo = File(ruta)
                if (!archivo.exists()) continue
                val nombre = c.getString(iNombre) ?: archivo.name
                if (archivo.length() > 2_097_152_000L && !Portada.esVideo(nombre)) continue
                if (nombre.startsWith(".")) continue
                if ((archivo.parent ?: "") in ignoradas) continue
                lista.add(Archivo(c.getLong(iId), ruta, nombre))
            }
        }
        return lista
    }

    private fun registro(ctx: Context) = File(ctx.filesDir, "subidos.txt")

    private fun leerSubidos(ctx: Context): HashSet<Long> {
        val f = registro(ctx)
        if (!f.exists()) return HashSet()
        return f.readLines().mapNotNullTo(HashSet()) { it.toLongOrNull() }
    }

    private fun marcar(ctx: Context, id: Long, huella: String?) {
        registro(ctx).appendText("$id\n")
        if (huella != null) archivoHuellas(ctx).appendText("$huella\n")
    }

    /** Un archivo bajado de Telegram al teléfono ya está en Telegram: no hay que subirlo otra vez. */
    fun registrarDescargado(ctx: Context, id: Long, ruta: String) {
        marcar(ctx, id, huella(ruta))
        File(ctx.filesDir, "descargados.txt").appendText("$id\n")
    }

    /** Solo recuerda el contenido (para que una copia en otra carpeta no se suba). */
    fun registrarHuella(ctx: Context, ruta: String) {
        huella(ruta)?.let { archivoHuellas(ctx).appendText(it + System.lineSeparator()) }
    }

    // ---- Huella de contenido: detecta archivos ya subidos aunque cambien de carpeta o de ID ----

    private fun archivoHuellas(ctx: Context) = File(ctx.filesDir, "huellas.txt")

    private fun leerHuellas(ctx: Context): HashSet<String> {
        val f = archivoHuellas(ctx)
        if (!f.exists()) return HashSet()
        return f.readLines().mapNotNullTo(HashSet()) { it.trim().ifEmpty { null } }
    }

    /** Tamaño + SHA-1 de tres fragmentos (inicio, medio y final). Rápida incluso con videos grandes. */
    private fun huella(ruta: String): String? = try {
        val f = File(ruta)
        val tam = f.length()
        val md = MessageDigest.getInstance("SHA-1")
        md.update(tam.toString().toByteArray())
        val buf = ByteArray(65536)
        RandomAccessFile(f, "r").use { raf ->
            val posiciones = if (tam <= 3L * buf.size) longArrayOf(0L)
            else longArrayOf(0L, tam / 2 - buf.size / 2, tam - buf.size)
            for (p in posiciones) {
                raf.seek(p)
                var restante = if (tam <= 3L * buf.size) tam.toInt() else buf.size
                while (restante > 0) {
                    val n = raf.read(buf, 0, minOf(buf.size, restante))
                    if (n <= 0) break
                    md.update(buf, 0, n)
                    restante -= n
                }
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    } catch (e: Exception) {
        null
    }

    /** Una sola vez: calcula la huella de lo que ya se había subido antes de existir este sistema. */
    private suspend fun migrarHuellas(ctx: Context, archivos: List<Archivo>, ya: Set<Long>, huellas: HashSet<String>) {
        val prefs = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)
        if (prefs.getBoolean("huellas_migradas", false)) return
        progreso.update { it.copy(mensaje = txt(R.string.s_preparing_duplicate_detectio)) }
        val lote = ArrayList<String>()
        for (a in archivos) {
            if (a.id !in ya) continue
            currentCoroutineContext().ensureActive()
            val h = huella(a.ruta) ?: continue
            if (huellas.add(h)) lote.add(h)
            if (lote.size >= 200) {
                archivoHuellas(ctx).appendText(lote.joinToString("\n", postfix = "\n"))
                lote.clear()
            }
        }
        if (lote.isNotEmpty()) archivoHuellas(ctx).appendText(lote.joinToString("\n", postfix = "\n"))
        prefs.edit().putBoolean("huellas_migradas", true).apply()
    }
}
