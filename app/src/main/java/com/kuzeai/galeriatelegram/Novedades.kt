package com.kuzeai.galeriatelegram

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val VERSION_NOVEDADES = "3.5.0"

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
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text("Novedades de la $VERSION_NOVEDADES") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf(
                    "Transmitir a la TV" to "Abre un video, toca los tres puntos y elige Transmitir a TV. El teléfono y la TV deben estar en la misma Wi-Fi. Solo se ha probado en Google TV; en otras TV (Samsung, LG…) puede fallar. Si te pasa, repórtalo.",
                    "Videos de más de 2 GB" to "Ahora puedes subirlos, verlos, guardarlos y compartirlos. La app los divide y los une por ti.",
                    "Subir archivos manualmente" to "En Copia de seguridad, toca Elegir archivos para subir solo lo que quieras.",
                    "Reportar error" to "¿Algo falla? En Ajustes, toca Reportar error. Necesitas una cuenta de GitHub y el reporte es público."
                ).forEach { (titulo, detalle) ->
                    Column {
                        Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(detalle, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { Button(onClick = cerrar) { Text("Entendido") } }
    )
}
