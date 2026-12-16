package com.kuzeai.galeriatelegram

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

/** Modos: 0 apagado, 1 del día, 2 por pantalla, 3 en vivo. */
internal object Fondo {
    var colores by mutableStateOf<List<Int>>(emptyList())
    private var estado: MutableState<Int>? = null
    private val cache = java.util.concurrent.ConcurrentHashMap<Long, Int>()

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)
    private fun estado(ctx: Context) =
        estado ?: mutableStateOf(prefs(ctx).getInt("modo_fondo", 3)).also { estado = it }
    fun modo(ctx: Context): Int = estado(ctx).value
    fun fijar(ctx: Context, v: Int) {
        estado(ctx).value = v
        prefs(ctx).edit().putInt("modo_fondo", v).apply()
    }

    /** Color promedio de la miniatura diminuta (no descarga nada). */
    fun color(x: ItemGaleria): Int? = cache[x.id] ?: x.mini?.let { datos ->
        val b = BitmapFactory.decodeByteArray(datos, 0, datos.size) ?: return@let null
        Bitmap.createScaledBitmap(b, 1, 1, true).getPixel(0, 0).also { cache[x.id] = it }
    }
}

private fun repartir(l: List<ItemGaleria>): List<ItemGaleria> =
    if (l.size <= 4) l else List(4) { l[it * l.size / 4] }

@Composable
internal fun ColoresDeFondo(lista: List<ItemGaleria>, estado: LazyGridState, delDia: List<ItemGaleria>?) {
    val modo = Fondo.modo(LocalContext.current)
    // Al salir de un álbum u otra pantalla vuelven los colores de antes
    DisposableEffect(Unit) {
        val antes = Fondo.colores
        onDispose { Fondo.colores = antes }
    }
    LaunchedEffect(modo, lista) {
        suspend fun aplicar(items: List<ItemGaleria>) {
            val c = withContext(Dispatchers.Default) { items.mapNotNull { Fondo.color(it) } }
            if (c.isNotEmpty()) Fondo.colores = c
        }
        when (modo) {
            1 -> delDia?.let { aplicar(it.take(4)) }
            2 -> aplicar(repartir(lista.take(24)))
            3 -> {
                val porId = lista.associateBy { it.id }
                snapshotFlow { estado.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? Long } }
                    .distinctUntilChanged()
                    .collectLatest { ids ->
                        delay(250)
                        aplicar(repartir(ids.mapNotNull { porId[it] }))
                    }
            }
        }
    }
}

private fun suavizar(c: Int, oscuro: Boolean): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c, hsv)
    val s = if (oscuro) (hsv[1] * 1.2f).coerceAtMost(0.6f) else (hsv[1] * 0.8f).coerceIn(0.08f, 0.2f)
    return Color.hsv(hsv[0], s, if (oscuro) 0.22f else 1f)
}

@Composable
internal fun Modifier.fondoVivo(): Modifier {
    val ctx = LocalContext.current
    val base = MaterialTheme.colorScheme.surface
    val oscuro = base.luminance() < 0.5f
    val activo = Fondo.modo(ctx) != 0 && !(oscuro && Apariencia.negro(ctx))
    // Lila y rosa mientras no hay miniaturas
    val origen = Fondo.colores.ifEmpty { listOf(0xFFB9B0FF.toInt(), 0xFFFFB0E8.toInt()) }
    val manchas = List(4) { i ->
        animateColorAsState(suavizar(origen[i % origen.size], oscuro), tween(900), label = "mancha$i")
    }
    return drawBehind {
        drawRect(base)
        if (activo && size.minDimension > 0f) {
            val puntos = listOf(
                Offset(0f, 0f), Offset(size.width, size.height * 0.25f),
                Offset(0f, size.height * 0.7f), Offset(size.width, size.height)
            )
            puntos.forEachIndexed { i, p ->
                val c = manchas[i].value
                drawRect(Brush.radialGradient(listOf(c, c.copy(alpha = 0f)), p, size.maxDimension * 0.65f))
            }
        }
    }
}

@Composable
internal fun SelectorFondo() {
    val ctx = LocalContext.current
    val actual = Fondo.modo(ctx)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(txt(R.string.s_off), txt(R.string.s_of_the_day), txt(R.string.s_screen), txt(R.string.s_live)).forEachIndexed { i, nombre ->
            VistaFondo(Modifier.weight(1f), nombre, i, actual == i) { Fondo.fijar(ctx, i) }
        }
    }
    Text(
        txt(R.string.s_soft_colors_behind_your_phot),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Muestra pequeña de cada modo de fondo; el elegido lleva borde y una marca. */
@Composable
private fun VistaFondo(modifier: Modifier, nombre: String, modo: Int, elegido: Boolean, alTocar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val oscuro = c.surface.luminance() < 0.5f
    val origen = Fondo.colores.ifEmpty { listOf(0xFFB9B0FF.toInt(), 0xFFFFB0E8.toInt()) }
    val k = List(4) { suavizar(origen[it % origen.size], oscuro) }
    val mov by androidx.compose.animation.core.rememberInfiniteTransition(label = "vistaFondo").animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(tween(2600), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "mov"
    )
    val escala by androidx.compose.animation.core.animateFloatAsState(
        if (elegido) 1.05f else 1f, androidx.compose.animation.core.spring(0.6f, 400f), label = "escalaFondo"
    )
    val forma = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
    Column(
        modifier.graphicsLayer { scaleX = escala; scaleY = escala }
            .clickable(onClick = alTocar),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier.fillMaxWidth().height(110.dp).clip(forma).background(c.surface)
                .border(if (elegido) 3.dp else 1.dp, if (elegido) c.primary else c.outlineVariant, forma)
                .drawBehind {
                    when (modo) {
                        1 -> drawRect(Brush.linearGradient(listOf(k[0], k[1]), Offset.Zero, Offset(size.width, size.height)))
                        2 -> drawRect(Brush.verticalGradient(listOf(k[0], k[1], k[2])))
                        3 -> {
                            val w = size.width
                            val h = size.height
                            val puntos = listOf(Offset(0f, 0f), Offset(w, h * 0.25f), Offset(0f, h * 0.7f), Offset(w, h))
                            puntos.forEachIndexed { i, pt ->
                                val dir = if (i % 2 == 0) 1f else -1f
                                val m = Offset(pt.x + (mov - 0.5f) * w * 0.3f * dir, pt.y + (0.5f - mov) * h * 0.2f)
                                drawRect(Brush.radialGradient(listOf(k[i], k[i].copy(alpha = 0f)), m, size.maxDimension * 0.65f))
                            }
                        }
                    }
                }
        ) {
            if (elegido) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp)
                        .background(c.primary, androidx.compose.foundation.shape.CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(R.drawable.ic_check), null, Modifier.size(14.dp), tint = c.onPrimary)
                }
            }
        }
        Text(nombre, style = MaterialTheme.typography.labelMedium, color = if (elegido) c.primary else c.onSurface, maxLines = 1)
    }
}
