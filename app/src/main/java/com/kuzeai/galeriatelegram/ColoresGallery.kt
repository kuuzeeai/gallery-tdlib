package com.kuzeai.galeriatelegram

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private fun esOscuro(modo: Int, sistema: Boolean) = when (modo) { 1 -> false; 2, 3 -> true; else -> sistema }

/** Colores elegidos en Apariencia; los usan Gallery y las pantallas de widgets. */
@Composable
fun coloresGallery(): ColorScheme {
    val context = LocalContext.current
    val modo = Apariencia.modo(context)
    val paleta = Apariencia.paleta(context)
    val oscuro = esOscuro(modo, isSystemInDarkTheme())
    val colores = if (paleta > 0) {
        esquemaPaleta(PALETAS[paleta].tono, oscuro)
    } else if (Build.VERSION.SDK_INT >= 31) {
        if (oscuro) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (oscuro) darkColorScheme() else lightColorScheme()
    }
    return if (modo == 3) colores.negroPuro() else colores
}

/** Igual, ajustando además los iconos de las barras del sistema (pantallas de widgets). */
@Composable
fun coloresWidgets(): ColorScheme {
    val view = LocalView.current
    val oscuro = esOscuro(Apariencia.modo(LocalContext.current), isSystemInDarkTheme())
    SideEffect {
        val ventana = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(ventana, view).apply {
            isAppearanceLightStatusBars = !oscuro
            isAppearanceLightNavigationBars = !oscuro
        }
    }
    return coloresGallery()
}
