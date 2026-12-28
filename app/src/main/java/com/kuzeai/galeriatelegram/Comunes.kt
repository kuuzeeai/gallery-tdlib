@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Botón redondo de volver, igual en todas las pantallas. */
@Composable
internal fun BotonAtras(alVolver: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalIconButton(onClick = alVolver, modifier = modifier.size(44.dp)) {
        Icon(pintor(R.drawable.ic_atras), contentDescription = txt(R.string.s_back), modifier = Modifier.size(22.dp))
    }
}

/** Cabecera de sección: el título va al lado del botón de volver. */
@Composable
internal fun BarraPantalla(
    titulo: String,
    subtitulo: String = "",
    alVolver: () -> Unit,
    scroll: TopAppBarScrollBehavior,
    acciones: @Composable RowScope.() -> Unit = {}
) {
    CenterAlignedTopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent
        ),
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(titulo, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitulo.isNotEmpty()) Text(subtitulo, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            }
        },
        navigationIcon = { BotonAtras(alVolver, Modifier.padding(start = 8.dp)) },
        actions = acciones,
        scrollBehavior = scroll
    )
}

/** Icono en un círculo, para encabezar una tarjeta. */
@Composable
internal fun IconoSeccion(icono: Int) {
    val c = MaterialTheme.colorScheme
    Box(Modifier.size(48.dp).background(c.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
        Icon(pintor(icono), null, Modifier.size(24.dp), tint = c.onPrimaryContainer)
    }
}

/** Pantalla sin contenido: icono en un círculo, título y explicación. */
@Composable
internal fun EstadoVacio(icono: Int, titulo: String, detalle: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(112.dp).background(c.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(pintor(icono), null, Modifier.size(48.dp), tint = c.onPrimaryContainer)
        }
        Text(titulo, style = MaterialTheme.typography.titleLargeEmphasized, textAlign = TextAlign.Center)
        Text(detalle, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
