@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Barra flotante: pestañas Galería / Álbumes / Favoritos y un círculo de búsqueda aparte. */
@Composable
fun BarraInferior(
    seleccion: Int,
    mostrarBusqueda: Boolean,
    busquedaActiva: Boolean,
    alElegir: (Int) -> Unit,
    alBuscar: () -> Unit,
    modifier: Modifier = Modifier,
    fondoCristal: com.kyant.backdrop.Backdrop? = null
) {
    if (Apariencia.seleccionando > 0) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.26.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = if (fondoCristal != null) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = if (fondoCristal != null) 0.dp else 6.dp,
            tonalElevation = 3.dp,
            modifier = if (fondoCristal != null)
                Modifier.cristal(fondoCristal, MaterialTheme.colorScheme.surface.copy(alpha = 0.4f)) else Modifier
        ) {
            Row(
                modifier = Modifier.padding(6.84.dp),
                horizontalArrangement = Arrangement.spacedBy(3.42.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Pestana(R.drawable.ic_galeria, txt(R.string.s_gallery), seleccion == 0, fondoCristal != null) { alElegir(0) }
                Pestana(R.drawable.ic_album, txt(R.string.s_albums), seleccion == 1, fondoCristal != null) { alElegir(1) }
                // Favoritos ya no está en la barra: se entra desde Álbumes
            }
        }
        AnimatedVisibility(
            visible = mostrarBusqueda,
            enter = scaleIn(spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)) + fadeIn(),
            exit = scaleOut() + fadeOut()
        ) {
            val fondo by animateColorAsState(
                if (busquedaActiva) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.primaryContainer,
                spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
                label = "fondoBuscar"
            )
            val tinta = if (busquedaActiva) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onPrimaryContainer
            Surface(
                onClick = alBuscar,
                shape = CircleShape,
                color = if (fondoCristal != null) Color.Transparent else fondo,
                contentColor = if (fondoCristal != null) Color.White else tinta,
                shadowElevation = if (fondoCristal != null) 0.dp else 6.dp,
                modifier = Modifier.size(54.72.dp).then(
                    if (fondoCristal != null) Modifier.cristal(fondoCristal, fondo.copy(alpha = 0.55f)) else Modifier
                )
            ) {
                Box(
                    Modifier.fillMaxSize().background(if (fondoCristal != null && busquedaActiva) Color.White.copy(alpha = 0.28f) else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(R.drawable.ic_buscar),
                        contentDescription = txt(R.string.s_search),
                        modifier = Modifier.size(20.52.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Pestana(icono: Int, texto: String, elegida: Boolean, vidrio: Boolean, alTocar: () -> Unit) {
    val animacion = spring<Color>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
    val fondo by animateColorAsState(
        targetValue = if (vidrio) (if (elegida) Color.White.copy(alpha = 0.28f) else Color.Transparent)
        else if (elegida) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = animacion,
        label = "fondoPestana"
    )
    val contenido by animateColorAsState(
        targetValue = if (vidrio) Color.White
        else if (elegida) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = animacion,
        label = "contenidoPestana"
    )
    Surface(
        onClick = alTocar,
        shape = CircleShape,
        color = fondo,
        contentColor = contenido,
        modifier = Modifier.animateContentSize(
            spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)
        )
    ) {
        Row(
            modifier = Modifier.height(44.46.dp).padding(horizontal = 15.39.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(icono), contentDescription = texto, modifier = Modifier.size(20.52.dp))
            AnimatedVisibility(
                visible = elegida,
                enter = expandHorizontally() + fadeIn(),
                exit = shrinkHorizontally() + fadeOut()
            ) {
                Text(
                    text = texto,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.97.sp, lineHeight = 17.1.sp),
                    maxLines = 1,
                    modifier = Modifier.padding(start = 6.84.dp)
                )
            }
        }
    }
}
