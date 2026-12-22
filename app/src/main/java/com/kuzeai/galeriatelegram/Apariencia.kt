package com.kuzeai.galeriatelegram

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Una paleta de colores suaves; el tono (0-360) genera todos los colores. tono < 0 = colores del sistema. */
internal class Paleta(val nombre: String, val tono: Float) {
    /** Paleta "Blanca": todo en blanco suave (tono -2), como Nexus. */
    val blanca get() = tono == -2f
}

internal val PALETAS = listOf(
    Paleta(txt(R.string.s_system), -1f),
    Paleta("Orion", 255f),
    Paleta(txt(R.string.s_ocean), 205f),
    Paleta(txt(R.string.s_forest), 140f),
    Paleta(txt(R.string.s_sunset), 20f),
    Paleta(txt(R.string.s_pink), 335f),
    Paleta(txt(R.string.s_lavender), 282f),
    Paleta(txt(R.string.s_mint), 168f),
    Paleta(txt(R.string.s_palette_white), -2f)
)

/** Tema (0 sistema, 1 claro, 2 oscuro, 3 negro puro) y paleta elegidos, guardados en el teléfono. */
internal object Apariencia {
    var seleccionando by mutableIntStateOf(0)
    private var estadoModo: MutableState<Int>? = null
    private var estadoPaleta: MutableState<Int>? = null

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)

    private fun modoEstado(ctx: Context): MutableState<Int> = estadoModo ?: run {
        val p = prefs(ctx)
        // Quien ya tenía "negro puro" activado conserva ese aspecto
        val inicial = if (p.contains("tema_modo")) p.getInt("tema_modo", 0)
        else if (p.getBoolean("negro_puro", false)) 3 else 0
        mutableStateOf(inicial).also { estadoModo = it }
    }

    private fun paletaEstado(ctx: Context): MutableState<Int> = estadoPaleta
        ?: mutableStateOf(prefs(ctx).getInt("paleta", 0).coerceIn(0, PALETAS.size - 1)).also { estadoPaleta = it }

    fun modo(ctx: Context): Int = modoEstado(ctx).value
    fun fijarModo(ctx: Context, valor: Int) {
        modoEstado(ctx).value = valor
        prefs(ctx).edit().putInt("tema_modo", valor).apply()
    }

    fun paleta(ctx: Context): Int = paletaEstado(ctx).value
    fun fijarPaleta(ctx: Context, valor: Int) {
        paletaEstado(ctx).value = valor
        prefs(ctx).edit().putInt("paleta", valor).apply()
    }

    fun negro(ctx: Context): Boolean = modo(ctx) == 3
}

internal val BLANCO = Color(0xFFEDF0F6)

/** Paleta Blanca: fondo, tarjetas y burbujas del mismo blanco suave; los colores quedan solo en iconos y textos. */
internal fun ColorScheme.blanco() = copy(
    background = BLANCO, surface = BLANCO, surfaceBright = BLANCO, surfaceDim = BLANCO,
    surfaceContainerLowest = BLANCO, surfaceContainerLow = BLANCO, surfaceContainer = BLANCO,
    surfaceContainerHigh = BLANCO, surfaceContainerHighest = BLANCO,
    primaryContainer = BLANCO, secondaryContainer = BLANCO, tertiaryContainer = BLANCO, errorContainer = BLANCO,
    outline = Color(0xFFB4BCCD), outlineVariant = Color(0xFFD5DAE5)
)

/** Tema Neumo: todas las superficies del mismo color del fondo (con tu paleta) para que el relieve haga la forma. */
internal fun ColorScheme.uniforme() = copy(
    surfaceBright = surface, surfaceDim = surface, surfaceContainerLowest = surface, surfaceContainerLow = surface,
    surfaceContainer = surface, surfaceContainerHigh = surface, surfaceContainerHighest = surface
)

internal fun ColorScheme.negroPuro() = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF101010),
    surfaceContainerHigh = Color(0xFF181818),
    surfaceContainerHighest = Color(0xFF222222)
)

private fun hsl(h: Float, s: Float, l: Float): Color = Color.hsl(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))

/** Colores suaves a partir de un tono: pensados para combinar con las miniaturas sin llamar la atención. */
internal fun esquemaPaleta(h: Float, oscuro: Boolean): ColorScheme =
    if (!oscuro) lightColorScheme(
        primary = hsl(h, .40f, .42f), onPrimary = hsl(h, .2f, .98f),
        primaryContainer = hsl(h, .75f, .90f), onPrimaryContainer = hsl(h, .55f, .16f),
        inversePrimary = hsl(h, .8f, .8f),
        secondary = hsl(h + 15, .22f, .42f), onSecondary = Color.White,
        secondaryContainer = hsl(h + 15, .38f, .89f), onSecondaryContainer = hsl(h + 15, .3f, .15f),
        tertiary = hsl(h + 70, .28f, .40f), onTertiary = Color.White,
        tertiaryContainer = hsl(h + 70, .55f, .88f), onTertiaryContainer = hsl(h + 70, .4f, .14f),
        background = hsl(h, .35f, .975f), onBackground = hsl(h, .2f, .1f),
        surface = hsl(h, .35f, .975f), onSurface = hsl(h, .2f, .1f),
        surfaceVariant = hsl(h, .25f, .90f), onSurfaceVariant = hsl(h, .12f, .30f),
        surfaceTint = hsl(h, .40f, .42f),
        outline = hsl(h, .08f, .46f), outlineVariant = hsl(h, .15f, .80f),
        surfaceBright = hsl(h, .35f, .975f), surfaceDim = hsl(h, .2f, .86f),
        surfaceContainerLowest = Color.White, surfaceContainerLow = hsl(h, .4f, .965f),
        surfaceContainer = hsl(h, .3f, .94f), surfaceContainerHigh = hsl(h, .25f, .92f),
        surfaceContainerHighest = hsl(h, .22f, .90f)
    ) else darkColorScheme(
        primary = hsl(h, .85f, .80f), onPrimary = hsl(h, .5f, .20f),
        primaryContainer = hsl(h, .35f, .30f), onPrimaryContainer = hsl(h, .9f, .90f),
        inversePrimary = hsl(h, .4f, .42f),
        secondary = hsl(h + 15, .35f, .78f), onSecondary = hsl(h + 15, .3f, .20f),
        secondaryContainer = hsl(h + 15, .2f, .28f), onSecondaryContainer = hsl(h + 15, .4f, .90f),
        tertiary = hsl(h + 70, .4f, .78f), onTertiary = hsl(h + 70, .4f, .18f),
        tertiaryContainer = hsl(h + 70, .25f, .28f), onTertiaryContainer = hsl(h + 70, .5f, .90f),
        background = hsl(h, .25f, .08f), onBackground = hsl(h, .2f, .90f),
        surface = hsl(h, .25f, .08f), onSurface = hsl(h, .2f, .90f),
        surfaceVariant = hsl(h, .12f, .25f), onSurfaceVariant = hsl(h, .15f, .78f),
        surfaceTint = hsl(h, .85f, .80f),
        outline = hsl(h, .08f, .58f), outlineVariant = hsl(h, .1f, .30f),
        surfaceBright = hsl(h, .15f, .22f), surfaceDim = hsl(h, .25f, .08f),
        surfaceContainerLowest = hsl(h, .25f, .06f), surfaceContainerLow = hsl(h, .22f, .10f),
        surfaceContainer = hsl(h, .2f, .12f), surfaceContainerHigh = hsl(h, .18f, .16f),
        surfaceContainerHighest = hsl(h, .16f, .20f)
    )
