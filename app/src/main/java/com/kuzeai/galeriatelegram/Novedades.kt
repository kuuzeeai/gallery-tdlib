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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos

/** Subir este número cuando haya novedades que enseñar. */
private const val NOVEDADES = 2

internal object Novedades {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)
    fun pendientes(ctx: Context) = prefs(ctx).getInt("novedades_vistas", 0) < NOVEDADES
    fun marcar(ctx: Context) = prefs(ctx).edit().putInt("novedades_vistas", NOVEDADES).apply()
}

@Composable
internal fun PantallaNovedades(alTerminar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val paginas = 5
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
                    Modifier.fillMaxSize().padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (p < 4) {
                        Surface(
                            shape = MaterialTheme.shapes.extraLarge, color = c.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth().height(260.dp)
                        ) {
                            Box(Modifier.padding(20.dp), contentAlignment = Alignment.Center) {
                                if (p == 3) DemoFiltros() else Demo(p)
                            }
                        }
                        Spacer(Modifier.height(28.dp))
                    }
                    val titulo = listOf(R.string.s_new_finger, R.string.s_new_boxes, R.string.s_new_zoom, R.string.s_new_filters, R.string.s_new_also)[p]
                    val texto = listOf(R.string.s_new_finger_text, R.string.s_new_boxes_text, R.string.s_new_zoom_text, R.string.s_new_filters_text, R.string.s_new_also_text)[p]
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

/** Dibujos animados: 0 huella, 1 cajones, 2 zoom. */
@Composable
private fun Demo(cual: Int) {
    val c = MaterialTheme.colorScheme
    val t by rememberInfiniteTransition(label = "demo").animateFloat(
        0f, 1f, infiniteRepeatable(tween(3600, easing = LinearEasing)), label = "t"
    )
    val colores = listOf(c.primary, c.tertiary, c.secondary, c.primaryContainer, c.tertiaryContainer)
    Canvas(Modifier.fillMaxSize()) {
        // Sube y baja suavemente entre 0 y 1
        val v = ((1 - cos(t * 2 * PI)) / 2).toFloat()
        val w = size.width
        val h = size.height
        val hueco = 6.dp.toPx()
        fun caja(x: Float, y: Float, an: Float, al: Float, color: Color) =
            drawRoundRect(color, Offset(x, y), Size(an, al), CornerRadius(14.dp.toPx()))
        fun dedo(centro: Offset) {
            drawCircle(c.onSurface.copy(alpha = 0.25f), 18.dp.toPx(), centro)
            drawCircle(c.onSurface.copy(alpha = 0.5f), 9.dp.toPx(), centro)
        }
        when (cual) {
            0 -> if (t < 0.55f) huella(c.primary, t / 0.55f) else {
                val lado = (w - 2 * hueco) / 3
                val aparecer = ((t - 0.55f) * 6).coerceAtMost(1f)
                repeat(6) {
                    caja((it % 3) * (lado + hueco), h / 2 - lado + (it / 3) * (lado + hueco), lado, lado, colores[it % 5].copy(alpha = aparecer))
                }
            }
            1 -> {
                val an = w * (0.38f + 0.24f * v)
                val al = h * (0.34f + 0.14f * v)
                caja(0f, 0f, an, al, c.primary)
                caja(an + hueco, 0f, w - an - hueco, al, c.tertiaryContainer)
                // Álbum con collage de 4
                val lado = (h - al - 2 * hueco) / 2
                repeat(4) { caja((it % 2) * (lado + hueco), al + hueco + (it / 2) * (lado + hueco), lado, lado, colores[it]) }
                dedo(Offset(an - hueco, al - hueco))
            }
            else -> {
                val cols = 3f + 2f * v
                val lado = w / cols
                clipRect {
                    var i = 0
                    while ((i / 6) * lado < h) {
                        caja((i % 6) * lado, (i / 6) * lado, lado - hueco, lado - hueco, colores[(i % 6 + i / 6) % 5])
                        i++
                    }
                }
                val sep = w * (0.34f - 0.2f * v)
                dedo(Offset(w / 2 - sep, h / 2 + sep / 2))
                dedo(Offset(w / 2 + sep, h / 2 - sep / 2))
            }
        }
    }
}

private fun DrawScope.huella(color: Color, avance: Float) {
    val grosor = Stroke(4.dp.toPx())
    repeat(4) {
        val r = (16 + it * 13).dp.toPx()
        val encendido = avance * 4 > it
        drawArc(
            color.copy(alpha = if (encendido) 1f else 0.25f), 140f + it * 25f, 280f, false,
            Offset(center.x - r, center.y - r), Size(r * 2, r * 2), style = grosor
        )
    }
}

/** El filtro de verdad, cambiando solo. */
@Composable
private fun DemoFiltros() {
    val t by rememberInfiniteTransition(label = "filtros").animateFloat(
        0f, 3f, infiniteRepeatable(tween(4500, easing = LinearEasing)), label = "t"
    )
    val filtro = t.toInt().coerceAtMost(2)
    FiltroTipo(3, filtro, null) {}
}
