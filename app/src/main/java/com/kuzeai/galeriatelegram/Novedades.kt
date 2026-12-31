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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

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
    val paginas = 2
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
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge, color = c.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().height(260.dp)
                    ) {
                        Box(Modifier.padding(20.dp), contentAlignment = Alignment.Center) { Demo(p) }
                    }
                    Spacer(Modifier.height(28.dp))
                    val titulo = listOf(R.string.s_new_private_move, R.string.s_new_private_albums)[p]
                    val texto = listOf(R.string.s_new_private_move_text, R.string.s_new_private_albums_text)[p]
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

/** Dibujos animados: 0 fotos a Privado, 1 álbumes dentro de Privado. */
@Composable
private fun Demo(cual: Int) {
    val c = MaterialTheme.colorScheme
    val t by rememberInfiniteTransition(label = "demo").animateFloat(
        0f, 1f, infiniteRepeatable(tween(4500, easing = LinearEasing)), label = "t"
    )
    val colores = listOf(c.primary, c.tertiary, c.secondary, c.primaryContainer, c.tertiaryContainer)
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val hueco = 6.dp.toPx()
        fun caja(x: Float, y: Float, an: Float, al: Float, color: Color) =
            drawRoundRect(color, Offset(x, y), Size(an, al), CornerRadius(10.dp.toPx()))
        fun dedo(centro: Offset) {
            drawCircle(c.onSurface.copy(alpha = 0.25f), 18.dp.toPx(), centro)
            drawCircle(c.onSurface.copy(alpha = 0.5f), 9.dp.toPx(), centro)
        }
        fun candado(centro: Offset, lado: Float, color: Color) {
            drawArc(color, 180f, 180f, false, Offset(centro.x - lado * 0.28f, centro.y - lado * 0.5f), Size(lado * 0.56f, lado * 0.62f), style = Stroke(lado * 0.11f))
            caja(centro.x - lado * 0.42f, centro.y - lado * 0.2f, lado * 0.84f, lado * 0.66f, color)
        }
        fun tramo(desde: Float, hasta: Float) = ((t - desde) / (hasta - desde)).coerceIn(0f, 1f)
        if (cual == 0) {
            // Se seleccionan tres fotos, se toca el candado y entran en él
            val lado = (w - 3 * hueco) / 4
            val destino = Offset(w / 2, h - 24.dp.toPx())
            val vuela = tramo(0.5f, 0.8f)
            repeat(8) {
                val x = (it % 4) * (lado + hueco)
                val y = (it / 4) * (lado + hueco)
                val orden = listOf(1, 2, 6).indexOf(it)
                val marcada = orden >= 0 && t > 0.08f + orden * 0.1f
                if (!marcada) {
                    caja(x, y, lado, lado, colores[it % 5])
                } else if (vuela < 1f) {
                    val l = lado * (1f - 0.8f * vuela)
                    val cx = x + lado / 2 + (destino.x - x - lado / 2) * vuela
                    val cy = y + lado / 2 + (destino.y - y - lado / 2) * vuela
                    caja(cx - l / 2, cy - l / 2, l, l, colores[it % 5])
                    drawCircle(c.surface, l * 0.16f, Offset(cx + l * 0.24f, cy - l * 0.24f))
                    drawCircle(c.primary, l * 0.11f, Offset(cx + l * 0.24f, cy - l * 0.24f))
                }
            }
            candado(destino, 44.dp.toPx(), if (t > 0.4f) c.primary else c.outlineVariant)
            if (t in 0.38f..0.52f) dedo(destino)
        } else {
            // Álbumes en fila dentro de Privado, con "Crear álbum" al final
            candado(Offset(w / 2, h * 0.14f), 40.dp.toPx(), c.primary)
            val lado = (w - 2 * hueco) / 3
            val y = h * 0.38f
            repeat(2) {
                val p = tramo(0.1f + it * 0.15f, 0.3f + it * 0.15f)
                val l = lado * p
                if (l > 0f) caja(it * (lado + hueco) + (lado - l) / 2, y + (lado - l) / 2, l, l, colores[it])
            }
            val x = 2 * (lado + hueco)
            caja(x, y, lado, lado, c.surface)
            val centro = Offset(x + lado / 2, y + lado / 2)
            val m = lado * 0.16f
            drawLine(c.primary, centro - Offset(m, 0f), centro + Offset(m, 0f), 3.dp.toPx())
            drawLine(c.primary, centro - Offset(0f, m), centro + Offset(0f, m), 3.dp.toPx())
            if (t > 0.6f) dedo(centro)
        }
    }
}
