package com.kuzeai.galeriatelegram

import android.content.Context
import dev.g000sha256.tdl.TdlClient
import dev.g000sha256.tdl.TdlResult
import dev.g000sha256.tdl.dto.InputDocument
import dev.g000sha256.tdl.dto.InputFileLocal
import dev.g000sha256.tdl.dto.InputMessageDocument
import dev.g000sha256.tdl.dto.MessageDocument
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Favoritos y álbumes tal como se guardan en el respaldo. */
class DatosGuardados(
    val favoritos: Set<Long>,
    val albumes: Map<String, Set<Long>>,
    val privada: Set<Long> = emptySet(),
    val claveHash: String? = null,
    val claveSal: String? = null,
    val perfilNombre: String? = null,
    val perfilFoto: String? = null,
    val papelera: Map<Long, Long> = emptyMap(),
    val ajustes: Map<String, Any> = emptyMap()
)

/**
 * Respaldo de favoritos, álbumes y carpeta privada (qué fotos son privadas y el resumen de la contraseña, nunca la contraseña): un archivo JSON diminuto dentro de tu canal «Mi Galería».
 * No aparece en la galería (no es foto ni video). Solo se conserva la copia más reciente.
 * Al iniciar sesión en un teléfono nuevo, la app lo busca y lo restaura.
 */
object RespaldoDatos {
    private const val NOMBRE = "TeleGaleria_datos.json"
    private val cerrojo = Mutex()

    sealed interface Resultado {
        data class Hallado(val datos: DatosGuardados) : Resultado
        data object NoHay : Resultado
        data class Fallo(val motivo: String) : Resultado
    }

    private class Copia(val mensajeId: Long, val archivoId: Int)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)

    internal fun serializar(
        favoritos: Set<Long>,
        albumes: Map<String, Set<Long>>,
        privada: Set<Long> = emptySet(),
        claveHash: String? = null,
        claveSal: String? = null,
        perfilNombre: String? = null,
        perfilFoto: String? = null,
        papelera: Map<Long, Long> = emptyMap(),
        ajustes: Map<String, Any> = emptyMap()
    ): String {
        val o = JSONObject()
        o.put("v", 1)
        val f = JSONArray()
        favoritos.sorted().forEach { f.put(it) }
        o.put("favoritos", f)
        val al = JSONObject()
        for ((nombre, ids) in albumes) {
            val a = JSONArray()
            ids.sorted().forEach { a.put(it) }
            al.put(nombre, a)
        }
        o.put("albumes", al)
        val p = JSONArray()
        privada.sorted().forEach { p.put(it) }
        o.put("privada", p)
        if (!perfilNombre.isNullOrBlank()) o.put("perfil_nombre", perfilNombre)
        if (!perfilFoto.isNullOrEmpty()) o.put("perfil_foto", perfilFoto)
        if (papelera.isNotEmpty()) {
            val pa = JSONObject()
            papelera.toSortedMap().forEach { (id, t) -> pa.put(id.toString(), t) }
            o.put("papelera", pa)
        }
        if (ajustes.isNotEmpty()) o.put("ajustes", AjustesApp.aJson(ajustes))
        if (claveHash != null && claveSal != null) {
            o.put("clave_hash", claveHash)
            o.put("clave_sal", claveSal)
        }
        return o.toString()
    }

    internal fun leer(texto: String): DatosGuardados? = try {
        val o = JSONObject(texto)
        val fav = HashSet<Long>()
        val f = o.optJSONArray("favoritos")
        if (f != null) for (i in 0 until f.length()) fav.add(f.getLong(i))
        val alb = LinkedHashMap<String, Set<Long>>()
        val al = o.optJSONObject("albumes")
        if (al != null) {
            for (k in al.keys()) {
                val a = al.getJSONArray(k)
                val ids = HashSet<Long>()
                for (i in 0 until a.length()) ids.add(a.getLong(i))
                alb[k] = ids
            }
        }
        val priv = HashSet<Long>()
        val pa = o.optJSONArray("privada")
        if (pa != null) for (i in 0 until pa.length()) priv.add(pa.getLong(i))
        DatosGuardados(
            fav, alb, priv,
            o.optString("clave_hash").ifEmpty { null },
            o.optString("clave_sal").ifEmpty { null },
            o.optString("perfil_nombre").ifEmpty { null },
            o.optString("perfil_foto").ifEmpty { null },
            leerPapelera(o.optJSONObject("papelera")),
            AjustesApp.deJson(o.optJSONObject("ajustes"))
        )
    } catch (e: Exception) {
        null
    }

    private fun leerPapelera(o: JSONObject?): Map<Long, Long> {
        if (o == null) return emptyMap()
        val m = LinkedHashMap<Long, Long>()
        for (k in o.keys()) {
            val id = k.toLongOrNull() ?: continue
            m[id] = o.optLong(k)
        }
        return m
    }

    /** Junta lo que ya hay en el teléfono con lo restaurado (nada se pierde). */
    fun fusionar(
        favoritos: Set<Long>,
        albumes: Map<String, Set<Long>>,
        datos: DatosGuardados
    ): DatosGuardados {
        val alb = LinkedHashMap<String, Set<Long>>(albumes)
        for ((nombre, ids) in datos.albumes) alb[nombre] = (alb[nombre] ?: emptySet()) + ids
        return DatosGuardados(favoritos + datos.favoritos, alb, datos.privada, datos.claveHash, datos.claveSal, datos.perfilNombre, datos.perfilFoto, datos.papelera, datos.ajustes)
    }

    /** Copias del archivo en el canal, de la más nueva a la más vieja. */
    private suspend fun buscarCopias(
        c: TdlClient, canal: Long, limite: Int, soloPrimera: Boolean
    ): Pair<List<Copia>, Boolean> {
        c.getChat(chatId = canal)
        val copias = ArrayList<Copia>()
        var ultimo = 0L
        var revisados = 0
        var completo = true
        while (revisados < limite) {
            val r = c.getChatHistory(
                chatId = canal, fromMessageId = ultimo, offset = 0, limit = 100, onlyLocal = false
            )
            if (r !is TdlResult.Success) { completo = false; break }
            val msgs = r.result.messages.filterNotNull()
            if (msgs.isEmpty()) break
            for (m in msgs) {
                val cont = m.content
                if (cont is MessageDocument && cont.document.fileName == NOMBRE) {
                    copias.add(Copia(m.id, cont.document.document.id))
                }
            }
            if (soloPrimera && copias.isNotEmpty()) break
            revisados += msgs.size
            ultimo = msgs.last().id
        }
        return copias to completo
    }

    /** Busca la copia más reciente en el canal. Si la hay, la descarga y la devuelve. */
    suspend fun restaurar(ctx: Context): Resultado {
        val c = TelegramAuth.cliente ?: return Resultado.Fallo(txt(R.string.s_telegram_is_not_ready))
        val canal = try { buscarCanalExistente(ctx, c) } catch (e: Exception) { null }
            ?: return Resultado.Fallo(txt(R.string.s_your_mi_galer_a_channel_was))
        val (copias, completo) = try {
            buscarCopias(c, canal, 200_000, soloPrimera = true)
        } catch (e: Exception) {
            return Resultado.Fallo(txt(R.string.s_could_not_read_your_channel))
        }
        val ultima = copias.firstOrNull()
            ?: return if (completo) Resultado.NoHay else Resultado.Fallo(txt(R.string.s_could_not_read_your_whole_ch))
        val ruta = Miniaturas.rutaArchivo(c, ultima.archivoId)
            ?: return Resultado.Fallo(txt(R.string.s_could_not_download_the_backu))
        val texto = try {
            withContext(Dispatchers.IO) { File(ruta).readText() }
        } catch (e: Exception) {
            return Resultado.Fallo(txt(R.string.s_could_not_read_the_backup))
        }
        val datos = leer(texto) ?: return Resultado.Fallo(txt(R.string.s_the_backup_is_damaged))
        Documentos.restaurarDeCopia(ctx, texto)
        return Resultado.Hallado(datos)
    }

    /**
     * Sube la copia al canal (y borra las anteriores). Devuelve null si salió bien, o el motivo.
     * Si nada cambió desde la última vez, no hace nada (a menos que [forzar] sea true).
     */
    suspend fun subir(
        ctx: Context,
        favoritos: Set<Long>,
        albumes: Map<String, Set<Long>>,
        forzar: Boolean = false
    ): String? = cerrojo.withLock {
        val priv = Privada.leer(ctx)
        val clave = Privada.claveGuardada(ctx)
        val pNombre = PerfilLocal.nombre(ctx)
        val pFoto = PerfilLocal.fotoBase64(ctx)
        Papelera.iniciar(ctx)
        val pap = Papelera.estado.value
        val aju = AjustesApp.leer(ctx)
        val json = Documentos.agregarACopia(ctx, serializar(favoritos, albumes, priv, clave?.first, clave?.second, pNombre, pFoto, pap, aju))
        val huella = json.hashCode().toString() + ":" + json.length
        val previa = prefs(ctx).getString("datos_huella", null)
        if (!forzar) {
            if (previa == huella) return@withLock null
            if (previa == null && favoritos.isEmpty() && albumes.isEmpty() && priv.isEmpty() && clave == null && pNombre == null && pFoto == null && pap.isEmpty() && aju.isEmpty()) return@withLock null
        }
        val c = TelegramAuth.cliente ?: return@withLock txt(R.string.s_telegram_is_not_ready)
        val canal = try { buscarCanalExistente(ctx, c) } catch (e: Exception) { null }
            ?: return@withLock txt(R.string.s_your_mi_galer_a_channel_was)

        val carpeta = File(ctx.cacheDir, "datos").also { it.mkdirs() }
        val archivo = File(carpeta, NOMBRE)
        try {
            withContext(Dispatchers.IO) { archivo.writeText(json) }
            val r = c.sendMessage(
                chatId = canal,
                inputMessageContent = InputMessageDocument(
                    document = InputDocument(
                        document = InputFileLocal(path = archivo.path),
                        thumbnail = null,
                        disableContentTypeDetection = true
                    ),
                    caption = null
                )
            )
            if (r !is TdlResult.Success) {
                val f = r as TdlResult.Failure
                return@withLock txt(R.string.s_error_0_12, f.code, f.message)
            }
            val id = r.result.id
            var res: String? = null
            var intentos = 0
            while (res == null && intentos < 360) {
                res = Subidor.resultados.remove(id)
                if (res == null) {
                    delay(500)
                    intentos++
                }
            }
            if (res == null) return@withLock txt(R.string.s_no_confirmation_from_telegra2)
            if (res.isNotEmpty()) return@withLock res
        } finally {
            archivo.delete()
        }
        prefs(ctx).edit().putString("datos_huella", huella).apply()

        // Dejar solo la copia más reciente
        try {
            val (copias, _) = buscarCopias(c, canal, 300, soloPrimera = false)
            val viejas = copias.drop(1).map { it.mensajeId }
            if (viejas.isNotEmpty()) {
                c.deleteMessages(chatId = canal, messageIds = viejas.toLongArray(), revoke = true)
            }
        } catch (e: Exception) {
            // No es grave: quedan copias viejas y la próxima vez se limpian
        }
        null
    }
}
