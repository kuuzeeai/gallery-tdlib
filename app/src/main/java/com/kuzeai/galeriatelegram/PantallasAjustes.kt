@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

/**
 * Pantalla de un ajuste: cabecera grande con degradado, icono en su forma y debajo bloques que
 * van apareciendo uno tras otro. Se abre creciendo desde la fila que se tocó.
 */
@Composable
internal fun PantallaAjuste(
    titulo: String,
    subtitulo: String,
    icono: Int,
    forma: Shape,
    alCerrar: () -> Unit,
    modifier: Modifier = Modifier,
    contenido: @Composable ColumnScope.() -> Unit
) {
    val c = MaterialTheme.colorScheme
    BackHandler { alCerrar() }
    val entrada = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrada.animateTo(1f, spring(0.7f, Spring.StiffnessLow)) }
    Box(modifier.fillMaxSize().fondoVivo().pointerInput(Unit) {}) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(c.primaryContainer, Color.Transparent)))
            ) {
                Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 90.dp, y = (-30).dp).size(260.dp)
                        .graphicsLayer {
                            val p = entrada.value
                            rotationZ = (1f - p) * -50f
                            alpha = 0.35f * p.coerceIn(0f, 1f)
                            val e = 0.5f + 0.5f * p
                            scaleX = e; scaleY = e
                        }
                        .background(c.primary.copy(alpha = 0.35f), forma)
                )
                Column(Modifier.statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 28.dp)) {
                    FilledTonalIconButton(onClick = alCerrar, modifier = Modifier.size(52.dp)) {
                        Icon(pintor(R.drawable.ic_atras), contentDescription = txt(R.string.s_back))
                    }
                    Spacer(Modifier.height(28.dp))
                    Box(
                        Modifier.size(84.dp)
                            .graphicsLayer {
                                val e = 0.3f + 0.7f * entrada.value
                                scaleX = e; scaleY = e
                                rotationZ = (1f - entrada.value) * 40f
                            }
                            .background(c.primary, forma),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(pintor(icono), null, Modifier.size(40.dp), tint = c.onPrimary)
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(titulo, style = MaterialTheme.typography.displaySmall, modifier = Modifier.aparece(1))
                    Text(
                        subtitulo, style = MaterialTheme.typography.bodyLarge,
                        color = c.onSurfaceVariant, modifier = Modifier.aparece(2)
                    )
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 64.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = contenido
            )
        }
    }
}

/** Título de sección y, debajo, un bloque redondeado que entra con retraso según su [indice]. */
@Composable
internal fun SeccionAjuste(texto: String, indice: Int = 0, contenido: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.aparece(indice + 3), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            texto, style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 8.dp, top = 8.dp)
        )
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = contenido)
        }
    }
}

@Composable
internal fun PantallaCopia(alCerrar: () -> Unit) {
    PantallaAjuste(
        titulo = txt(R.string.s_backup), subtitulo = txt(R.string.s_automatic_upload_and_downloa),
        icono = R.drawable.ic_nube, forma = MaterialShapes.Cookie9Sided.toShape(), alCerrar = alCerrar
    ) {
        SeccionAjuste(txt(R.string.s_upload), 0) { PanelSubida() }
        SeccionAjuste(txt(R.string.s_automatic), 1) { PanelAutomatico() }
        SeccionAjuste(txt(R.string.s_download_all2), 2) { PanelRespaldo() }
    }
}

@Composable
internal fun PantallaReproduccion(alCerrar: () -> Unit) {
    PantallaAjuste(
        titulo = txt(R.string.s_playback), subtitulo = txt(R.string.s_video_and_viewer_gestures),
        icono = R.drawable.ic_play, forma = MaterialShapes.Cookie12Sided.toShape(), alCerrar = alCerrar
    ) {
        SeccionAjuste(txt(R.string.s_video_and_gestures), 0) { PanelReproduccion() }
    }
}

@Composable
internal fun PantallaApariencia(alCerrar: () -> Unit) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val modo = Apariencia.modo(ctx)
    val paleta = Apariencia.paleta(ctx)
    PantallaAjuste(
        titulo = txt(R.string.s_appearance), subtitulo = txt(R.string.s_theme_palette_background_and),
        icono = R.drawable.ic_galeria, forma = MaterialShapes.Sunny.toShape(), alCerrar = alCerrar
    ) {
        SeccionAjuste(txt(R.string.s_theme), 0) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(txt(R.string.s_system), txt(R.string.s_light), txt(R.string.s_dark), txt(R.string.s_black)).forEachIndexed { i, nombre ->
                    VistaTema(Modifier.weight(1f), nombre, i, modo == i, paleta) { Apariencia.fijarModo(ctx, i) }
                }
            }
            Text(
                txt(R.string.s_black_turns_off_pixels_on_ol),
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant
            )
        }
        SeccionAjuste(txt(R.string.s_palette), 1) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PALETAS.forEachIndexed { i, p ->
                    MuestraPaleta(p, i, paleta == i) { Apariencia.fijarPaleta(ctx, i) }
                }
            }
            Text(
                txt(R.string.s_soft_colors_that_match_your),
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant
            )
        }
        SeccionAjuste(txt(R.string.s_background), 2) { SelectorFondo() }
        SeccionAjuste(txt(R.string.s_app_icon), 3) { SelectorIcono() }
        SeccionAjuste(txt(R.string.s_icons), 4) { SelectorEstiloIconos() }
        SeccionAjuste(txt(R.string.s_filter_style), 5) { SelectorEstiloFiltro() }
        SeccionAjuste(txt(R.string.s_columns), 6) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(3, 4, 5).forEach { n ->
                    val activo = Apariencia.columnas(ctx) == n
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = if (activo) c.primaryContainer else c.surfaceContainerHighest,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(24.dp))
                            .clickable { Apariencia.fijarColumnas(ctx, n) }
                    ) {
                        Column(
                            Modifier.padding(vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Miniatura de la cuadrícula con n columnas
                            val tinta = if (activo) c.onPrimaryContainer else c.onSurface
                            Canvas(Modifier.size(36.dp)) {
                                val hueco = 2.dp.toPx()
                                val lado = (size.width - hueco * (n - 1)) / n
                                for (x in 0 until n) for (y in 0 until n) {
                                    drawRoundRect(
                                        tinta.copy(alpha = 0.7f),
                                        topLeft = Offset(x * (lado + hueco), y * (lado + hueco)),
                                        size = Size(lado, lado),
                                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
                                    )
                                }
                            }
                            Text("$n", style = MaterialTheme.typography.labelMedium, color = tinta)
                        }
                    }
                }
            }
        }
    }
}

/** Miniatura de cómo se ve cada tema con la paleta elegida. */
@Composable
private fun VistaTema(modifier: Modifier, nombre: String, modo: Int, elegido: Boolean, paleta: Int, alTocar: () -> Unit) {
    val oscuro = modo >= 2
    val tono = PALETAS[paleta].tono.takeIf { it >= 0f } ?: 255f
    val e = esquemaPaleta(tono, oscuro).let { if (modo == 3) it.negroPuro() else it }
    val c = MaterialTheme.colorScheme
    Column(modifier.clickable(onClick = alTocar), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = RoundedCornerShape(20.dp), color = e.surface,
            border = BorderStroke(if (elegido) 3.dp else 1.dp, if (elegido) c.primary else c.outlineVariant),
            modifier = Modifier.fillMaxWidth().height(110.dp)
        ) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(e.surfaceContainerHighest))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(22.dp).clip(RoundedCornerShape(8.dp)).background(e.primary))
                    Box(Modifier.size(22.dp).clip(RoundedCornerShape(8.dp)).background(e.tertiary))
                }
                Box(Modifier.fillMaxWidth(0.7f).height(6.dp).clip(CircleShape).background(e.outline))
                Spacer(Modifier.weight(1f))
                Box(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape).background(e.primaryContainer))
            }
        }
        Text(nombre, style = MaterialTheme.typography.labelMedium, color = if (elegido) c.primary else c.onSurface, maxLines = 1)
    }
}

/** Círculo de tres colores de una paleta; el elegido lleva una marca. */
@Composable
private fun MuestraPaleta(p: Paleta, indice: Int, elegida: Boolean, alTocar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val e = if (p.tono < 0f) c else esquemaPaleta(p.tono, false)
    Column(Modifier.clickable(onClick = alTocar).padding(2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            val a = e.primaryContainer
            val b = e.primary
            val d = e.tertiaryContainer
            Canvas(Modifier.fillMaxSize().clip(CircleShape)) {
                drawArc(a, 180f, 180f, true, Offset.Zero, Size(size.width, size.height))
                drawArc(b, 90f, 90f, true, Offset.Zero, Size(size.width, size.height))
                drawArc(d, 0f, 90f, true, Offset.Zero, Size(size.width, size.height))
            }
            if (elegida) {
                Box(Modifier.size(28.dp).background(Color.Black.copy(alpha = 0.75f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(pintor(R.drawable.ic_check), null, Modifier.size(16.dp), tint = Color.White)
                }
            }
        }
        Text(p.nombre, style = MaterialTheme.typography.labelMedium, color = if (elegida) c.primary else c.onSurface, maxLines = 1)
    }
}
