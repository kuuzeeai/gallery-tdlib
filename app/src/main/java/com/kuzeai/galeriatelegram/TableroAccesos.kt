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

/** Un cajón del tablero: ancho en columnas (1 a 4) y alto en filas (1 a 3). */
internal data class Cajon(val id: String, val w: Int, val h: Int)

internal data class Tablero(val cajones: List<Cajon>, val arriba: Boolean) {
    fun guardar(ctx: Context) {
        ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE).edit()
            .putString("tablero", cajones.joinToString(",") { "${it.id}:${it.w}:${it.h}" })
            .putBoolean("tablero_arriba", arriba).apply()
    }

    companion object {
        fun leer(ctx: Context, ordenBurbujas: List<String>): Tablero {
            val base = listOf(Cajon("favoritos", 2, 3), Cajon("organizar", 2, 3)) +
                (ordenBurbujas + OrdenBurbujas.porDefecto).distinct().map { Cajon(it, 2, 1) }
            val p = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)
            val guardados = p.getString("tablero", null).orEmpty().split(",").mapNotNull { t ->
                val x = t.split(":")
                if (x.size != 3 || base.none { it.id == x[0] }) null
                else Cajon(x[0], (x[1].toIntOrNull() ?: 2).coerceIn(1, 4), (x[2].toIntOrNull() ?: 1).coerceIn(1, 3))
            }.distinctBy { it.id }
            val faltan = base.filter { b -> guardados.none { it.id == b.id } }
            return Tablero(guardados + faltan, p.getBoolean("tablero_arriba", false))
        }
    }
}

internal data class DatosCajon(val icono: Int, val texto: String, val alTocar: () -> Unit)

/** Coloca cada cajón en el primer hueco libre; devuelve (columna, fila) por id. */
private fun acomodar(cajones: List<Cajon>): Map<String, Pair<Int, Int>> {
    val usadas = HashSet<Pair<Int, Int>>()
    return cajones.associate { c ->
        var fila = 0
        var col = -1
        while (col < 0) {
            col = (0..4 - c.w).firstOrNull { x ->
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { alCambiar(tablero.copy(arriba = !tablero.arriba).also { it.guardar(ctx) }) }) {
                    Text(if (tablero.arriba) txt(R.string.s_tiles_bottom) else txt(R.string.s_tiles_top))
                }
                TextButton(onClick = { alEditar(false) }) { Text(txt(R.string.s_tiles_done)) }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val hueco = 8.dp
            val columna = (maxWidth - hueco * 3) / 4
            val fila = 52.dp
            val d = LocalDensity.current
            val pasoX = with(d) { (columna + hueco).toPx() }
            val pasoY = with(d) { (fila + hueco).toPx() }
            val huecoPx = with(d) { hueco.toPx() }
            val sitios = acomodar(tablero.cajones)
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
                                            val s = acomodar(actual.cajones).getValue(c.id)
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
                                            val s = acomodar(lista)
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
                            ContenidoCajon(info, aw, ah)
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
                                                    (punto.x + delta.x).coerceIn(px - huecoPx, px * 4 - huecoPx),
                                                    (punto.y + delta.y).coerceIn(py - huecoPx, py * 3 - huecoPx)
                                                )
                                                val w = ((punto.x + huecoPx) / px).roundToInt().coerceIn(1, 4)
                                                val h = ((punto.y + huecoPx) / py).roundToInt().coerceIn(1, 3)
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
