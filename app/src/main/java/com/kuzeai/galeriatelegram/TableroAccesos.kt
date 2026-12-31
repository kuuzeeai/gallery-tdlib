package com.kuzeai.galeriatelegram

import android.content.Context
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

/** Un cajón del tablero: ancho en columnas y alto en filas. Los álbumes pueden ser más altos. */
internal data class Cajon(val id: String, val w: Int, val h: Int)

private fun esAlbum(id: String) = id == "crear" || id.startsWith("album:")
private fun altoMinimo(id: String) = if (esAlbum(id)) 2 else 1
private fun altoMaximo(id: String) = if (esAlbum(id)) 6 else 3

internal data class Tablero(val cajones: List<Cajon>, val clave: String = "tablero2", val columnas: Int = 4) {
    fun guardar(ctx: Context) {
        val datos = org.json.JSONArray()
        cajones.forEach { datos.put(org.json.JSONArray().put(it.id).put(it.w).put(it.h)) }
        ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE).edit()
            .putString(clave, datos.toString()).apply()
    }

    /** Quita los álbumes que ya no existen y pone los nuevos antes de "Crear álbum". */
    fun completar(albumes: List<String>): Tablero {
        val ids = albumes.map { "album:$it" }
        val lista = cajones.filter { !it.id.startsWith("album:") || it.id in ids }.toMutableList()
        val nuevos = ids.filter { id -> lista.none { it.id == id } }.map { Cajon(it, 2, if (columnas == 6) 2 else 3) }
        lista.addAll(lista.indexOfFirst { it.id == "crear" }.coerceAtLeast(0), nuevos)
        return copy(cajones = lista)
    }

    companion object {
        /** Los cajones de la carpeta privada: solo sus álbumes y "Crear álbum", guardados aparte. */
        fun leerPrivado(ctx: Context): Tablero {
            val clave = "tableroPrivado3" // 6 columnas: tres álbumes por fila
            val texto = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE).getString(clave, null)
            val guardados = texto?.let {
                runCatching {
                    val a = org.json.JSONArray(it)
                    (0 until a.length()).map { i ->
                        val x = a.getJSONArray(i)
                        Cajon(x.getString(0), x.getInt(1).coerceIn(1, 6), x.getInt(2).coerceIn(2, 6))
                    }
                }.getOrNull()
            }.orEmpty().distinctBy { it.id }
            val crear = if (guardados.any { it.id == "crear" }) emptyList() else listOf(Cajon("crear", 2, 2))
            return Tablero(guardados + crear, clave, 6)
        }

        fun leer(ctx: Context, ordenBurbujas: List<String>): Tablero {
            val base = listOf(Cajon("favoritos", 2, 3), Cajon("organizar", 2, 3)) +
                (ordenBurbujas + OrdenBurbujas.porDefecto).distinct().map { Cajon(it, 2, 1) }
            val p = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)
            val nuevo = p.getString("tablero2", null)?.let { texto ->
                runCatching {
                    val a = org.json.JSONArray(texto)
                    (0 until a.length()).map {
                        val x = a.getJSONArray(it)
                        Cajon(x.getString(0), x.getInt(1), x.getInt(2))
                    }
                }.getOrNull()
            }
            // Lo guardado por la versión anterior (solo los accesos)
            val viejo = p.getString("tablero", null).orEmpty().split(",").mapNotNull { t ->
                val x = t.split(":")
                if (x.size != 3) null else Cajon(x[0], x[1].toIntOrNull() ?: 2, x[2].toIntOrNull() ?: 1)
            }
            val guardados = (nuevo ?: viejo)
                .filter { c -> c.id.startsWith("album:") || c.id == "crear" || base.any { it.id == c.id } }
                .map { Cajon(it.id, it.w.coerceIn(1, 4), it.h.coerceIn(altoMinimo(it.id), altoMaximo(it.id))) }
                .distinctBy { it.id }
            val lista = (guardados + base.filter { b -> guardados.none { it.id == b.id } }).toMutableList()
            if (lista.none { it.id == "crear" }) {
                val alFinal = p.getBoolean("tablero_arriba", false)
                lista.add(if (alFinal) lista.size else 0, Cajon("crear", 2, 3))
            }
            return Tablero(lista)
        }
    }
}

internal data class DatosCajon(
    val icono: Int,
    val texto: String,
    val alTocar: () -> Unit,
    val contenido: (@Composable () -> Unit)? = null
)

/** Coloca cada cajón en el primer hueco libre; devuelve (columna, fila) por id. */
private fun acomodar(cajones: List<Cajon>, columnas: Int): Map<String, Pair<Int, Int>> {
    val usadas = HashSet<Pair<Int, Int>>()
    return cajones.associate { c ->
        var fila = 0
        var col = -1
        while (col < 0) {
            col = (0..columnas - c.w).firstOrNull { x ->
                (x until x + c.w).all { i -> (fila until fila + c.h).all { j -> (i to j) !in usadas } }
            } ?: -1
            if (col < 0) fila++
        }
        for (i in col until col + c.w) for (j in fila until fila + c.h) usadas.add(i to j)
        c.id to (col to fila)
    }
}

/**
 * Cajones de acceso: mantener presionado para editar, arrastrar para mover y
 * tirar de la esquina para cambiar el tamaño.
 */
@Composable
internal fun TableroAccesos(
    tablero: Tablero,
    datos: Map<String, DatosCajon>,
    editando: Boolean,
    alEditar: (Boolean) -> Unit,
    alCambiar: (Tablero) -> Unit
) {
    val ctx = LocalContext.current
    val vibrar = LocalHapticFeedback.current
    val actual by rememberUpdatedState(tablero)
    val cambiar by rememberUpdatedState(alCambiar)
    var moviendo by remember { mutableStateOf<String?>(null) }
    var estirando by remember { mutableStateOf<String?>(null) }
    var punto by remember { mutableStateOf(Offset.Zero) }

    Column(Modifier.fillMaxWidth()) {
        if (editando) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { alEditar(false) }) { Text(txt(R.string.s_tiles_done)) }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val hueco = 8.dp
            val columna = (maxWidth - hueco * (tablero.columnas - 1)) / tablero.columnas
            val fila = 52.dp
            val d = LocalDensity.current
            val pasoX = with(d) { (columna + hueco).toPx() }
            val pasoY = with(d) { (fila + hueco).toPx() }
            val huecoPx = with(d) { hueco.toPx() }
            val sitios = acomodar(tablero.cajones, tablero.columnas)
            val filas = tablero.cajones.maxOfOrNull { sitios.getValue(it.id).second + it.h } ?: 0
            val altoTotal by animateDpAsState((fila + hueco) * filas - hueco, spring(0.8f, 400f), label = "alto")

            Box(Modifier.fillMaxWidth().height(altoTotal.coerceAtLeast(0.dp))) {
                for (c in tablero.cajones) key(c.id) {
                    val info = datos.getValue(c.id)
                    val (col, f) = sitios.getValue(c.id)
                    val meX = c.id == moviendo
                    val esEstirado = c.id == estirando
                    val x = if (meX) with(d) { punto.x.toDp() } else (columna + hueco) * col
                    val y = if (meX) with(d) { punto.y.toDp() } else (fila + hueco) * f
                    val ancho = if (esEstirado) with(d) { punto.x.toDp() } else columna * c.w + hueco * (c.w - 1)
                    val alto = if (esEstirado) with(d) { punto.y.toDp() } else fila * c.h + hueco * (c.h - 1)
                    val rebote = spring<Dp>(dampingRatio = 0.7f, stiffness = 380f)
                    val ax by animateDpAsState(x, if (meX) snap() else rebote, label = "x")
                    val ay by animateDpAsState(y, if (meX) snap() else rebote, label = "y")
                    val aw by animateDpAsState(ancho, if (esEstirado) snap() else rebote, label = "w")
                    val ah by animateDpAsState(alto, if (esEstirado) snap() else rebote, label = "h")
                    val tocar by rememberUpdatedState(info.alTocar)
                    val edita by rememberUpdatedState(editando)
                    val px by rememberUpdatedState(pasoX)
                    val py by rememberUpdatedState(pasoY)
                    var centro by remember { mutableStateOf(Offset.Unspecified) }
                    val forma = RoundedCornerShape(26.dp)

                    Box(
                        Modifier.offset(ax, ay).size(aw.coerceAtLeast(0.dp), ah.coerceAtLeast(0.dp))
                            .zIndex(if (meX || esEstirado) 1f else 0f)
                    ) {
                        Box(
                            Modifier.fillMaxSize()
                                .onGloballyPositioned { centro = it.boundsInWindow().center }
                                .clip(forma)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .then(if (editando) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, forma) else Modifier)
                                .semantics { onClick { tocar(); true } }
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onLongPress = {},
                                        onTap = { if (!edita) { OrigenToque.ultimo = centro; tocar() } }
                                    )
                                }
                                .pointerInput(Unit) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            vibrar.performHapticFeedback(HapticFeedbackType.LongPress)
                                            alEditar(true)
                                            val s = acomodar(actual.cajones, actual.columnas).getValue(c.id)
                                            punto = Offset(s.first * px, s.second * py)
                                            moviendo = c.id
                                        },
                                        onDragEnd = { moviendo = null; actual.guardar(ctx) },
                                        onDragCancel = { moviendo = null; actual.guardar(ctx) },
                                        onDrag = { cambio, delta ->
                                            cambio.consume()
                                            punto += delta
                                            val lista = actual.cajones
                                            val yo = lista.first { it.id == c.id }
                                            val s = acomodar(lista, actual.columnas)
                                            // Casilla bajo el centro del cajón que se arrastra
                                            val cx = ((punto.x + yo.w * px / 2) / px).toInt()
                                            val cy = ((punto.y + yo.h * py / 2) / py).toInt()
                                            val destino = lista.indexOfFirst {
                                                val (a, b) = s.getValue(it.id)
                                                cx >= a && cx < a + it.w && cy >= b && cy < b + it.h
                                            }
                                            if (destino >= 0 && lista[destino].id != c.id) {
                                                val nueva = lista.toMutableList()
                                                nueva.remove(yo)
                                                nueva.add(destino, yo)
                                                cambiar(actual.copy(cajones = nueva))
                                            }
                                        }
                                    )
                                }
                        ) {
                            val propio = info.contenido
                            if (propio != null) propio() else ContenidoCajon(info, aw, ah)
                        }
                        if (editando) {
                            // Tirador de la esquina para estirar o encoger
                            Box(
                                Modifier.align(Alignment.BottomEnd).size(36.dp)
                                    .pointerInput(Unit) {
                                        detectDragGestures(
                                            onDragStart = {
                                                val yo = actual.cajones.first { it.id == c.id }
                                                punto = Offset(yo.w * px - huecoPx, yo.h * py - huecoPx)
                                                estirando = c.id
                                            },
                                            onDragEnd = { estirando = null; actual.guardar(ctx) },
                                            onDragCancel = { estirando = null; actual.guardar(ctx) },
                                            onDrag = { cambio, delta ->
                                                cambio.consume()
                                                punto = Offset(
                                                    (punto.x + delta.x).coerceIn(px - huecoPx, px * actual.columnas - huecoPx),
                                                    (punto.y + delta.y).coerceIn(py * altoMinimo(c.id) - huecoPx, py * altoMaximo(c.id) - huecoPx)
                                                )
                                                val w = ((punto.x + huecoPx) / px).roundToInt().coerceIn(1, actual.columnas)
                                                val h = ((punto.y + huecoPx) / py).roundToInt().coerceIn(altoMinimo(c.id), altoMaximo(c.id))
                                                val yo = actual.cajones.first { it.id == c.id }
                                                if (w != yo.w || h != yo.h) {
                                                    vibrar.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    cambiar(actual.copy(cajones = actual.cajones.map {
                                                        if (it.id == c.id) it.copy(w = w, h = h) else it
                                                    }))
                                                }
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(Modifier.size(16.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** El contenido se adapta al tamaño: solo icono, icono con nombre al lado o debajo. */
@Composable
private fun ContenidoCajon(info: DatosCajon, ancho: Dp, alto: Dp) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
        if (alto >= 100.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val circulo = (alto - 60.dp).coerceIn(32.dp, 72.dp)
                Box(Modifier.size(circulo).background(MaterialTheme.colorScheme.surface, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(pintor(info.icono), null, Modifier.size(26.dp), tint = color)
                }
                Text(info.texto, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else if (ancho >= 130.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(pintor(info.icono), null, Modifier.size(22.dp), tint = color)
                Text(info.texto, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
        } else {
            Icon(pintor(info.icono), info.texto, Modifier.size(24.dp), tint = color)
        }
    }
}
