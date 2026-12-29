package com.fibelatti.photowidget.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** Barra flotante con el mismo estilo que la de Gallery. */
@Composable
internal fun BarraWidgets(
    currentDestination: HomeNavigationDestination,
    onDestinationClick: (HomeNavigationDestination) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        Surface(shape = CircleShape, color = c.surfaceContainerHigh, shadowElevation = 6.dp) {
            Row(Modifier.padding(7.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                HomeNavigationDestination.entries.forEach { destino ->
                    val elegido = destino == currentDestination
                    val fondo by animateColorAsState(if (elegido) c.primary else Color.Transparent, label = "fondo")
                    Surface(
                        onClick = { onDestinationClick(destino) },
                        shape = CircleShape,
                        color = fondo,
                        contentColor = if (elegido) c.onPrimary else c.onSurfaceVariant,
                    ) {
                        Row(
                            Modifier.height(44.dp).padding(horizontal = 15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = rememberVectorPainter(if (elegido) destino.iconSelected else destino.icon),
                                contentDescription = stringResource(destino.label),
                                modifier = Modifier.size(21.dp),
                            )
                            AnimatedVisibility(
                                visible = elegido,
                                enter = expandHorizontally() + fadeIn(),
                                exit = shrinkHorizontally() + fadeOut(),
                            ) {
                                Text(
                                    text = stringResource(destino.label),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    modifier = Modifier.padding(start = 7.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
