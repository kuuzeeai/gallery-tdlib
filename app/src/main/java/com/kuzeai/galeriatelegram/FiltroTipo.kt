package com.kuzeai.galeriatelegram

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val ICONOS_FILTRO = listOf(R.drawable.ic_filtro_todo, R.drawable.ic_foto, R.drawable.ic_video)

private fun nombresFiltro() = listOf(txt(R.string.s_all), txt(R.string.s_photos), txt(R.string.s_videos))

/** Filtro Todo / Fotos / Videos. Estilos: 0 actual, 1 cápsula, 2 texto, 3 expandible. */
@Composable
internal fun FiltroTipo(estilo: Int, filtro: Int, cantidad: Int?, alFiltrar: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    val nombres = nombresFiltro()
    val margen = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 8.dp)
    when (estilo) {
        0 -> Row(margen.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            nombres.forEachIndexed { i, t ->
                FilterChip(selected = filtro == i, onClick = { alFiltrar(i) }, shape = CircleShape, label = { Text(t) })
            }
        }
        1 -> BoxWithConstraints(margen.clip(CircleShape).background(c.surfaceContainerHigh).padding(5.dp).height(44.dp)) {
            val ancho = maxWidth / 3
            val x by animateDpAsState(ancho * filtro, spring(0.75f, 400f), label = "pastilla")
            Box(Modifier.offset(x = x).width(ancho).fillMaxHeight().background(c.primary, CircleShape))
            Row {
                nombres.forEachIndexed { i, t ->
                    val color = if (filtro == i) c.onPrimary else c.onSurfaceVariant
                    Row(
                        Modifier.width(ancho).fillMaxHeight().clip(CircleShape).clickable { alFiltrar(i) },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(pintor(ICONOS_FILTRO[i]), null, Modifier.size(18.dp), tint = color)
                        Spacer(Modifier.width(6.dp))
                        Text(t, style = MaterialTheme.typography.titleSmall, color = color, maxLines = 1)
                    }
                }
            }
        }
        2 -> Row(margen.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.Bottom) {
            nombres.forEachIndexed { i, t ->
                val activo = filtro == i
                Column(Modifier.clip(CircleShape).clickable { alFiltrar(i) }.animateContentSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        t,
                        style = if (activo) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                        fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (activo) c.onSurface else c.onSurfaceVariant
                    )
                    Box(Modifier.padding(top = 3.dp).width(22.dp).height(5.dp).background(if (activo) c.primary else c.primary.copy(alpha = 0f), CircleShape))
                }
            }
        }
        else -> Row(margen, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            nombres.forEachIndexed { i, t ->
                val activo = filtro == i
                val fondo by animateColorAsState(if (activo) c.primary else c.surfaceContainerHigh, spring(stiffness = 250f), label = "fondo")
                val color by animateColorAsState(if (activo) c.onPrimary else c.onSurfaceVariant, spring(stiffness = 250f), label = "color")
                val lado by animateDpAsState(if (activo) 24.dp else 12.dp, spring(0.7f, 250f), label = "lado")
                // El texto que se encoge conserva su cantidad mientras se va
                val ultimo = remember { arrayOf(t) }
                if (activo) ultimo[0] = if (cantidad == null) t else "$t · $cantidad"
                Row(
                    Modifier.height(44.dp).clip(CircleShape).background(fondo).clickable { alFiltrar(i) }
                        .widthIn(min = 44.dp).padding(horizontal = lado),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(pintor(ICONOS_FILTRO[i]), if (activo) null else t, Modifier.size(20.dp), tint = color)
                    AnimatedVisibility(
                        activo,
                        enter = expandHorizontally(spring(0.7f, 250f), Alignment.Start) + fadeIn(spring(stiffness = 250f)),
                        exit = shrinkHorizontally(spring(1f, 250f), Alignment.Start) + fadeOut(spring(stiffness = 400f))
                    ) {
                        Text(ultimo[0], Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleSmall, color = color, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Elegir el estilo del filtro, con una muestra de cada uno. */
@Composable
internal fun SelectorEstiloFiltro() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val c = MaterialTheme.colorScheme
    val estilos = listOf(txt(R.string.s_filter_classic), txt(R.string.s_filter_capsule), txt(R.string.s_filter_text), txt(R.string.s_filter_expand))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        estilos.forEachIndexed { i, nombre ->
            val activo = Apariencia.estiloFiltro(ctx) == i
            val elegir = { Apariencia.fijarEstiloFiltro(ctx, i) }
            Column(
                Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                    .background(if (activo) c.primaryContainer else c.surfaceContainerHighest)
                    .clickable(onClick = elegir).padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(nombre, style = MaterialTheme.typography.labelLarge, color = if (activo) c.onPrimaryContainer else c.onSurface)
                FiltroTipo(i, 0, null) { elegir() }
            }
        }
    }
}
