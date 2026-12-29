@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.kuzeai.galeriatelegram

import android.app.Activity
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/** Cabecera de widgets: igual que Favoritos y Organizar. */
@Composable
internal fun CabeceraWidgets() {
    val actividad = LocalContext.current as? Activity
    BarraPantalla(
        titulo = txt(R.string.s_widgets),
        alVolver = { actividad?.finish() },
        scroll = TopAppBarDefaults.pinnedScrollBehavior(),
    )
}
