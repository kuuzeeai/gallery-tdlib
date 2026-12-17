package com.kuzeai.galeriatelegram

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
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

/**
 * Cristal líquido (como en Jikai): desenfoca y curva lo que hay detrás, con un borde de brillo.
 * Completo desde Android 13. El [fondo] nunca debe contener al propio cristal (siempre es su hermano).
 */
internal fun Modifier.cristal(fondo: Backdrop, tinte: Color, forma: Shape = CircleShape): Modifier = drawBackdrop(
    backdrop = fondo,
    shape = { forma },
    effects = {
        vibrancy()
        blur(3.dp.toPx())
        lens(8.dp.toPx(), 16.dp.toPx())
    },
    onDrawSurface = { drawRect(tinte) }
).border(
    0.7.dp,
    Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.35f))),
    forma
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
    return if (f != null) this.cristal(f, tinte, forma) else this
}

/** El color normal, o transparente cuando el cristal pinta por debajo. */
@Composable
internal fun colorCristal(normal: Color): Color =
    if (LocalFondoCristal.current != null) Color.Transparent else normal

@Composable
internal fun colorBotonCristal(): IconButtonColors =
    IconButtonDefaults.filledTonalIconButtonColors(containerColor = colorCristal(MaterialTheme.colorScheme.secondaryContainer))
