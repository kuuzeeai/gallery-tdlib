package com.kuzeai.galeriatelegram

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import kotlinx.coroutines.delay

/** Dónde tocó la persona por última vez una burbuja: de ahí "crece" la pantalla que se abre. */
object OrigenToque {
    var ultimo: Offset = Offset.Unspecified

    fun tomar(): Offset {
        val o = ultimo
        ultimo = Offset.Unspecified
        return o
    }
}

/** Crece desde el punto tocado (o, si no se sabe, solo se agranda un poco y se desvanece). */
internal fun Modifier.crecimiento(progreso: () -> Float, origen: () -> Offset): Modifier = graphicsLayer {
    val p = progreso()
    val o = origen()
    if (o.isSpecified && size.width > 0f && size.height > 0f) {
        transformOrigin = TransformOrigin(
            (o.x / size.width).coerceIn(0f, 1f),
            (o.y / size.height).coerceIn(0f, 1f)
        )
        val e = 0.12f + 0.88f * p
        scaleX = e
        scaleY = e
        alpha = (p * 2.5f).coerceIn(0f, 1f)
        shape = RoundedCornerShape(percent = ((1f - p) * 50f).toInt().coerceIn(0, 50))
        clip = true
    } else {
        val e = 0.92f + 0.08f * p
        scaleX = e
        scaleY = e
        alpha = p.coerceIn(0f, 1f)
    }
}

/** Pantalla encima de todo que crece desde la burbuja tocada al abrirse y se encoge al cerrarse. */
@Composable
internal fun Crece(
    visible: Boolean,
    modifier: Modifier = Modifier,
    rigidez: Float = Spring.StiffnessMediumLow,
    salida: Int = 240,
    contenido: @Composable () -> Unit
) {
    val p = remember { Animatable(if (visible) 1f else 0f) }
    var montado by remember { mutableStateOf(visible) }
    var origen by remember { mutableStateOf(Offset.Unspecified) }
    LaunchedEffect(visible) {
        if (visible) {
            origen = OrigenToque.tomar()
            montado = true
            p.animateTo(1f, spring(Spring.DampingRatioNoBouncy, rigidez))
        } else {
            p.animateTo(0f, tween(salida))
            montado = false
        }
    }
    if (montado) {
        Box(modifier.fillMaxSize().crecimiento({ p.value }, { origen })) { contenido() }
    }
}

/** El selector de fotos sube desde abajo al abrirse y baja al cerrarse o al agregar. */
@Composable
internal fun <T : Any> SubeSelector(valor: T?, modifier: Modifier = Modifier, contenido: @Composable (T) -> Unit) {
    // Se conserva lo último para que siga dibujado mientras sale
    var ultimo by remember { mutableStateOf(valor) }
    if (valor != null) ultimo = valor
    AnimatedVisibility(
        visible = valor != null,
        modifier = modifier.fillMaxSize(),
        enter = slideInVertically(spring(0.85f, 180f)) { it } + fadeIn(tween(350)),
        exit = slideOutVertically(tween(420)) { it } + fadeOut(tween(420))
    ) {
        ultimo?.let { contenido(it) }
    }
}

/** Al aparecer la pantalla, cada bloque sube y se agranda con un pequeño retraso entre uno y otro. */
internal fun Modifier.aparece(indice: Int): Modifier = composed {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(indice * 70L)
        p.animateTo(1f, spring(0.75f, Spring.StiffnessLow))
    }
    graphicsLayer {
        alpha = p.value.coerceIn(0f, 1f)
        translationY = (1f - p.value) * 60f
        val e = 0.92f + 0.08f * p.value
        scaleX = e
        scaleY = e
    }
}

/** Guarda dónde tocaste (sin quitarle el toque a nadie) para que la pantalla que se abra crezca desde ahí. */
internal fun Modifier.registraToque(): Modifier = composed {
    var pos by remember { mutableStateOf(Offset.Zero) }
    this.onGloballyPositioned { pos = it.positionInWindow() }
        .pointerInput(Unit) {
            awaitEachGesture {
                val d = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                OrigenToque.ultimo = pos + d.position
            }
        }
}
