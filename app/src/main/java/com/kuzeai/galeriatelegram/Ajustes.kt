@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import androidx.compose.runtime.CompositionLocalProvider
import com.kyant.backdrop.backdrops.layerBackdrop
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

/** Pantalla de Ajustes: aquí vive lo que antes estaba en la pantalla de inicio. */
@Composable
fun Ajustes(
    modifier: Modifier = Modifier,
    alVolver: () -> Unit = {},
    alAbrir: (String) -> Unit = {}
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val cristalA = Apariencia.cristal(androidx.compose.ui.platform.LocalContext.current)
    val fondoA = com.kyant.backdrop.backdrops.rememberLayerBackdrop()
    Box(modifier.fillMaxSize()) {
        if (cristalA) Box(Modifier.matchParentSize().layerBackdrop(fondoA).fondoVivo())
        CompositionLocalProvider(LocalFondoCristal provides (if (cristalA) fondoA else null)) {
    Column(Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection)) {
        LargeFlexibleTopAppBar(
            colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                scrolledContainerColor = androidx.compose.ui.graphics.Color.Transparent
            ),
            title = { Text(txt(R.string.s_settings), style = MaterialTheme.typography.headlineLargeEmphasized) },
            navigationIcon = {
                FilledTonalIconButton(
                    onClick = alVolver,
                    modifier = Modifier.padding(start = 8.dp).size(52.dp).cristalSiActivo(androidx.compose.foundation.shape.CircleShape),
                    colors = colorBotonCristal()
                ) {
                    Icon(painterResource(R.drawable.ic_atras), contentDescription = txt(R.string.s_back))
                }
            },
            actions = {
                FilledTonalIconButton(
                    onClick = { alAbrir("acerca") },
                    modifier = Modifier.padding(end = 8.dp).size(52.dp).cristalSiActivo(androidx.compose.foundation.shape.CircleShape),
                    colors = colorBotonCristal()
                ) {
                    Icon(painterResource(R.drawable.ic_info), contentDescription = txt(R.string.s_about))
                }
            },
            scrollBehavior = scroll
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TarjetaPerfilAjustes { alAbrir("perfil") }

            TituloSeccion(txt(R.string.s_backup2))
            FilaAbrir(txt(R.string.s_backup), txt(R.string.s_automatic_upload_and_downloa), R.drawable.ic_nube,
                MaterialShapes.Cookie9Sided.toShape()) { alAbrir("copia") }

            TituloSeccion(txt(R.string.s_customize))
            FilaAbrir(txt(R.string.s_appearance), txt(R.string.s_theme_palette_background_and), R.drawable.ic_galeria,
                MaterialShapes.Sunny.toShape()) { alAbrir("apariencia") }
            FilaAbrir(txt(R.string.s_playback), txt(R.string.s_video_and_viewer_gestures), R.drawable.ic_play,
                MaterialShapes.Cookie12Sided.toShape()) { alAbrir("reproduccion") }
        }
    }
        }
    }
}

/** Sección plegable dentro de una burbuja de ajustes. */
@Composable
private fun SubSeccion(titulo: String, contenido: @Composable () -> Unit) {
    var abierta by remember { mutableStateOf(false) }
    val giro by animateFloatAsState(if (abierta) 90f else -90f, label = "flechaSub")
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable { abierta = !abierta },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    titulo,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    painterResource(R.drawable.ic_atras), null,
                    Modifier.size(24.dp).graphicsLayer { rotationZ = giro }
                )
            }
            AnimatedVisibility(visible = abierta) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) { contenido() }
            }
        }
    }
}

/** Título pequeño que agrupa varias tarjetas de ajustes. */
@Composable
private fun TituloSeccion(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 8.dp)
    )
}

@Composable
private fun TarjetaAjuste(
    titulo: String? = null,
    icono: Int? = null,
    forma: Shape = MaterialShapes.Cookie12Sided.toShape(),
    tonoFuerte: Boolean = false,
    desplegable: Boolean = false,
    resumen: String? = null,
    abiertoFuera: Boolean? = null,
    alAlternar: (() -> Unit)? = null,
    contenido: @Composable () -> Unit
) {
    val c = MaterialTheme.colorScheme
    var abiertoLocal by remember { mutableStateOf(!desplegable) }
    val abierto = abiertoFuera ?: abiertoLocal
    val alternar: () -> Unit = { if (alAlternar != null) alAlternar() else abiertoLocal = !abiertoLocal }
    val giro by animateFloatAsState(if (abierto) 90f else -90f, label = "flechaTarjeta")
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = if (tonoFuerte) c.primaryContainer else colorCristal(c.surfaceContainerHigh),
        contentColor = if (tonoFuerte) c.onPrimaryContainer else c.onSurface,
        modifier = Modifier.fillMaxWidth().then(if (tonoFuerte) Modifier else Modifier.cristalSiActivo(RoundedCornerShape(32.dp), c.surfaceContainerHigh.copy(alpha = 0.4f)))
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = if (desplegable) Arrangement.Top else Arrangement.spacedBy(16.dp)
        ) {
            if (titulo != null && icono != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = if (desplegable) Modifier.fillMaxWidth().clickable { alternar() } else Modifier
                ) {
                    Box(
                        Modifier.size(52.dp).background(
                            if (tonoFuerte) c.primary else c.secondaryContainer, forma
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painterResource(icono), null,
                            Modifier.size(26.dp),
                            tint = if (tonoFuerte) c.onPrimary else c.onSecondaryContainer
                        )
                    }
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        Text(titulo, style = MaterialTheme.typography.titleLargeEmphasized)
                        if (resumen != null) {
                            Text(
                                resumen,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceVariant
                            )
                        }
                    }
                    if (desplegable) {
                        Icon(
                            painterResource(R.drawable.ic_atras), null,
                            Modifier.size(24.dp).graphicsLayer { rotationZ = giro }
                        )
                    }
                }
            }
            if (desplegable) {
                AnimatedVisibility(visible = abierto) {
                    Column(
                        modifier = Modifier.padding(top = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) { contenido() }
                }
            } else {
                contenido()
            }
        }
    }
}

/** Fila que abre la pantalla de un ajuste (crece desde donde se toca). */
@Composable
private fun FilaAbrir(titulo: String, resumen: String, icono: Int, forma: Shape, alTocar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = alTocar,
        shape = RoundedCornerShape(32.dp),
        color = colorCristal(c.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth().registraToque().cristalSiActivo(RoundedCornerShape(32.dp), c.surfaceContainerHigh.copy(alpha = 0.4f))
    ) {
        Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).background(c.secondaryContainer, forma), contentAlignment = Alignment.Center) {
                Icon(painterResource(icono), null, Modifier.size(26.dp), tint = c.onSecondaryContainer)
            }
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(titulo, style = MaterialTheme.typography.titleLargeEmphasized)
                Text(resumen, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
        }
    }
}
