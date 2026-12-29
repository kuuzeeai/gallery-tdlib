@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.fibelatti.photowidget.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fibelatti.photowidget.R
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio

/** Una fila de formas para crear un widget; debajo van los ya creados. */
@Composable
internal fun NuevoWidget(
    alCrear: (PhotoWidgetAspectRatio) -> Unit,
    alCrearTransparente: () -> Unit,
) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Se ven dos formas y la mitad de la siguiente
        val ancho = (maxWidth - 16.dp - 20.dp) / 2.5f
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PhotoWidgetAspectRatio.entries.forEach { formato ->
                Tarjeta(ancho, stringResource(formato.label), stringResource(formato.description), { alCrear(formato) }) { Forma(formato) }
            }
            Tarjeta(ancho, stringResource(R.string.gallery_transparente), "", alCrearTransparente) {
                Box(Modifier.size(52.dp).border(2.dp, MaterialTheme.colorScheme.outlineVariant, CircleShapeForma))
            }
        }
    }
}

private val CircleShapeForma = androidx.compose.foundation.shape.CircleShape

@Composable
private fun Tarjeta(ancho: androidx.compose.ui.unit.Dp, nombre: String, medida: String, alTocar: () -> Unit, forma: @Composable () -> Unit) {
    Surface(
        onClick = alTocar,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.width(ancho).height(206.dp).then(EstiloAnfitrion.toque),
    ) {
        androidx.compose.foundation.layout.Column(
            Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.height(116.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.graphicsLayer { scaleX = 1.6f; scaleY = 1.6f }) { forma() }
            }
            androidx.compose.material3.Text(
                nombre,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                modifier = Modifier.padding(top = 6.dp),
            )
            androidx.compose.material3.Text(
                medida,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun Forma(formato: PhotoWidgetAspectRatio) {
    val c = MaterialTheme.colorScheme
    val esquina = RoundedCornerShape(10.dp)
    when (formato) {
        PhotoWidgetAspectRatio.SQUARE ->
            Box(Modifier.size(56.dp).background(c.primary, MaterialShapes.Cookie9Sided.toShape()))
        PhotoWidgetAspectRatio.ROUNDED_SQUARE ->
            Box(Modifier.size(52.dp).background(c.primary, RoundedCornerShape(18.dp)))
        PhotoWidgetAspectRatio.TALL ->
            Box(Modifier.size(width = 42.dp, height = 66.dp).background(c.primary, esquina))
        PhotoWidgetAspectRatio.WIDE ->
            Box(Modifier.size(width = 64.dp, height = 40.dp).background(c.primary, esquina))
        PhotoWidgetAspectRatio.ORIGINAL ->
            Box(Modifier.size(56.dp).background(c.primary, MaterialShapes.Sunny.toShape()))
        PhotoWidgetAspectRatio.FILL_WIDGET ->
            Box(Modifier.size(width = 56.dp, height = 66.dp).background(c.primary, esquina))
        else ->
            Box(Modifier.size(52.dp).border(3.dp, c.primary, esquina))
    }
}
