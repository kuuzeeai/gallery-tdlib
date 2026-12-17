package com.kuzeai.galeriatelegram

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Círculo translúcido que aparece y se desvanece cada vez que cambia [veces]. */
@Composable
internal fun PulsoVideo(veces: Int, pausa: Boolean, modifier: Modifier) {
    val escala = remember { Animatable(0f) }
    val alfa = remember { Animatable(0f) }
    LaunchedEffect(veces) {
        if (veces == 0) return@LaunchedEffect
        escala.snapTo(0.4f)
        alfa.snapTo(1f)
        escala.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
        delay(250)
        alfa.animateTo(0f, tween(300))
    }
    Box(
        modifier.size(82.dp).graphicsLayer {
            scaleX = escala.value
            scaleY = escala.value
            alpha = alfa.value
        }.background(Color.Black.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource(if (pausa) R.drawable.ic_play else R.drawable.ic_pausa), null,
            Modifier.size(41.dp), tint = Color.White.copy(alpha = 0.75f)
        )
    }
}
