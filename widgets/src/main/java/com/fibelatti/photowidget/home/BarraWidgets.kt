package com.fibelatti.photowidget.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** Gallery pone aquí su selector de filtros, con el estilo elegido en Apariencia. */
object SelectorAnfitrion {
    var contenido: (@Composable (nombres: List<String>, elegido: Int, alElegir: (Int) -> Unit) -> Unit)? = null
}

/** Gallery pone aquí su pantalla para elegir fotos. */
object SelectorFotosAnfitrion {
    var pantalla: Class<*>? = null
}

/** Cabecera y fondo que presta Gallery. */
object EstiloAnfitrion {
    var cabecera: (@Composable () -> Unit)? = null
    var fondo: (@Composable () -> Modifier)? = null
}

/** Pestañas de widgets, arriba como en Organizar y Favoritos. */
@Composable
internal fun BarraWidgets(
    currentDestination: HomeNavigationDestination,
    onDestinationClick: (HomeNavigationDestination) -> Unit,
) {
    // "Mis widgets" ya se ve debajo de las formas
    val destinos = HomeNavigationDestination.entries.filter { it != HomeNavigationDestination.MY_WIDGETS }
    val nombres = destinos.map {
        if (it == HomeNavigationDestination.NEW_WIDGET) "Widgets" else stringResource(it.label)
    }
    androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        EstiloAnfitrion.cabecera?.invoke()
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            SelectorAnfitrion.contenido?.invoke(nombres, destinos.indexOf(currentDestination).coerceAtLeast(0)) { onDestinationClick(destinos[it]) }
        }
    }
}
