package com.kuzeai.galeriatelegram

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import androidx.compose.ui.graphics.luminance
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

/**
 * Cristal líquido (como en Jikai): desenfoca y curva lo que hay detrás, con un borde de brillo.
 * Completo desde Android 13. El [fondo] nunca debe contener al propio cristal (siempre es su hermano).
 */
internal fun Modifier.cristal(fondo: Backdrop, tinte: Color = Color.Black.copy(alpha = 0.25f), forma: Shape = CircleShape, superficie: Color = Color.Black.copy(alpha = 0.25f)): Modifier = drawBackdrop(
    backdrop = fondo,
    shape = { forma },
    effects = {
        vibrancy()
        blur(3.dp.toPx())
        lens(8.dp.toPx(), 16.dp.toPx())
    },
    // Igual que Jikai: siempre negro al 25 %
    onDrawSurface = { drawRect(superficie) }
)

/** Fondo de cristal de la pantalla actual (null = efecto apagado o sin fondo grabado). */
internal val LocalFondoCristal = staticCompositionLocalOf<Backdrop?> { null }

/** Cristal si hay fondo en esta pantalla; si no, no cambia nada. */
@Composable
internal fun Modifier.cristalSiActivo(
    forma: Shape,
    tinte: Color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
): Modifier {
    val f = LocalFondoCristal.current
    val claro = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val sup = if (claro) Color.White.copy(alpha = 0.30f) else Color.Black.copy(alpha = 0.25f)
    return if (f != null) this.cristal(f, tinte, forma, sup) else this
}

/** El color normal, o transparente cuando el cristal pinta por debajo. */
@Composable
internal fun colorCristal(normal: Color): Color =
    if (LocalFondoCristal.current != null) Color.Transparent else normal

@Composable
internal fun colorBotonCristal(): IconButtonColors =
    IconButtonDefaults.filledTonalIconButtonColors(containerColor = colorCristal(MaterialTheme.colorScheme.secondaryContainer))

/**
 * Pantalla con fondo vivo grabado para el cristal: el fondo va en una capa aparte y el contenido
 * (con sus tarjetas de cristal) queda como hermano, nunca dentro de la capa que se graba.
 */
@Composable
internal fun ConFondoCristal(modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    if (!Apariencia.cristal(LocalContext.current)) {
        Box(modifier) { contenido() }
        return
    }
    val fondo = rememberLayerBackdrop()
    Box(modifier) {
        Box(Modifier.matchParentSize().layerBackdrop(fondo).fondoVivo())
        CompositionLocalProvider(LocalFondoCristal provides fondo) { contenido() }
    }
}

/** Filtro tipo píldora; de cristal cuando hay fondo grabado. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChipCristal(seleccionado: Boolean, alTocar: () -> Unit, texto: String) {
    val c = MaterialTheme.colorScheme
    val vidrio = LocalFondoCristal.current != null
    FilterChip(
        selected = seleccionado,
        onClick = alTocar,
        shape = CircleShape,
        modifier = Modifier.cristalSiActivo(CircleShape, c.secondaryContainer.copy(alpha = if (seleccionado) 0.7f else 0.2f)),
        colors = if (vidrio) FilterChipDefaults.filterChipColors(containerColor = Color.Transparent, selectedContainerColor = Color.Transparent)
        else FilterChipDefaults.filterChipColors(),
        label = { Text(texto) }
    )
}
