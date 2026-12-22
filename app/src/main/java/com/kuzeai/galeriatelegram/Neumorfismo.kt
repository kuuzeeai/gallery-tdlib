package com.kuzeai.galeriatelegram

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

/** True cuando el tema elegido es Neumo (relieve suave). */
internal val LocalNeu = compositionLocalOf { false }

/** Relieve suave: luz arriba-izquierda y sombra abajo-derecha, calculadas del color de la propia app (sirve con cualquier paleta). */
internal fun Modifier.neu(forma: Shape): Modifier = composed {
    if (!LocalNeu.current) Modifier else {
        val base = MaterialTheme.colorScheme.surface
        val claro = base.luminance() > 0.5f
        val luz = if (claro) Color.White else Color(
            red = base.red + (1f - base.red) * 0.10f, green = base.green + (1f - base.green) * 0.10f, blue = base.blue + (1f - base.blue) * 0.10f,
        )
        val sombra = if (claro) Color(base.red * 0.68f, base.green * 0.70f, base.blue * 0.76f, 0.75f) else Color.Black.copy(alpha = 0.55f)
        Modifier.drawBehind {
            val o = forma.createOutline(size, layoutDirection, this)
            val p = when (o) {
                is Outline.Generic -> o.path
                is Outline.Rounded -> Path().apply { addRoundRect(o.roundRect) }
                is Outline.Rectangle -> Path().apply { addRect(o.rect) }
            }.asAndroidPath()
            val d = 6.dp.toPx()
            val pintura = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                maskFilter = BlurMaskFilter(d * 2f, BlurMaskFilter.Blur.NORMAL)
            }
            drawIntoCanvas { c ->
                val n = c.nativeCanvas
                n.save(); n.translate(d, d); pintura.color = sombra.toArgb(); n.drawPath(p, pintura); n.restore()
                n.save(); n.translate(-d, -d); pintura.color = luz.toArgb(); n.drawPath(p, pintura); n.restore()
            }
        }
    }
}
