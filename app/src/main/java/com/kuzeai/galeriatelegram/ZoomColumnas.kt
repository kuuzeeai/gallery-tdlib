package com.kuzeai.galeriatelegram

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback

/** Zoom con dos dedos en la cuadrícula: separar da menos columnas (3) y juntar, más (5). */
@Composable
internal fun Modifier.zoomColumnas(): Modifier {
    val ctx = LocalContext.current
    val vibrar = LocalHapticFeedback.current
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var base = 0f
            var dos = false
            do {
                val evento = awaitPointerEvent(PointerEventPass.Initial)
                val activos = evento.changes.filter { it.pressed }
                if (activos.size >= 2) {
                    dos = true
                    val d = (activos[0].position - activos[1].position).getDistance()
                    if (base == 0f) base = d
                    val escala = if (base > 0f) d / base else 1f
                    val paso = if (escala > 1.25f) -1 else if (escala < 0.8f) 1 else 0
                    if (paso != 0) {
                        val actual = Apariencia.columnas(ctx)
                        val nuevo = (actual + paso).coerceIn(3, 5)
                        if (nuevo != actual) {
                            Apariencia.fijarColumnas(ctx, nuevo)
                            vibrar.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        base = d
                    }
                } else {
                    base = 0f
                }
                // Con dos dedos no se desplaza ni se abre nada
                if (dos) evento.changes.forEach { it.consume() }
            } while (evento.changes.any { it.pressed })
        }
    }
}
