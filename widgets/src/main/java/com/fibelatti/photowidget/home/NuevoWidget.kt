@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.fibelatti.photowidget.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fibelatti.photowidget.R
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio

/** Elegir el formato del widget nuevo, con tarjetas al estilo de Gallery. */
@Composable
internal fun NuevoWidget(
    alCrear: (PhotoWidgetAspectRatio) -> Unit,
    alCrearTransparente: () -> Unit,
    alAyuda: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PhotoWidgetAspectRatio.entries.chunked(2).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                fila.forEach { formato -> Formato(formato, Modifier.weight(1f)) { alCrear(formato) } }
                if (fila.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        TextButton(onClick = alCrearTransparente) {
            Text(stringResource(R.string.photo_widget_home_create_transparent))
        }
        TextButton(onClick = alAyuda) {
            Text(stringResource(R.string.photo_widget_home_help))
        }
    }
}

@Composable
private fun Formato(formato: PhotoWidgetAspectRatio, modifier: Modifier, alTocar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(onClick = alTocar, shape = RoundedCornerShape(32.dp), color = c.surfaceContainerHigh, modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(96.dp), contentAlignment = Alignment.Center) {
                val esquina = RoundedCornerShape(14.dp)
                when (formato) {
                    PhotoWidgetAspectRatio.SQUARE ->
                        Box(Modifier.size(88.dp).background(c.primary, MaterialShapes.Cookie9Sided.toShape()))
                    PhotoWidgetAspectRatio.ROUNDED_SQUARE ->
                        Box(Modifier.size(88.dp).background(c.primary, RoundedCornerShape(28.dp)))
                    PhotoWidgetAspectRatio.TALL ->
                        Box(Modifier.height(96.dp).aspectRatio(0.65f).background(c.primary, esquina))
                    PhotoWidgetAspectRatio.WIDE ->
                        Box(Modifier.width(112.dp).aspectRatio(1.6f).background(c.primary, esquina))
                    PhotoWidgetAspectRatio.ORIGINAL ->
                        Box(Modifier.size(88.dp).background(c.secondaryContainer, MaterialShapes.Sunny.toShape()))
                    PhotoWidgetAspectRatio.FILL_WIDGET ->
                        Box(Modifier.size(88.dp).background(c.primaryContainer, esquina))
                    else ->
                        Box(Modifier.size(88.dp).border(3.dp, c.primary, esquina))
                }
            }
            Text(
                stringResource(formato.label),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp),
            )
            Text(
                stringResource(formato.description),
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
                textAlign = TextAlign.Center,
                minLines = 3,
            )
        }
    }
}
