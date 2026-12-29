@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Cabecera de la pantalla de widgets, como las de Ajustes. */
@Composable
internal fun CabeceraWidgets() {
    val actividad = LocalContext.current as? Activity
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
        BotonAtras({ actividad?.finish() })
        Row(Modifier.padding(top = 12.dp, start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).background(c.primary, MaterialShapes.Cookie9Sided.toShape()), contentAlignment = Alignment.Center) {
                Icon(pintor(R.drawable.ic_galeria), null, Modifier.size(28.dp), tint = c.onPrimary)
            }
            Column(Modifier.padding(start = 16.dp)) {
                Text(txt(R.string.s_widgets), style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
                Text(txt(R.string.s_widgets_resumen), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
        }
    }
}
