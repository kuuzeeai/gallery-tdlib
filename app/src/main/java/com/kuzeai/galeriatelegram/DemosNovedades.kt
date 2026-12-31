package com.kuzeai.galeriatelegram

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp

/** Ejemplos animados: mini pantallas de la app, paso a paso. 0 fotos a Privado, 1 álbum en Privado. */
@Composable
internal fun DemoNovedad(cual: Int) {
    val t by rememberInfiniteTransition(label = "demo").animateFloat(
        0f, 1f, infiniteRepeatable(tween(8000, easing = LinearEasing)), label = "t"
    )
    if (cual == 0) DemoMover(t) else DemoAlbum(t)
}

private fun tramo(t: Float, desde: Float, hasta: Float) =
    FastOutSlowInEasing.transform(((t - desde) / (hasta - desde)).coerceIn(0f, 1f))

@Composable
private fun colorFoto(i: Int): Color {
    val c = MaterialTheme.colorScheme
    return listOf(c.primaryContainer, c.tertiaryContainer, c.secondaryContainer)[i % 3]
}

@Composable
private fun Foto(i: Int, lado: Dp, modifier: Modifier = Modifier, marcada: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Box(modifier.size(lado).clip(RoundedCornerShape(12.dp)).background(colorFoto(i)), contentAlignment = Alignment.Center) {
        Icon(pintor(R.drawable.ic_foto), null, Modifier.size(lado * 0.45f), tint = c.onSurfaceVariant)
        if (marcada) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(3.dp).size(18.dp).background(c.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) { Icon(pintor(R.drawable.ic_check), null, Modifier.size(12.dp), tint = c.onPrimary) }
        }
    }
}

/** El dedo que toca: (x, y) es el punto tocado. */
@Composable
private fun Dedo(x: Dp, y: Dp, t: Float, momento: Float) {
    val d = (t - momento) / 0.07f
    if (d < -1f || d > 1f) return
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.offset(x - 17.dp, y - 17.dp).size(34.dp)
            .graphicsLayer {
                val e = 0.75f + 0.45f * kotlin.math.abs(d)
                scaleX = e
                scaleY = e
            }
            .background(c.onSurface.copy(alpha = 0.3f), CircleShape)
    )
}

/** Título de la mini pantalla arriba, la escena en medio y abajo qué se está haciendo. */
@Composable
private fun Marco(titulo: Int, paso: Int, escena: @Composable (Dp, Dp) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(txt(titulo), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp)) {
            escena(maxWidth, maxHeight)
        }
        Text(
            txt(paso),
            Modifier.background(c.primary, CircleShape).padding(horizontal = 14.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelLarge,
            color = c.onPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun DemoMover(t: Float) {
    val c = MaterialTheme.colorScheme
    val dentro = t >= 0.72f
    val paso = when {
        t < 0.4f -> R.string.s_demo_select
        dentro -> R.string.s_demo_in_private
        else -> R.string.s_demo_lock
    }
    Marco(if (dentro) R.string.s_private else R.string.s_gallery, paso) { ancho, alto ->
        val hueco = 6.dp
        val lado = minOf((ancho - hueco * 3) / 4, (alto - 52.dp) / 2)
        val inicio = (ancho - lado * 4 - hueco * 3) / 2
        val botonX = ancho / 2
        val botonY = alto - 20.dp
        val elegidas = listOf(1, 2, 6)
        if (!dentro) {
            val vuela = tramo(t, 0.52f, 0.68f)
            repeat(8) { i ->
                val x = inicio + (lado + hueco) * (i % 4)
                val y = (lado + hueco) * (i / 4)
                val orden = elegidas.indexOf(i)
                val marcada = orden >= 0 && t > 0.1f + orden * 0.11f
                if (!marcada) Foto(i, lado, Modifier.offset(x, y))
                else if (vuela < 1f) Foto(
                    i, lado,
                    Modifier.offset(lerp(x, botonX - lado / 2, vuela), lerp(y, botonY - lado / 2, vuela))
                        .graphicsLayer {
                            val e = 0.86f - 0.66f * vuela
                            scaleX = e
                            scaleY = e
                        },
                    marcada = true
                )
            }
            // La barra con el candado aparece al seleccionar
            val sube = tramo(t, 0.12f, 0.2f)
            Box(
                Modifier.offset(botonX - 20.dp, botonY - 20.dp).size(40.dp)
                    .graphicsLayer {
                        alpha = sube
                        translationY = (1f - sube) * 40f
                    }
                    .background(c.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) { Icon(pintor(R.drawable.ic_candado), null, Modifier.size(20.dp), tint = c.onPrimary) }
            listOf(0.1f, 0.21f, 0.32f).forEachIndexed { n, momento ->
                val i = elegidas[n]
                Dedo(inicio + (lado + hueco) * (i % 4) + lado / 2, (lado + hueco) * (i / 4) + lado / 2, t, momento)
            }
            Dedo(botonX, botonY, t, 0.49f)
        } else {
            elegidas.forEachIndexed { n, i ->
                val entra = tramo(t, 0.73f + n * 0.04f, 0.81f + n * 0.04f)
                Foto(
                    i, lado,
                    Modifier.offset(inicio + (lado + hueco) * n, 0.dp).graphicsLayer {
                        alpha = entra
                        scaleX = 0.5f + 0.5f * entra
                        scaleY = 0.5f + 0.5f * entra
                    }
                )
            }
        }
    }
}

@Composable
private fun DemoAlbum(t: Float) {
    val c = MaterialTheme.colorScheme
    val paso = when {
        t < 0.18f -> R.string.s_demo_tap_create
        t < 0.42f -> R.string.s_demo_name
        t < 0.72f -> R.string.s_demo_pick
        else -> R.string.s_demo_done
    }
    Marco(R.string.s_private, paso) { ancho, alto ->
        val hueco = 8.dp
        val lado = minOf((ancho - hueco * 2) / 3, alto)
        val nombre = txt(R.string.s_demo_album_name)
        val listo = tramo(t, 0.72f, 0.82f)
        if (t < 0.18f || t >= 0.72f) {
            // "Crear álbum" se corre para dejar sitio al álbum nuevo
            Column(
                Modifier.offset(lerp(0.dp, lado + hueco, listo), 0.dp).size(lado)
                    .clip(RoundedCornerShape(20.dp)).background(c.surface),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
            ) {
                Icon(pintor(R.drawable.ic_agregar), null, Modifier.size(24.dp))
                Text(txt(R.string.s_create_album), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
            if (t >= 0.72f) Box(
                Modifier.size(lado).graphicsLayer {
                    alpha = listo
                    scaleX = 0.4f + 0.6f * listo
                    scaleY = 0.4f + 0.6f * listo
                }.clip(RoundedCornerShape(20.dp)).background(c.primaryContainer)
            ) {
                Icon(pintor(R.drawable.ic_foto), null, Modifier.align(Alignment.Center).size(lado * 0.4f))
                Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                    Text(nombre, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    Text(textoCantidad(2), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
            Dedo(lado / 2, lado / 2, t, 0.11f)
        } else if (t < 0.42f) {
            // Diálogo: se escribe el nombre
            val entra = tramo(t, 0.18f, 0.23f)
            val letras = (nombre.length * ((t - 0.23f) / 0.11f).coerceIn(0f, 1f)).toInt()
            val anchoDialogo = minOf(ancho, 220.dp)
            val x = (ancho - anchoDialogo) / 2
            Column(
                Modifier.offset(x, 4.dp).size(anchoDialogo, 96.dp)
                    .graphicsLayer {
                        alpha = entra
                        scaleX = 0.7f + 0.3f * entra
                        scaleY = 0.7f + 0.3f * entra
                    }
                    .clip(RoundedCornerShape(24.dp)).background(c.surface).padding(12.dp)
            ) {
                Text(
                    nombre.take(letras) + "|",
                    Modifier.fillMaxWidth().background(c.surfaceContainerHighest, RoundedCornerShape(14.dp)).padding(10.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    txt(R.string.s_create),
                    Modifier.align(Alignment.End).padding(top = 8.dp, end = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = c.primary
                )
            }
            Dedo(x + anchoDialogo - 40.dp, 76.dp, t, 0.38f)
        } else {
            // El selector sube desde abajo y se marcan dos fotos
            val sube = tramo(t, 0.42f, 0.5f)
            val l = minOf((ancho - hueco * 3) / 4, alto)
            val inicio = (ancho - l * 4 - hueco * 3) / 2
            repeat(4) { i ->
                val marcada = (i == 0 && t > 0.55f) || (i == 2 && t > 0.64f)
                Foto(
                    i, l,
                    Modifier.offset(inicio + (l + hueco) * i, 0.dp).graphicsLayer {
                        alpha = sube
                        translationY = (1f - sube) * 120f
                    },
                    marcada = marcada
                )
            }
            Dedo(inicio + l / 2, l / 2, t, 0.55f)
            Dedo(inicio + (l + hueco) * 2 + l / 2, l / 2, t, 0.64f)
        }
    }
}
