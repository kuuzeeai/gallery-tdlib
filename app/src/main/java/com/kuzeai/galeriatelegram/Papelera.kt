@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.g000sha256.tdl.TdlResult
import kotlin.math.ceil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Papelera: lo que se "elimina" desde la galería deja de verse en todas las pantallas pero sigue
 * en tu canal de Telegram. A los 30 días se borra de verdad del canal. Antes de eso se puede
 * restaurar o borrar definitivamente desde Ajustes > Papelera.
 * En el teléfono solo se guarda qué mensajes están en la papelera y desde cuándo.
 */
object Papelera {
    const val DIAS = 30
    private const val VIDA_MS = DIAS * 24L * 60L * 60L * 1000L
    private const val DIA_MS = 24L * 60L * 60L * 1000L

    private val _estado = MutableStateFlow<Map<Long, Long>>(emptyMap())

    /** id del mensaje -> momento (en milisegundos) en que se mandó a la papelera. */
    val estado: StateFlow<Map<Long, Long>> = _estado
    private var cargada = false

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)

    fun iniciar(ctx: Context) {
        if (cargada) return
        cargada = true
        _estado.value = prefs(ctx).getStringSet("papelera", emptySet())!!.mapNotNull {
            val p = it.split(":")
            val id = p.getOrNull(0)?.toLongOrNull()
            val t = p.getOrNull(1)?.toLongOrNull()
            if (id != null && t != null) id to t else null
        }.toMap()
    }

    private fun guardar(ctx: Context, nuevo: Map<Long, Long>) {
        prefs(ctx).edit().putStringSet("papelera", nuevo.map { "${it.key}:${it.value}" }.toSet()).apply()
        _estado.value = nuevo
    }

    fun enviar(ctx: Context, ids: Collection<Long>) {
        iniciar(ctx)
        val ahora = System.currentTimeMillis()
        guardar(ctx, _estado.value + ids.associateWith { ahora })
    }

    /** Junta lo restaurado de la copia del canal con lo que ya había (id -> momento en que se envió). */
    fun restaurar(ctx: Context, restaurado: Map<Long, Long>) {
        iniciar(ctx)
        guardar(ctx, restaurado + _estado.value)
    }

    fun quitar(ctx: Context, ids: Collection<Long>) {
        iniciar(ctx)
        guardar(ctx, _estado.value - ids.toSet())
    }

    private val _borrados = MutableStateFlow<Set<Long>>(emptySet())

    /** Borrados definitivamente desde la galería: hay que sacarlos de la lista. */
    val borrados: StateFlow<Set<Long>> = _borrados
    private val fondo = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main
    )

    /** Borra sin esperar los 30 días. Si falla, el elemento se queda en la papelera. */
    fun eliminarYa(ctx: Context, ids: Collection<Long>) {
        enviar(ctx, ids)
        val app = ctx.applicationContext
        fondo.launch {
            try {
                _borrados.value = _borrados.value + borrarDeTelegram(app, ids)
            } catch (e: Exception) {
            }
        }
    }

    /** Los que ya cumplieron los 30 días. */
    fun vencidos(): Set<Long> {
        val limite = System.currentTimeMillis() - VIDA_MS
        return _estado.value.filter { it.value <= limite }.keys
    }

    fun diasRestantes(desde: Long): Int =
        ceil((desde + VIDA_MS - System.currentTimeMillis()).toDouble() / DIA_MS).toInt().coerceIn(0, DIAS)

    /** Borra de verdad los mensajes del canal. Devuelve los que sí se pudieron borrar. */
    suspend fun borrarDeTelegram(ctx: Context, ids: Collection<Long>): Set<Long> {
        val c = TelegramAuth.cliente ?: return emptySet()
        val canal = prefs(ctx).getLong("canal_id", 0L)
        if (canal == 0L) return emptySet()
        val pedidos = ids.toSet()
        // Videos partidos: se borran también los mensajes de los demás trozos
        var todos = pedidos
        var cargado = false
        for (id in pedidos) {
            if (MensajesPartes.porPrimero.containsKey(id)) continue
            val m = c.getMessage(chatId = canal, messageId = id)
            val cont = (m as? TdlResult.Success)?.result?.content
            val esParte = cont is dev.g000sha256.tdl.dto.MessageDocument && LEYENDA_PARTE.matchEntire(cont.caption.text.trim()) != null
            if (esParte && !cargado) {
                cargado = true
                try { cargarItems(canal, c) } catch (_: Exception) {}
            }
        }
        todos = pedidos.flatMap { MensajesPartes.porPrimero[it] ?: listOf(it) }.toSet()
        val borrados = HashSet<Long>()
        for (grupo in todos.toList().chunked(100)) {
            val r = c.deleteMessages(chatId = canal, messageIds = grupo.toLongArray(), revoke = true)
            if (r !is TdlResult.Success) break
            borrados.addAll(grupo)
        }
        return pedidos.filter { id -> (MensajesPartes.porPrimero[id] ?: listOf(id)).all { it in borrados } }.toSet()
    }
}

/** Pantalla completa de la papelera: se eligen elementos para restaurarlos o borrarlos para siempre. */
@Composable
fun PantallaPapelera(
    modifier: Modifier = Modifier,
    elementos: List<ItemGaleria>?,
    papelera: Map<Long, Long>,
    favoritos: Set<Long>,
    alBorrarDefinitivo: (Set<Long>) -> Unit,
    alCerrar: () -> Unit
) {
    val ctx = LocalContext.current
    val alcance = rememberCoroutineScope()
    val estado = rememberLazyGridState()
    val lista = remember(elementos, papelera) {
        elementos?.filter { it.id in papelera } ?: emptyList()
    }
    var marcados by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val elegidos = remember(lista, marcados) { lista.filter { it.id in marcados }.map { it.id }.toSet() }
    var confirmar by remember { mutableStateOf<Set<Long>?>(null) }
    var trabajando by remember { mutableStateOf(false) }
    var abierto by remember { mutableStateOf<ItemGaleria?>(null) }
    val masProximo = remember(lista, papelera) {
        lista.minOfOrNull { Papelera.diasRestantes(papelera[it.id] ?: 0L) }
    }
    val insignias = remember(lista, papelera) {
        lista.associate {
            val d = Papelera.diasRestantes(papelera[it.id] ?: 0L)
            it.id to (if (d == 0) txt(R.string.s_today) else "$d d")
        }
    }
    BackHandler { if (marcados.isNotEmpty()) marcados = emptySet() else alCerrar() }

    val alternar = { x: ItemGaleria ->
        marcados = if (x.id in marcados) marcados - x.id else marcados + x.id
    }

    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Box(modifier.fillMaxSize().fondoVivo().pointerInput(Unit) {}) {
        Column(Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection)) {
            BarraPantalla(
                titulo = txt(R.string.s_trash),
                subtitulo = textoCantidad(lista.size),
                alVolver = alCerrar,
                scroll = scroll
            ) {
                if (lista.isNotEmpty()) {
                    TextButton(onClick = { marcados = lista.map { it.id }.toSet() }) { Text(txt(R.string.s_all)) }
                    IconButton(
                        enabled = !trabajando,
                        onClick = { confirmar = lista.map { it.id }.toSet() }
                    ) { Icon(pintor(R.drawable.ic_borrar), contentDescription = txt(R.string.s_empty_trash)) }
                }
            }
            Box(Modifier.fillMaxSize()) {
                if (lista.isEmpty()) {
                    EstadoVacio(
                        R.drawable.ic_borrar,
                        txt(R.string.s_the_trash_is_empty),
                        txt(R.string.s_what_you_delete_from_the_gal, Papelera.DIAS),
                        Modifier.align(Alignment.Center)
                    )
                } else {
                    Cuadricula(
                        lista = lista,
                        estado = estado,
                        conCarrusel = false,
                        favoritos = favoritos,
                        insignias = insignias,
                        cabecera = {
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
                            ) {
                                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(pintor(R.drawable.ic_info), null, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        txt(R.string.s_items_are_removed_from_teleg, Papelera.DIAS) +
                                            (masProximo?.let { txt(R.string.s_next_one_in_0, it) + if (it == 1) txt(R.string.s_day) else txt(R.string.s_days) } ?: ""),
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(start = 16.dp)
                                    )
                                }
                            }
                        },
                        seleccion = elegidos,
                        alSeleccionar = alternar,
                        alTocar = { abierto = it }
                    )
                }
                // Barra flotante de abajo: solo aparece al elegir algo
                if (elegidos.isNotEmpty()) Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 6.dp
                ) {
                    Row(
                        Modifier.padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { marcados = emptySet() }) {
                            Icon(pintor(R.drawable.ic_cerrar), contentDescription = txt(R.string.s_cancel))
                        }
                        Text(
                            "${elegidos.size}",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(start = 4.dp, end = 16.dp)
                        )
                        FilledTonalButton(
                            onClick = {
                                Papelera.quitar(ctx, elegidos)
                                Toast.makeText(
                                    ctx,
                                    if (elegidos.size == 1) txt(R.string.s_restored) else txt(R.string.s_0_restored, elegidos.size),
                                    Toast.LENGTH_SHORT
                                ).show()
                                marcados = emptySet()
                            }
                        ) { Text(txt(R.string.s_restore)) }
                        IconButton(enabled = !trabajando, onClick = { confirmar = elegidos }) {
                            Icon(pintor(R.drawable.ic_borrar), contentDescription = txt(R.string.s_delete_permanently))
                        }
                    }
                }
            }
        }
    }

    abierto?.let { item ->
        Visor(
            item = item,
            lista = lista,
            alBorrado = {},
            favoritos = favoritos,
            alFavorito = {},
            carpetas = emptyMap(),
            alAlternar = { _, _ -> },
            alNueva = { _, _ -> },
            cerrar = { abierto = null },
            soloVer = true
        )
    }

    confirmar?.let { ids ->
        DialogoApp(
            onDismissRequest = { confirmar = null },
            title = {
                Text(
                    if (ids.size == 1) txt(R.string.s_delete_1_item_forever)
                    else txt(R.string.s_delete_0_items_forever, ids.size)
                )
            },
            text = {
                Text(
                    txt(R.string.s_they_will_be_deleted_from_yo) +
                        txt(R.string.s_copies_on_your_phone_are_not)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmar = null
                    trabajando = true
                    alcance.launch {
                        val borrados = Papelera.borrarDeTelegram(ctx, ids)
                        trabajando = false
                        if (borrados.isNotEmpty()) {
                            alBorrarDefinitivo(borrados)
                            marcados = marcados - borrados
                        }
                        Toast.makeText(
                            ctx,
                            when {
                                borrados.isEmpty() -> txt(R.string.s_could_not_delete)
                                borrados.size == ids.size -> txt(R.string.s_permanently_deleted)
                                else -> txt(R.string.s_deleted_0_of_1, borrados.size, ids.size)
                            },
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }) { Text(txt(R.string.s_delete2)) }
            },
            dismissButton = { TextButton(onClick = { confirmar = null }) { Text(txt(R.string.s_cancel)) } }
        )
    }

    if (trabajando) {
        DialogoApp(
            onDismissRequest = {},
            title = { Text(txt(R.string.s_deleting)) },
            text = { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) },
            confirmButton = {}
        )
    }
}
