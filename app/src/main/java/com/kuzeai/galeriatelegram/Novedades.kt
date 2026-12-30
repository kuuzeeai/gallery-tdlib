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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos

/** Subir este número cuando haya novedades que enseñar. */
private const val NOVEDADES = 3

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
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge, color = c.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().height(260.dp)
                    ) {
                        Box(Modifier.padding(20.dp), contentAlignment = Alignment.Center) { Demo(p) }
                    }
                    Spacer(Modifier.height(28.dp))
                    val titulo = listOf(R.string.s_new_lens, R.string.s_new_docs, R.string.s_new_autodel, R.string.s_new_screens, R.string.s_new_covers)[p]
                    val texto = listOf(R.string.s_new_lens_text, R.string.s_new_docs_text, R.string.s_new_autodel_text, R.string.s_new_screens_text, R.string.s_new_covers_text)[p]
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

/** Dibujos animados: 0 Lente, 1 documentos, 2 borrar al subir, 3 pantallas, 4 portada. */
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
        fun caja(x: Float, y: Float, an: Float, al: Float, color: Color) =
            drawRoundRect(color, Offset(x, y), Size(an, al), CornerRadius(10.dp.toPx()))
        fun dedo(centro: Offset) {
            drawCircle(c.onSurface.copy(alpha = 0.25f), 18.dp.toPx(), centro)
            drawCircle(c.onSurface.copy(alpha = 0.5f), 9.dp.toPx(), centro)
        }
        fun tramo(desde: Float, hasta: Float) = ((t - desde) / (hasta - desde)).coerceIn(0f, 1f)
        when (cual) {
            0 -> {
                // Una foto con texto y un QR
                caja(0f, 0f, w, h, c.surface)
                val alto = h * 0.08f
                val ys = listOf(h * 0.12f, h * 0.27f)
                val anchos = listOf(w * 0.76f, w * 0.56f)
                val marcado = tramo(0.1f, 0.45f) * 2
                ys.forEachIndexed { i, y ->
                    val parte = (marcado - i).coerceIn(0f, 1f)
                    if (parte > 0f) drawRect(c.primary.copy(alpha = 0.35f), Offset(w * 0.1f, y - hueco / 2), Size(anchos[i] * parte, alto + hueco))
                    caja(w * 0.1f, y, anchos[i], alto, c.onSurfaceVariant.copy(alpha = 0.55f))
                }
                val lado = h * 0.4f
                val x0 = (w - lado) / 2
                val y0 = h * 0.5f
                val m = lado / 5
                repeat(25) {
                    val col = it % 5
                    val fila = it / 5
                    if ((col * 3 + fila * 5 + col * fila) % 4 != 1) drawRect(c.onSurface, Offset(x0 + col * m, y0 + fila * m), Size(m * 0.9f, m * 0.9f))
                }
                if (t < 0.55f) {
                    val i = if (marcado < 1f) 0 else 1
                    val fin = Offset(w * 0.1f + anchos[i] * (marcado - i).coerceIn(0f, 1f), ys[i] + alto)
                    drawCircle(c.primary, 7.dp.toPx(), Offset(w * 0.1f, ys[0] + alto + hueco))
                    drawCircle(c.primary, 7.dp.toPx(), fin + Offset(0f, hueco))
                    dedo(fin + Offset(0f, hueco))
                } else {
                    drawRoundRect(c.primary, Offset(x0 - hueco * 2, y0 - hueco * 2), Size(lado + hueco * 4, lado + hueco * 4), CornerRadius(12.dp.toPx()), style = Stroke(3.dp.toPx()))
                    dedo(Offset(x0 + lado / 2, y0 + lado / 2))
                }
            }
            1 -> {
                // Las hojas se separan de las fotos
                val lado = (w - 3 * hueco) / 4
                val paso = tramo(0.2f, 0.6f)
                val docs = listOf(1, 3, 6)
                var foto = 0
                var doc = 0
                repeat(8) {
                    val x = (it % 4) * (lado + hueco)
                    val y = (it / 4) * (lado + hueco)
                    if (it in docs) {
                        val dx = x + (doc * (lado + hueco) - x) * paso
                        val dy = y + (h - lado - y) * paso
                        caja(dx, dy, lado, lado, c.surface)
                        repeat(4) { l -> drawRect(c.onSurfaceVariant, Offset(dx + lado * 0.18f, dy + lado * (0.22f + 0.17f * l)), Size(lado * (if (l == 3) 0.4f else 0.64f), lado * 0.07f)) }
                        doc++
                    } else {
                        val fx = (foto % 4) * (lado + hueco)
                        val fy = (foto / 4) * (lado + hueco)
                        caja(x + (fx - x) * paso, y + (fy - y) * paso, lado, lado, colores[foto % 5])
                        foto++
                    }
                }
            }
            2 -> {
                // Se activa el botón, la foto sube a la nube y sale del celular
                val encendido = tramo(0.1f, 0.25f)
                val sube = tramo(0.3f, 0.65f)
                val cx = w * 0.5f
                val nube = c.primary.copy(alpha = if (t > 0.65f) 1f else 0.45f)
                drawCircle(nube, h * 0.1f, Offset(cx - h * 0.11f, h * 0.14f))
                drawCircle(nube, h * 0.13f, Offset(cx, h * 0.11f))
                drawCircle(nube, h * 0.1f, Offset(cx + h * 0.12f, h * 0.14f))
                drawRoundRect(c.outlineVariant, Offset(w * 0.28f, h * 0.34f), Size(w * 0.44f, h * 0.4f), CornerRadius(16.dp.toPx()), style = Stroke(3.dp.toPx()))
                val lado = h * 0.28f * (1f - 0.6f * sube)
                if (sube < 1f) caja(cx - lado / 2, h * 0.54f - lado / 2 - h * 0.4f * sube, lado, lado, c.tertiary.copy(alpha = 1f - sube * 0.5f))
                val an = w * 0.2f
                val al = h * 0.13f
                val x = cx - an / 2
                val y = h - al
                drawRoundRect(if (encendido > 0.5f) c.primary else c.outlineVariant, Offset(x, y), Size(an, al), CornerRadius(al / 2))
                val perilla = Offset(x + al / 2 + (an - al) * encendido, y + al / 2)
                drawCircle(c.surface, al * 0.36f, perilla)
                if (t < 0.3f) dedo(perilla)
            }
            3 -> {
                // Pestañas de Organizar, carrusel de Favoritos y cuadrícula de la Papelera
                val pes = (w - 2 * hueco) / 3
                val activa = (t * 3).toInt().coerceAtMost(2)
                repeat(3) { caja(it * (pes + hueco), 0f, pes, h * 0.12f, if (it == activa) c.primary else c.outlineVariant) }
                val an = w * 0.46f
                clipRect {
                    repeat(4) { caja(it * (an + hueco) - v * (an + hueco) * 1.5f, h * 0.18f, an, h * 0.42f, colores[it]) }
                }
                val lado = (w - 4 * hueco) / 5
                repeat(5) { caja(it * (lado + hueco), h - lado, lado, lado, colores[(it + activa) % 5]) }
            }
            else -> {
                // Un álbum que estrena portada
                val lado = h * 0.72f
                val x0 = (w - lado) / 2
                val y0 = 0f
                caja(w * 0.25f, h - h * 0.1f, w * 0.5f, h * 0.1f, c.outlineVariant)
                val cual2 = (t * 3).toInt().coerceAtMost(2)
                caja(x0, y0, lado, lado, colores[(cual2 + 1) % 3])
                drawCircle(c.surface, lado * 0.12f, Offset(x0 + lado * 0.3f, y0 + lado * 0.32f))
                drawRoundRect(c.surface, Offset(x0 + lado * 0.14f, y0 + lado * 0.62f), Size(lado * 0.72f, lado * 0.2f), CornerRadius(8.dp.toPx()))
                dedo(Offset(x0 + lado, y0 + lado * 0.7f))
            }
        }
    }
}
