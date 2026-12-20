package com.kuzeai.galeriatelegram

import android.content.Context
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
class CanalExtra(val id: Long, val nombre: String)

/** Canales extra guardados en el teléfono, con sus propios favoritos y carpetas. */
object CanalesExtra {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)

    fun leer(ctx: Context): List<CanalExtra> {
        val t = prefs(ctx).getString("canales_extra", null) ?: return emptyList()
        return try {
            val a = JSONArray(t)
            (0 until a.length()).map { val o = a.getJSONObject(it); CanalExtra(o.getLong("id"), o.getString("nombre")) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun guardar(ctx: Context, lista: List<CanalExtra>) {
        val a = JSONArray()
        lista.forEach { a.put(JSONObject().put("id", it.id).put("nombre", it.nombre)) }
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

/** Burbujas arriba del inicio: «Mi Galería», cada canal extra y «+» para agregar otro. */
@Composable
internal fun BarraCanales(
    canales: List<CanalExtra>,
    elegido: Long?,
    alElegir: (Long?) -> Unit,
    alAgregar: () -> Unit,
    alQuitar: (CanalExtra) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            .padding(start = 4.dp, end = 4.dp, top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = elegido == null,
            onClick = { alElegir(null) },
            shape = CircleShape,
            label = { Text(txt(R.string.s_main_channel)) }
        )
        canales.forEach { c ->
            val activo = elegido == c.id
            FilterChip(
                selected = activo,
                onClick = { alElegir(c.id) },
                shape = CircleShape,
                label = { Text(c.nombre, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 160.dp)) },
                trailingIcon = if (activo) {
                    {
                        Icon(
                            painterResource(R.drawable.ic_cerrar),
                            contentDescription = txt(R.string.s_remove_channel),
                            modifier = Modifier.size(18.dp).clickable { alQuitar(c) }
                        )
                    }
                } else null
            )
        }
        AssistChip(
            onClick = alAgregar,
            shape = CircleShape,
            label = { Text("+ " + txt(R.string.s_add_channel)) }
        )
    }
}

private class ChatElegible(val id: Long, val titulo: String)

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
                    if (chat.result.type is ChatTypeSupergroup) salida.add(ChatElegible(id, chat.result.title))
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
                                        .clickable { alElegir(CanalExtra(ch.id, ch.titulo)) }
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
