package com.kuzeai.galeriatelegram

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos

/** Subir este número cuando haya novedades que enseñar. */
private const val NOVEDADES = 4

internal object Novedades {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)
    fun pendientes(ctx: Context) = prefs(ctx).getInt("novedades_vistas", 0) < NOVEDADES
    fun marcar(ctx: Context) = prefs(ctx).edit().putInt("novedades_vistas", NOVEDADES).apply()
}

@Composable
internal fun PantallaNovedades(alTerminar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val paginas = 6
    val pager = rememberPagerState(pageCount = { paginas })
    val ultima = pager.currentPage == paginas - 1
    BackHandler(onBack = alTerminar)
    Box(Modifier.fillMaxSize().fondoVivo().pointerInput(Unit) {}) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Text(txt(R.string.s_new_welcome), Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.titleMedium, color = c.primary)
                TextButton(onClick = alTerminar) { Text(txt(R.string.s_skip)) }
            }
            HorizontalPager(pager, Modifier.weight(1f)) { p ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge, color = c.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().height(260.dp)
                    ) {
                        Box(Modifier.padding(20.dp), contentAlignment = Alignment.Center) { Demo(p) }
                    }
                    Spacer(Modifier.height(28.dp))
                    val titulo = listOf(R.string.s_w_widgets, R.string.s_w_create, R.string.s_w_board, R.string.s_w_swipe, R.string.s_w_credit, R.string.s_w_theme)[p]
                    val texto = listOf(R.string.s_w_widgets_text, R.string.s_w_create_text, R.string.s_w_board_text, R.string.s_w_swipe_text, R.string.s_w_credit_text, R.string.s_w_theme_text)[p]
                    Text(txt(titulo), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Text(txt(texto), style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
                repeat(paginas) { i ->
                    val ancho by animateDpAsState(if (i == pager.currentPage) 28.dp else 8.dp, label = "punto")
                    Box(
                        Modifier.padding(horizontal = 4.dp).size(width = ancho, height = 8.dp)
                            .background(if (i == pager.currentPage) c.primary else c.outlineVariant, CircleShape)
                    )
                }
            }
            Button(
                onClick = { if (ultima) alTerminar() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp).height(56.dp)
            ) {
                Text(txt(if (ultima) R.string.s_start2 else R.string.s_next), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** Dibujos animados: 0 abrir Widgets, 1 crear uno, 2 mover burbujas, 3 deslizar filtros, 4 créditos, 5 tema Perla. */
@Composable
private fun Demo(cual: Int) {
    val c = MaterialTheme.colorScheme
    val t by rememberInfiniteTransition(label = "demo").animateFloat(
        0f, 1f, infiniteRepeatable(tween(4500, easing = LinearEasing)), label = "t"
    )
    val colores = listOf(c.primary, c.tertiary, c.secondary, c.primaryContainer, c.tertiaryContainer)
    Canvas(Modifier.fillMaxSize()) {
        // Sube y baja suavemente entre 0 y 1
        val v = ((1 - cos(t * 2 * PI)) / 2).toFloat()
        val w = size.width
        val h = size.height
        val hueco = 6.dp.toPx()
        fun caja(x: Float, y: Float, an: Float, al: Float, color: Color, radio: Float = 12.dp.toPx()) =
            drawRoundRect(color, Offset(x, y), Size(an, al), CornerRadius(radio))
        fun dedo(centro: Offset) {
            drawCircle(c.onSurface.copy(alpha = 0.25f), 18.dp.toPx(), centro)
            drawCircle(c.onSurface.copy(alpha = 0.5f), 9.dp.toPx(), centro)
        }
        fun tramo(desde: Float, hasta: Float) = ((t - desde) / (hasta - desde)).coerceIn(0f, 1f)
        val mitad = (w - hueco) / 2
        when (cual) {
            0 -> {
                // La burbuja de Widgets (arriba a la derecha) crece hasta ser la pantalla
                val fila = (h - 3 * hueco) / 4
                caja(0f, 0f, mitad, fila * 2 + hueco, c.surface)
                for (i in 1..3) caja(mitad + hueco, i * (fila + hueco), mitad, fila, c.surface)
                caja(0f, 2 * (fila + hueco), mitad, fila * 2 + hueco, c.surface)
                val p = tramo(0.35f, 0.65f)
                val x = (mitad + hueco) * (1 - p)
                val an = mitad + (w - mitad) * p
                val al = fila + (h - fila) * p
                caja(x, 0f, an, al, c.primaryContainer)
                if (p >= 1f) repeat(3) { caja(hueco * 2 + it * (w * 0.32f), hueco * 2, w * 0.28f, h * 0.32f, colores[it]) }
                if (t < 0.35f) dedo(Offset(mitad + hueco + mitad / 2, fila / 2))
            }
            1 -> {
                // Forma, fotos y el widget en el inicio
                if (t < 0.3f) {
                    repeat(3) { caja(it * (w * 0.36f), h * 0.2f, w * 0.32f, h * 0.55f, c.surface) }
                    repeat(3) { caja(it * (w * 0.36f) + w * 0.06f, h * 0.3f, w * 0.2f, w * 0.2f, c.primary, if (it == 1) w * 0.1f else 12.dp.toPx()) }
                    dedo(Offset(w * 0.52f, h * 0.5f))
                } else if (t < 0.65f) {
                    val lado = (w - 2 * hueco) / 3
                    val elegidas = (tramo(0.32f, 0.6f) * 3).toInt()
                    repeat(6) {
                        val x = (it % 3) * (lado + hueco)
                        val y = h * 0.1f + (it / 3) * (lado + hueco)
                        caja(x, y, lado, lado, colores[it % 5])
                        if (it < elegidas) drawCircle(c.surface, 8.dp.toPx(), Offset(x + lado - 14.dp.toPx(), y + 14.dp.toPx()))
                    }
                } else {
                    val lado = (w - 3 * hueco) / 4
                    repeat(4) { caja(it * (lado + hueco), h - lado, lado, lado, c.outlineVariant, lado / 2) }
                    val e = tramo(0.65f, 0.75f)
                    val an = h * 0.6f * (0.4f + 0.6f * e)
                    caja((w - an) / 2, (h * 0.66f - an) / 2, an, an, colores[((t - 0.65f) * 12).toInt().coerceIn(0, 4) % 3], 28.dp.toPx())
                }
            }
            2 -> {
                // Mantener presionada una burbuja y llevarla a otro sitio
                val fila = (h - 2 * hueco) / 3
                val p = tramo(0.3f, 0.6f)
                caja(0f, 0f, mitad, fila, c.surface)
                caja(mitad + hueco, 0f, mitad, fila, c.surface)
                caja((mitad + hueco) * p, fila + hueco, mitad, fila, c.surface)
                caja(0f, 2 * (fila + hueco), mitad, fila, c.surface)
                val crece = tramo(0.7f, 0.85f)
                val x = (mitad + hueco) * (1 - p)
                val y = (fila + hueco) * (1 + p)
                caja(x, y - fila * p * 0f, mitad + (w - mitad) * crece * (1 - p), fila, c.primary)
                dedo(Offset(x + mitad / 2, y + fila / 2))
            }
            3 -> {
                // La píldora del filtro sigue a las páginas al deslizar
                val paso = tramo(0.2f, 0.35f) + tramo(0.6f, 0.75f)
                val pes = w / 3
                caja(0f, 0f, w, h * 0.14f, c.surface, h * 0.07f)
                caja(pes * paso, 0f, pes, h * 0.14f, c.primary, h * 0.07f)
                clipRect {
                    repeat(3) { pagina ->
                        val x0 = (pagina - paso) * (w + hueco)
                        repeat(if (pagina == 0) 4 else 2) {
                            caja(x0 + (it % 2) * (mitad + hueco), h * 0.22f + (it / 2) * (h * 0.4f), mitad, h * 0.36f, colores[(it + pagina) % 5])
                        }
                    }
                }
                if (t in 0.15f..0.35f) dedo(Offset(w * (0.8f - 0.6f * tramo(0.2f, 0.35f)), h * 0.6f))
                if (t in 0.55f..0.75f) dedo(Offset(w * (0.8f - 0.6f * tramo(0.6f, 0.75f)), h * 0.6f))
            }
            4 -> {
                // Un widget enmarcado con un corazón que late
                val lado = h * 0.82f
                caja((w - lado) / 2, (h - lado) / 2, lado, lado, c.surface, 40.dp.toPx())
                val r = lado * (0.13f + 0.025f * v)
                val cx = w / 2
                val cy = h / 2 - r * 0.3f
                drawCircle(c.primary, r, Offset(cx - r * 0.85f, cy))
                drawCircle(c.primary, r, Offset(cx + r * 0.85f, cy))
                val punta = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx - r * 1.8f, cy + r * 0.35f)
                    lineTo(cx, cy + r * 2.2f)
                    lineTo(cx + r * 1.8f, cy + r * 0.35f)
                    lineTo(cx, cy)
                    close()
                }
                drawPath(punta, c.primary)
            }
            else -> {
                // La pantalla Álbumes en Perla: blanco y gris
                val an = h * 0.72f
                val x0 = (w - an) / 2
                caja(x0, 0f, an, h, Color(0xFFEFEFED), 24.dp.toPx())
                val col = (an - 3 * hueco) / 2
                val fila = (h - 6 * hueco) / 5
                repeat(8) {
                    val x = x0 + hueco + (it % 2) * (col + hueco)
                    val y = hueco + (it / 2) * (fila + hueco)
                    caja(x, y, col, fila, Color(0xFFFCFCFB))
                    drawCircle(Color(0xFFE4E4E2), fila * 0.3f, Offset(x + col / 2, y + fila / 2))
                }
                val py = h - fila - hueco
                caja(x0 + an * 0.2f, py + fila * 0.15f, an * 0.38f, fila * 0.7f, Color(0xFF1C1C1C), fila * 0.35f)
                drawCircle(Color(0xFFDCEAF9), fila * 0.35f * (1f + 0.12f * v), Offset(x0 + an * 0.72f, py + fila / 2))
            }
        }
    }
}
