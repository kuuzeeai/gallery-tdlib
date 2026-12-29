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
internal class Paleta(val nombre: String, val tono: Float)

/** Paleta sin tono: blanco y gris. */
private const val TONO_PERLA = 1000f

private fun esquemaPerla(oscuro: Boolean): ColorScheme {
    fun gris(claro: Long, noche: Long) = Color(if (oscuro) noche else claro)
    val base = if (oscuro) darkColorScheme() else lightColorScheme()
    val fondo = gris(0xFFEFEFED, 0xFF141414)
    val tinta = gris(0xFF1C1C1C, 0xFFE8E8E6)
    val suave = gris(0xFF5F5F5D, 0xFFB4B4B2)
    val azul = gris(0xFFDCEAF9, 0xFF1E3A57)
    val azulTinta = gris(0xFF185FA5, 0xFFB5D4F4)
    val medio = gris(0xFFE4E4E2, 0xFF2C2C2C)
    return base.copy(
        primary = tinta, onPrimary = gris(0xFFFFFFFF, 0xFF1C1C1C),
        primaryContainer = azul, onPrimaryContainer = azulTinta,
        inversePrimary = gris(0xFFD0D0CE, 0xFF4A4A48),
        secondary = suave, onSecondary = gris(0xFFFFFFFF, 0xFF1C1C1C),
        secondaryContainer = medio, onSecondaryContainer = tinta,
        tertiary = azulTinta, onTertiary = gris(0xFFFFFFFF, 0xFF10283F),
        tertiaryContainer = azul, onTertiaryContainer = azulTinta,
        background = fondo, onBackground = tinta,
        surface = fondo, onSurface = tinta,
        surfaceVariant = medio, onSurfaceVariant = suave,
        surfaceTint = suave,
        outline = gris(0xFF80807E, 0xFF8A8A88), outlineVariant = gris(0xFFCFCFCD, 0xFF444442),
        surfaceBright = gris(0xFFFFFFFF, 0xFF333333), surfaceDim = gris(0xFFDADAD8, 0xFF141414),
        surfaceContainerLowest = gris(0xFFFFFFFF, 0xFF0E0E0E), surfaceContainerLow = gris(0xFFF7F7F5, 0xFF1A1A1A),
        surfaceContainer = gris(0xFFF9F9F7, 0xFF1E1E1E), surfaceContainerHigh = gris(0xFFFCFCFB, 0xFF242424),
        surfaceContainerHighest = medio
    )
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
    Paleta("Perla", TONO_PERLA)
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

    private var estadoFiltro: MutableState<Int>? = null
    private fun filtroEstado(ctx: Context): MutableState<Int> = estadoFiltro
        ?: mutableStateOf(prefs(ctx).getInt("estilo_filtro", 3)).also { estadoFiltro = it }

    fun estiloFiltro(ctx: Context): Int = filtroEstado(ctx).value
    fun fijarEstiloFiltro(ctx: Context, valor: Int) {
        filtroEstado(ctx).value = valor
        prefs(ctx).edit().putInt("estilo_filtro", valor).apply()
    }

    private var estadoColumnas: MutableState<Int>? = null
    private fun columnasEstado(ctx: Context): MutableState<Int> = estadoColumnas
        ?: mutableStateOf(prefs(ctx).getInt("columnas", 4)).also { estadoColumnas = it }

    fun columnas(ctx: Context): Int = columnasEstado(ctx).value
    fun fijarColumnas(ctx: Context, valor: Int) {
        columnasEstado(ctx).value = valor
        prefs(ctx).edit().putInt("columnas", valor).apply()
    }
}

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
    if (h == TONO_PERLA) esquemaPerla(oscuro)
    else if (!oscuro) lightColorScheme(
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
