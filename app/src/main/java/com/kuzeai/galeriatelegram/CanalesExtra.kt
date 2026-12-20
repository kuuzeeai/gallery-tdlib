package com.kuzeai.galeriatelegram

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.g000sha256.tdl.TdlResult
import dev.g000sha256.tdl.dto.*
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

/** Un canal (o grupo) extra que se quiere ver en la galería, solo para mirar fotos y videos. */
class CanalExtra(val id: Long, val nombre: String, val foto: Int? = null)

/** Canales extra guardados en el teléfono, con sus propios favoritos y carpetas. */
object CanalesExtra {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)

    fun leer(ctx: Context): List<CanalExtra> {
        val t = prefs(ctx).getString("canales_extra", null) ?: return emptyList()
        return try {
            val a = JSONArray(t)
            (0 until a.length()).map { val o = a.getJSONObject(it); CanalExtra(o.getLong("id"), o.getString("nombre"), if (o.has("foto")) o.getInt("foto") else null) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun guardar(ctx: Context, lista: List<CanalExtra>) {
        val a = JSONArray()
        lista.forEach { a.put(JSONObject().put("id", it.id).put("nombre", it.nombre).also { o -> it.foto?.let { f -> o.put("foto", f) } }) }
        prefs(ctx).edit().putString("canales_extra", a.toString()).apply()
    }

    fun favoritos(ctx: Context, canal: Long): Set<Long> =
        prefs(ctx).getStringSet("fav_canal_$canal", emptySet())!!.mapNotNull { it.toLongOrNull() }.toSet()

    fun guardarFavoritos(ctx: Context, canal: Long, ids: Set<Long>) {
        prefs(ctx).edit().putStringSet("fav_canal_$canal", ids.map { it.toString() }.toSet()).apply()
    }

    fun carpetas(ctx: Context, canal: Long): Map<String, Set<Long>> {
        val t = prefs(ctx).getString("car_canal_$canal", null) ?: return emptyMap()
        return try {
            val o = JSONObject(t)
            val m = LinkedHashMap<String, Set<Long>>()
            for (k in o.keys()) {
                val a = o.getJSONArray(k)
                m[k] = (0 until a.length()).map { a.getLong(it) }.toSet()
            }
            m
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun guardarCarpetas(ctx: Context, canal: Long, m: Map<String, Set<Long>>) {
        val o = JSONObject()
        m.forEach { (k, v) -> o.put(k, JSONArray(v.toList())) }
        prefs(ctx).edit().putString("car_canal_$canal", o.toString()).apply()
    }

    /** Olvida un canal y sus favoritos y carpetas (en Telegram no se toca nada). */
    fun olvidar(ctx: Context, canal: Long) {
        guardar(ctx, leer(ctx).filter { it.id != canal })
        prefs(ctx).edit().remove("fav_canal_$canal").remove("car_canal_$canal").apply()
    }
}

/** Lo que la galería necesita para mostrar un canal extra (solo ver). */
internal class ControlExtra(
    val fallo: Boolean,
    val reintentar: () -> Unit,
    val refrescar: suspend () -> Unit
)

/** Foto del canal: se pide a Telegram por su id (y se guarda en disco); null mientras carga o si no tiene. */
@Composable
private fun fotoDeCanal(canal: Long, guardado: Int?): Bitmap? {
    var b by remember(canal) { mutableStateOf<Bitmap?>(guardado?.let { Miniaturas.cacheado(it) }) }
    LaunchedEffect(canal) {
        if (b != null) return@LaunchedEffect
        val cl = TelegramAuth.cliente ?: return@LaunchedEffect
        val ch = cl.getChat(chatId = canal)
        val f = (if (ch is TdlResult.Success) ch.result.photo?.small?.id else null) ?: guardado
        if (f != null) b = Miniaturas.bitmap(cl, f, 160, true)
    }
    return b
}

/** Círculo con la portada del canal y su nombre debajo; el elegido lleva un aro de color. */
@Composable
private fun Burbuja(
    nombre: String,
    foto: Bitmap?,
    icono: Int?,
    inicial: String,
    elegida: Boolean,
    alTocar: () -> Unit,
    alMantener: (() -> Unit)? = null
) {
    val col = MaterialTheme.colorScheme
    Column(
        Modifier.width(76.dp).pointerInput(alMantener != null) {
            detectTapGestures(onTap = { alTocar() }, onLongPress = { alMantener?.invoke() })
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            Modifier.size(64.dp)
                .border(if (elegida) 3.dp else 1.dp, if (elegida) col.primary else col.outlineVariant, CircleShape)
                .padding(5.dp)
                .clip(CircleShape)
                .background(col.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            if (foto != null) {
                Image(foto.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else if (icono != null) {
                Icon(painterResource(icono), null, Modifier.size(28.dp), tint = col.onSecondaryContainer)
            } else {
                Text(inicial, style = MaterialTheme.typography.titleLarge, color = col.onSecondaryContainer)
            }
        }
        Text(
            nombre,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (elegida) col.primary else col.onSurface
        )
    }
}

/** Burbujas arriba del inicio: «Mi Galería», cada canal extra (mantén pulsado para quitarlo) y «+». */
@Composable
internal fun BarraCanales(
    canales: List<CanalExtra>,
    elegido: Long?,
    alElegir: (Long?) -> Unit,
    alAgregar: () -> Unit,
    alQuitar: (CanalExtra) -> Unit
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var principal by remember { mutableStateOf<Bitmap?>(null) }
    val iconoApp = remember {
        try {
            val d = ctx.packageManager.getApplicationIcon(ctx.packageName)
            Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888).also {
                d.setBounds(0, 0, 160, 160)
                d.draw(android.graphics.Canvas(it))
            }
        } catch (_: Exception) {
            null
        }
    }
    LaunchedEffect(Unit) {
        val cl = TelegramAuth.cliente ?: return@LaunchedEffect
        val id = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE).getLong("canal_id", 0L)
        if (id == 0L) return@LaunchedEffect
        val ch = cl.getChat(chatId = id)
        val f = if (ch is TdlResult.Success) ch.result.photo?.small?.id else null
        if (f != null) principal = Miniaturas.bitmap(cl, f, 160, true)
    }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Burbuja(txt(R.string.s_main_channel), principal ?: iconoApp, R.drawable.ic_galeria, "M", elegido == null, { alElegir(null) })
        canales.forEach { c ->
            Burbuja(
                nombre = c.nombre,
                foto = fotoDeCanal(c.id, c.foto),
                icono = null,
                inicial = c.nombre.take(1).uppercase(),
                elegida = elegido == c.id,
                alTocar = { alElegir(c.id) },
                alMantener = { alQuitar(c) }
            )
        }
        Burbuja(txt(R.string.s_add_channel), null, null, "+", false, alAgregar)
    }
}

private class ChatElegible(val id: Long, val titulo: String, val foto: Int?)

/** Lista los canales y grupos de tu cuenta para elegir cuál agregar. */
@Composable
internal fun DialogoAgregarCanal(
    excluir: Set<Long>,
    alElegir: (CanalExtra) -> Unit,
    cerrar: () -> Unit
) {
    var chats by remember { mutableStateOf<List<ChatElegible>?>(null) }
    var filtro by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val c = TelegramAuth.cliente
        if (c == null) { chats = emptyList(); return@LaunchedEffect }
        try {
            for (i in 1..20) {
                val r = c.loadChats(chatList = ChatListMain(), limit = 100)
                if (r is TdlResult.Failure) break
            }
            val lista = c.getChats(chatList = ChatListMain(), limit = 500)
            val salida = ArrayList<ChatElegible>()
            if (lista is TdlResult.Success) {
                for (id in lista.result.chatIds) {
                    if (id in excluir) continue
                    val chat = c.getChat(chatId = id)
                    if (chat !is TdlResult.Success) continue
                    if (chat.result.type is ChatTypeSupergroup) salida.add(ChatElegible(id, chat.result.title, chat.result.photo?.small?.id))
                }
            }
            chats = salida
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            chats = emptyList()
        }
    }
    DialogoApp(
        onDismissRequest = cerrar,
        title = { Text(txt(R.string.s_add_channel)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val lista = chats
                if (lista == null) {
                    CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                } else {
                    OutlinedTextField(
                        value = filtro,
                        onValueChange = { filtro = it },
                        singleLine = true,
                        placeholder = { Text(txt(R.string.s_search_channel)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    val vistos = lista.filter { it.titulo.contains(filtro, ignoreCase = true) }
                    if (vistos.isEmpty()) {
                        Text(txt(R.string.s_no_channels_found))
                    } else {
                        LazyColumn(Modifier.heightIn(max = 320.dp)) {
                            items(vistos, key = { it.id }) { ch ->
                                Text(
                                    ch.titulo,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.fillMaxWidth()
                                        .clickable { alElegir(CanalExtra(ch.id, ch.titulo, ch.foto)) }
                                        .padding(vertical = 12.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = cerrar) { Text(txt(R.string.s_close)) } }
    )
}
