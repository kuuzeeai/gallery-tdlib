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
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.unit.dp

/** True cuando el tema elegido es Neumo (relieve suave). */
internal val LocalNeu = compositionLocalOf { false }

/** Relieve suave: luz arriba-izquierda y sombra abajo-derecha, calculadas del color de la propia app (sirve con cualquier paleta). */
internal fun Modifier.neu(forma: Shape, luz: Boolean = true): Modifier = composed {
    if (!LocalNeu.current) Modifier else {
        val base = MaterialTheme.colorScheme.surface
        val claro = base.luminance() > 0.5f
        val colorLuz = if (claro) Color.White else Color(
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
                n.save(); n.translate(-d, -d); if (luz) { pintura.color = colorLuz.toArgb(); n.drawPath(p, pintura) }; n.restore()
            }
        }
    }
}

/** Relieve hundido (campos de texto): sombra adentro arriba-izquierda y luz abajo-derecha. */
internal fun Modifier.neuH(forma: Shape): Modifier = composed {
    if (!LocalNeu.current) Modifier else {
        val base = MaterialTheme.colorScheme.surface
        val claro = base.luminance() > 0.5f
        val colorLuz = if (claro) Color.White else Color(
            red = base.red + (1f - base.red) * 0.10f, green = base.green + (1f - base.green) * 0.10f, blue = base.blue + (1f - base.blue) * 0.10f,
        )
        val sombra = if (claro) Color(base.red * 0.68f, base.green * 0.70f, base.blue * 0.76f, 0.6f) else Color.Black.copy(alpha = 0.55f)
        Modifier.drawWithContent {
            drawContent()
            val o = forma.createOutline(size, layoutDirection, this)
            val p = when (o) {
                is Outline.Generic -> o.path
                is Outline.Rounded -> Path().apply { addRoundRect(o.roundRect) }
                is Outline.Rectangle -> Path().apply { addRect(o.rect) }
            }.asAndroidPath()
            val d = 3.dp.toPx()
            val m = d * 8f
            val marco = android.graphics.Path().apply {
                fillType = android.graphics.Path.FillType.EVEN_ODD
                addRect(-m, -m, size.width + m, size.height + m, android.graphics.Path.Direction.CW)
                addPath(p)
            }
            val pintura = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                maskFilter = BlurMaskFilter(d * 1.6f, BlurMaskFilter.Blur.NORMAL)
            }
            drawIntoCanvas { c ->
                val n = c.nativeCanvas
                n.save(); n.clipPath(p)
                n.save(); n.translate(d, d); pintura.color = sombra.toArgb(); n.drawPath(marco, pintura); n.restore()
                n.save(); n.translate(-d, -d); pintura.color = colorLuz.toArgb(); n.drawPath(marco, pintura); n.restore()
                n.restore()
            }
        }
    }
}

// ---- Botones y chips: en Neumo quedan del color de la app con relieve; en los otros temas son los de Material ----

@Composable
private fun neuColores(): ButtonColors {
    val c = MaterialTheme.colorScheme
    return ButtonDefaults.buttonColors(
        containerColor = c.surface, contentColor = c.primary,
        disabledContainerColor = c.surface, disabledContentColor = c.onSurface.copy(alpha = 0.38f)
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NBoton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shapes: ButtonShapes = ButtonDefaults.shapes(), content: @Composable RowScope.() -> Unit) {
    if (LocalNeu.current) Button(onClick = onClick, modifier = modifier.neu(CircleShape), enabled = enabled, shapes = shapes, colors = neuColores(), content = content)
    else Button(onClick = onClick, modifier = modifier, enabled = enabled, shapes = shapes, content = content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NBotonT(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shapes: ButtonShapes = ButtonDefaults.shapes(), content: @Composable RowScope.() -> Unit) {
    if (LocalNeu.current) FilledTonalButton(onClick = onClick, modifier = modifier.neu(CircleShape), enabled = enabled, shapes = shapes, colors = neuColores(), content = content)
    else FilledTonalButton(onClick = onClick, modifier = modifier, enabled = enabled, shapes = shapes, content = content)
}

@Composable
internal fun NIcono(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (LocalNeu.current) FilledTonalIconButton(
        onClick = onClick, modifier = modifier.neu(CircleShape),
        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.primary),
        content = content
    ) else FilledTonalIconButton(onClick = onClick, modifier = modifier, content = content)
}

@Composable
internal fun NIconoF(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (LocalNeu.current) FilledIconButton(
        onClick = onClick, modifier = modifier.neu(CircleShape),
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.primary),
        content = content
    ) else FilledIconButton(onClick = onClick, modifier = modifier, content = content)
}

@Composable
internal fun NChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    if (LocalNeu.current) FilterChip(
        selected = selected, onClick = onClick, label = label, modifier = Modifier.neu(CircleShape), shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(containerColor = c.surface, selectedContainerColor = c.primaryContainer),
        border = null
    ) else FilterChip(selected = selected, onClick = onClick, label = label, shape = CircleShape)
}
