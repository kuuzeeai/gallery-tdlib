package com.kuzeai.galeriatelegram

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Brillo que cruza la pantalla en diagonal; todas las piezas comparten la misma franja. */
private fun Modifier.brillo(): Modifier = composed {
    val oscuro = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val base = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val luz = Color.White.copy(alpha = if (oscuro) 0.16f else 0.75f)
    var pos by remember { mutableStateOf(Offset.Zero) }
    val x by rememberInfiniteTransition(label = "brillo").animateFloat(
        -600f, 1800f,
        infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "x"
    )
    onGloballyPositioned { pos = it.positionInRoot() }.drawBehind {
        drawRect(base)
        val inicio = Offset(x - pos.x, -pos.y * 0.3f)
        drawRect(Brush.linearGradient(listOf(Color.Transparent, luz, Color.Transparent), inicio, inicio + Offset(500f, 200f)))
    }
}

/** La galería "vacía pero con forma": recuerdos, filtros, días y fotos brillando mientras cargan. */
@Composable
internal fun EsqueletoGaleria(cabecera: @Composable () -> Unit) {
    val columnas = Apariencia.columnas(LocalContext.current)
    Column(Modifier.fillMaxSize().padding(top = 4.dp)) {
        Box(
            Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp)
                .fillMaxWidth().height(230.dp).clip(RoundedCornerShape(28.dp)).brillo()
        )
        Box(Modifier.padding(horizontal = 12.dp)) { cabecera() }
        listOf(1, columnas + 3, columnas).forEach { cantidad ->
            Row(
                Modifier.fillMaxWidth().padding(start = 10.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(150.dp).height(32.dp).clip(CircleShape).brillo())
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(32.dp).clip(CircleShape).brillo())
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                (0 until cantidad).chunked(columnas).forEach { fila ->
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(columnas) { i ->
                            Box(
                                Modifier.weight(1f).aspectRatio(1f).then(
                                    if (i < fila.size) Modifier.clip(RoundedCornerShape(16.dp)).brillo() else Modifier
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
