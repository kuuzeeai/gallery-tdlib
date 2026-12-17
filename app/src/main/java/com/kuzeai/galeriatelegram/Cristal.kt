package com.kuzeai.galeriatelegram

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

/** Cristal líquido (como en Jikai): desenfoca y curva lo que hay detrás. Completo desde Android 13. */
internal fun Modifier.cristal(fondo: Backdrop, tinte: Color, forma: Shape = CircleShape): Modifier = drawBackdrop(
    backdrop = fondo,
    shape = { forma },
    effects = {
        vibrancy()
        blur(3.dp.toPx())
        lens(8.dp.toPx(), 16.dp.toPx())
    },
    onDrawSurface = { drawRect(tinte) }
)
