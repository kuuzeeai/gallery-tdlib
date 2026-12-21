package com.kuzeai.galeriatelegram

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

private const val VERSION_NOVEDADES = "4.0.0"

private class Novedad(val icono: String, val titulo: String, val detalle: String)

private val NOVEDADES = listOf(
    Novedad(
        "🗂️", "Mira otros canales de tu Telegram",
        "Agrega otros canales de tu cuenta desde las burbujas de arriba del inicio y mira sus fotos y videos, " +
            "aunque estén enviados como archivo. Son solo para ver: cada canal tiene sus propios favoritos y carpetas."
    ),
    Novedad(
        "⚡", "Fotos y videos más rápidos",
        "Ahora los videos y las fotos de la galería abren más rápido, sin esperar al entrar."
    ),
    Novedad(
        "🛠️", "Menos errores",
        "Corregimos varios fallos y mejoramos la estabilidad de la app."
    )
)

/** Se muestra una sola vez, la primera vez que se abre esta versión. */
@Composable
internal fun PantallaNovedades() {
    val prefs = LocalContext.current.getSharedPreferences("novedades", Context.MODE_PRIVATE)
    var ver by remember { mutableStateOf(prefs.getString("vista", null) != VERSION_NOVEDADES) }
    if (!ver) return
    val cerrar = {
        prefs.edit().putString("vista", VERSION_NOVEDADES).apply()
        ver = false
    }
    Dialog(onDismissRequest = cerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.surface)
                            )
                        )
                        .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 12.dp)
                ) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                            Text(
                                "NUEVA VERSIÓN",
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            VERSION_NOVEDADES,
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            "Esto es lo nuevo",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NOVEDADES.forEachIndexed { i, n -> Aparece(150 + i * 140) { FilaNovedad(n) } }
                }
                Button(
                    onClick = cerrar,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp)
                        .height(52.dp)
                ) { Text("¡Vamos!", style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

@Composable
private fun Aparece(retrasoMs: Int, contenido: @Composable () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(retrasoMs.toLong()); visible = true }
    AnimatedVisibility(
        visible,
        enter = fadeIn(tween(380)) + slideInVertically(tween(380)) { it / 3 }
    ) { contenido() }
}

@Composable
private fun FilaNovedad(n: Novedad) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier.size(46.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) { Text(n.icono, fontSize = 22.sp) }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(n.titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(n.detalle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
