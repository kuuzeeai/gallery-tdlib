@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.kuzeai.galeriatelegram

import androidx.activity.ComponentActivity
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/** Cabecera de widgets: igual que Favoritos y Organizar. */
@Composable
internal fun CabeceraWidgets() {
    val actividad = LocalContext.current as? ComponentActivity
    BarraPantalla(
        titulo = txt(R.string.s_widgets),
        alVolver = { actividad?.onBackPressedDispatcher?.onBackPressed() },
        scroll = TopAppBarDefaults.pinnedScrollBehavior(),
    )
}
