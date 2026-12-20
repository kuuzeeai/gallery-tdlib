@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import android.app.Activity
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import android.content.ClipData
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import org.json.JSONArray
import org.json.JSONObject
import androidx.core.content.FileProvider
import java.io.File
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaPlayer
import android.provider.Settings
import android.view.Window
import android.util.LruCache
import android.widget.Toast
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import kotlin.math.abs
import kotlin.math.roundToInt
import dev.g000sha256.tdl.TdlClient
import dev.g000sha256.tdl.TdlResult
import dev.g000sha256.tdl.dto.MessageAnimation
import dev.g000sha256.tdl.dto.MessageDocument
import dev.g000sha256.tdl.dto.MessagePhoto
import dev.g000sha256.tdl.dto.MessageVideo
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

class ItemGaleria(
    val id: Long,
    val nombre: String,
    val esVideo: Boolean,
    val miniId: Int?,
    val archivoId: Int,
    val fecha: Int,
    val mini: ByteArray?,
    /** true si la foto es vertical según su miniatura de Telegram; null si no se sabe. */
    val vertical: Boolean? = null,
    /** Peso del archivo en bytes (0 si no se sabe). */
    val tamano: Long = 0L,
    /** Video grande partido en trozos de Telegram (en orden); null si es un solo archivo. */
    val partes: List<Parte>? = null
)

/** Un trozo de un video partido: archivo de Telegram y su peso. */
class Parte(val archivoId: Int, val tam: Long)

/** Mensajes de todos los trozos de cada video partido, por id del mensaje del trozo 1 (para borrarlos juntos). */
internal object MensajesPartes {
    val porPrimero = java.util.concurrent.ConcurrentHashMap<Long, List<Long>>()
}

internal class TrozoMsg(
    val n: Int, val de: Int, val msgId: Long, val fileId: Int, val tam: Long, val fecha: Int,
    val miniId: Int?, val mini: ByteArray?, val vertical: Boolean?, val nombre: String, val total: Long
)

internal val LEYENDA_PARTE = Regex("""#parte g=(\S+) n=(\d+)/(\d+) nombre=(.*) tam=(\d+)""")

private val EXT_IMG = listOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "bmp")

private val EXT_VID = listOf("mp4", "mov", "mkv", "webm", "3gp", "avi")

/** Telegram no respondió bien al leer el canal (red cortada, canal sin sincronizar...). */
internal class FalloCarga(mensaje: String) : Exception(mensaje)

internal suspend fun cargarItems(canal: Long, c: TdlClient): List<ItemGaleria> =
    leerCanal(canal, c, estricto = false)

/** Igual que cargarItems, pero si Telegram falla lanza FalloCarga en vez de devolver una lista vacía o a medias. */
internal suspend fun cargarItemsEstricto(canal: Long, c: TdlClient): List<ItemGaleria> =
    leerCanal(canal, c, estricto = true)

/** Hasta dónde se leyó un canal (para ir pidiendo más al deslizar) y los trozos de videos partidos que esperan el resto. */
internal class CursorCanal(var ultimo: Long = 0L, var termino: Boolean = false) {
    val pendientes = LinkedHashMap<String, ArrayList<TrozoMsg>>()
}

/** Lee el canal de a poco: devuelve al menos [minimo] elementos (o todos los que queden) desde donde quedó el cursor. */
internal suspend fun cargarPaginaEstricta(canal: Long, c: TdlClient, cursor: CursorCanal, minimo: Int = 60): List<ItemGaleria> =
    leerCanal(canal, c, estricto = true, desde = cursor.ultimo, maxItems = minimo, cursor = cursor, registrarPartes = false)

private suspend fun leerCanal(
    canal: Long, c: TdlClient, estricto: Boolean,
    desde: Long = 0L, maxItems: Int = 5000, cursor: CursorCanal? = null, registrarPartes: Boolean = true
): List<ItemGaleria> {
    val abierto = c.getChat(chatId = canal)
    if (estricto && abierto !is TdlResult.Success) throw FalloCarga(txt(R.string.s_could_not_open_the_channel))
    val lista = ArrayList<ItemGaleria>()
    val grupos = cursor?.pendientes ?: LinkedHashMap<String, ArrayList<TrozoMsg>>()
    var ultimo = desde
    while (lista.size < maxItems) {
        val r = c.getChatHistory(
            chatId = canal, fromMessageId = ultimo, offset = 0, limit = 100, onlyLocal = false
        )
        if (r !is TdlResult.Success) {
            if (estricto) throw FalloCarga(txt(R.string.s_could_not_read_the_channel))
            break
        }
        val msgs = r.result.messages.filterNotNull()
        if (msgs.isEmpty()) { cursor?.termino = true; break }
        for (m in msgs) {
            val cont = m.content
            if (cont is MessageDocument) {
                val d = cont.document
                val partido = LEYENDA_PARTE.matchEntire(cont.caption.text.trim())
                if (partido != null) {
                    val (g, n, de, nom, tot) = partido.destructured
                    val an0 = d.thumbnail?.width ?: d.minithumbnail?.width ?: 0
                    val al0 = d.thumbnail?.height ?: d.minithumbnail?.height ?: 0
                    grupos.getOrPut(g) { ArrayList() }.add(
                        TrozoMsg(
                            n.toInt(), de.toInt(), m.id, d.document.id, d.document.size.toLong(), m.date,
                            d.thumbnail?.file?.id, d.minithumbnail?.data,
                            if (an0 > 0 && al0 > 0) al0 > an0 else null, nom, tot.toLong()
                        )
                    )
                    continue
                }
                val ext = d.fileName.substringAfterLast('.', "").lowercase()
                val vid = d.mimeType.startsWith("video/") || ext in EXT_VID
                val img = d.mimeType.startsWith("image/") || ext in EXT_IMG
                if (vid || img) {
                    val an = d.thumbnail?.width ?: d.minithumbnail?.width ?: 0
                    val al = d.thumbnail?.height ?: d.minithumbnail?.height ?: 0
                    lista.add(
                        ItemGaleria(
                            m.id, d.fileName, vid, d.thumbnail?.file?.id,
                            d.document.id, m.date, d.minithumbnail?.data,
                            if (an > 0 && al > 0) al > an else null,
                            tamano = d.document.size.toLong()
                        )
                    )
                }
            } else if (cursor != null) {
                // Canal extra: también fotos, videos y GIF enviados de forma normal
                when (cont) {
                    is MessagePhoto -> {
                        val ps = cont.photo.sizes.filterNotNull()
                        val grande = ps.maxByOrNull { it.width * it.height }
                        if (grande != null) {
                            val chica = ps.sortedBy { it.width * it.height }
                                .firstOrNull { maxOf(it.width, it.height) >= 320 } ?: grande
                            lista.add(
                                ItemGaleria(
                                    m.id, "foto_${m.id}.jpg", false, chica.photo.id, grande.photo.id, m.date,
                                    cont.photo.minithumbnail?.data,
                                    if (grande.width > 0 && grande.height > 0) grande.height > grande.width else null,
                                    tamano = grande.photo.size.toLong()
                                )
                            )
                        }
                    }
                    is MessageVideo -> {
                        val v = cont.video
                        lista.add(
                            ItemGaleria(
                                m.id, v.fileName.ifEmpty { "video_${m.id}.mp4" }, true, v.thumbnail?.file?.id,
                                v.video.id, m.date, v.minithumbnail?.data,
                                if (v.width > 0 && v.height > 0) v.height > v.width else null,
                                tamano = v.video.size.toLong()
                            )
                        )
                    }
                    is MessageAnimation -> {
                        val a = cont.animation
                        lista.add(
                            ItemGaleria(
                                m.id, a.fileName.ifEmpty { "animacion_${m.id}.mp4" }, true, a.thumbnail?.file?.id,
                                a.animation.id, m.date, a.minithumbnail?.data,
                                if (a.width > 0 && a.height > 0) a.height > a.width else null,
                                tamano = a.animation.size.toLong()
                            )
                        )
                    }
                    else -> {}
                }
            }
        }
        ultimo = msgs.last().id
    }
    // Videos partidos: un solo elemento por grupo, solo si están todos los trozos
    var huboPartes = false
    val itGrupos = grupos.values.iterator()
    while (itGrupos.hasNext()) {
        val ps = itGrupos.next()
        val ord = ps.sortedBy { it.n }
        if (ord.map { it.n } != (1..ord[0].de).toList()) continue
        if (cursor != null) itGrupos.remove()
        huboPartes = true
        val p1 = ord[0]
        if (registrarPartes) MensajesPartes.porPrimero[p1.msgId] = ord.map { it.msgId }
        lista.add(
            ItemGaleria(
                p1.msgId, p1.nombre, true, p1.miniId, p1.fileId, p1.fecha, p1.mini, p1.vertical,
                tamano = p1.total, partes = ord.map { Parte(it.fileId, it.tam) }
            )
        )
    }
    if (huboPartes) lista.sortByDescending { it.fecha }
    cursor?.ultimo = ultimo
    return lista
}

/** Favoritos guardados en el teléfono (solo marca visual, no toca Telegram). */
object Favoritos {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)

    fun leer(ctx: Context): Set<Long> =
        prefs(ctx).getStringSet("favoritos", emptySet())!!.mapNotNull { it.toLongOrNull() }.toSet()

    fun guardar(ctx: Context, ids: Set<Long>) {
        prefs(ctx).edit().putStringSet("favoritos", ids.map { it.toString() }.toSet()).apply()
    }
}

/** Carpetas propias de la app (solo en el teléfono): nombre -> ids de los mensajes dentro. */
object Carpetas {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)

    fun leer(ctx: Context): Map<String, Set<Long>> {
        val txt = prefs(ctx).getString("carpetas", null) ?: return emptyMap()
        return try {
            val o = JSONObject(txt)
            val m = LinkedHashMap<String, Set<Long>>()
            for (k in o.keys()) {
                val a = o.getJSONArray(k)
                val ids = HashSet<Long>()
                for (i in 0 until a.length()) ids.add(a.getLong(i))
                m[k] = ids
            }
            m
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun guardar(ctx: Context, carpetas: Map<String, Set<Long>>) {
        val o = JSONObject()
        for ((k, v) in carpetas) {
            val a = JSONArray()
            v.forEach { a.put(it) }
            o.put(k, a)
        }
        prefs(ctx).edit().putString("carpetas", o.toString()).apply()
    }
}
