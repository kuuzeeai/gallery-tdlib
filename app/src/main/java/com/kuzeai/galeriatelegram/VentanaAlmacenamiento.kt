@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.kuzeai.galeriatelegram

import android.text.format.Formatter
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Ventana del acceso "Almacenamiento" de Álbumes: anillo con el uso del teléfono y el detalle. */
@Composable
fun VentanaAlmacenamiento(alCerrar: () -> Unit) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    var datos by remember { mutableStateOf(Espacio.leer()) }
    var liberable by remember { mutableStateOf<Long?>(null) }
    val cambios = Liberar.cambios.intValue

    LaunchedEffect(cambios) {
        datos = withContext(Dispatchers.IO) { Espacio.leer() }
        liberable = withContext(Dispatchers.IO) {
            if (!Liberar.puedeBorrar()) 0L
            else try { Liberar.buscar(ctx).sumOf { it.bytes } } catch (e: Exception) { 0L }
        }
    }

    val total = datos.total.coerceAtLeast(1L)
    val libre = datos.libre.coerceIn(0L, total)
    val usado = total - libre
    val lib = (liberable ?: 0L).coerceIn(0L, usado)
    val ocupado = usado - lib

    val resorte = spring<Float>(Spring.DampingRatioLowBouncy, Spring.StiffnessLow)
    val fOcupado by animateFloatAsState(ocupado.toFloat() / total, resorte, label = "ocupadoV")
    val fLiberable by animateFloatAsState(lib.toFloat() / total, resorte, label = "liberableV")

    val colorOcupado = c.primary
    val colorLiberable = c.tertiary
    val colorLibre = c.secondaryContainer
    val porcentaje = (usado * 100L / total).toInt()

    ModalBottomSheet(onDismissRequest = alCerrar) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text("Almacenamiento", style = MaterialTheme.typography.titleLarge)
            Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val grosor = 22.dp.toPx()
                    val tam = Size(size.width - grosor, size.height - grosor)
                    val esquina = Offset(grosor / 2f, grosor / 2f)
                    drawArc(colorLibre, 0f, 360f, false, esquina, tam, style = Stroke(grosor))
                    if (fOcupado > 0.002f) {
                        drawArc(colorOcupado, -90f, 360f * fOcupado, false, esquina, tam, style = Stroke(grosor))
                    }
                    if (fLiberable > 0.002f) {
                        drawArc(colorLiberable, -90f + 360f * fOcupado, 360f * fLiberable, false, esquina, tam, style = Stroke(grosor))
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$porcentaje%", style = MaterialTheme.typography.headlineLarge)
                    Text("usado", style = MaterialTheme.typography.bodyMedium)
                }
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FilaAlmacen(colorOcupado, "Ocupado", Formatter.formatShortFileSize(ctx, ocupado))
                if (lib > 0L) {
                    FilaAlmacen(colorLiberable, "Por liberar", Formatter.formatShortFileSize(ctx, lib))
                }
                FilaAlmacen(colorLibre, "Disponible", Formatter.formatShortFileSize(ctx, libre))
                FilaAlmacen(Color.Transparent, "Total", Formatter.formatShortFileSize(ctx, total))
            }
            BotonLimpiar()
            PanelLiberar()
            Text("Carpetas del dispositivo", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
            PanelCarpetas()
        }
    }
}

@Composable
private fun FilaAlmacen(color: Color, titulo: String, valor: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(14.dp).background(color, CircleShape))
        Text(titulo, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(start = 12.dp))
        Text(valor, style = MaterialTheme.typography.titleMedium)
    }
}
