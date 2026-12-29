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

    /** Entrada y salida iguales a las pantallas de Gallery. */
    var marco: (@Composable (visible: Boolean, contenido: @Composable () -> Unit) -> Unit)? = null

    /** Recuerda dónde se tocó, para que la pantalla que se abra crezca desde ahí. */
    var toque: Modifier = Modifier
}

/** Cabecera de widgets. */
@Composable
internal fun BarraWidgets() {
    androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        EstiloAnfitrion.cabecera?.invoke()
    }
}
