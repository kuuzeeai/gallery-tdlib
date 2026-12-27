package com.kuzeai.galeriatelegram

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

/** Estilo de los iconos (0 finos, 1 normales, 2 extrafinos, 3 rectos, 4 redondeados) y sus trazos en lienzo de 24. */
internal object Trazos {
    private var estado by mutableStateOf<Int?>(null)

    private fun prefs() = App.contexto.getSharedPreferences("galeria", Context.MODE_PRIVATE)

    var estilo: Int
        get() = estado ?: prefs().getInt("iconos", 0)
        set(v) {
            estado = v
            prefs().edit().putInt("iconos", v).apply()
        }

    private fun circulo(x: Float, y: Float, r: Float) =
        "M${x - r},${y}a$r,$r 0 1,0 ${2 * r},0a$r,$r 0 1,0 ${-2 * r},0z"

    private val candado = "M7,10h10a2,2 0 0,1 2,2v7a2,2 0 0,1 -2,2H7a2,2 0 0,1 -2,-2v-7a2,2 0 0,1 2,-2z"

    private val rutas: Map<String, String> by lazy {
        mapOf(
            "agregar" to "M12,5v14M5,12h14",
            "ajustes" to circulo(12f, 12f, 3f) + "M10.3,3h3.4l0.5,2.6 1.7,1 2.5,-0.9 1.7,3 -2,1.7v2.2l2,1.7 -1.7,3 -2.5,-0.9 -1.7,1 -0.5,2.6h-3.4l-0.5,-2.6 -1.7,-1 -2.5,0.9 -1.7,-3 2,-1.7v-2.2l-2,-1.7 1.7,-3 2.5,0.9 1.7,-1z",
            "album" to "M7,3h10a2,2 0 0,1 2,2v14a2,2 0 0,1 -2,2H7a2,2 0 0,1 -2,-2V5a2,2 0 0,1 2,-2zM8,3v8l2.5,-1.8L13,11V3",
            "almacen" to "M4,4h16v6H4zM4,14h16v6H4zM7,7h0.01M7,17h0.01",
            "atras" to "M20,12H5M11,6l-6,6 6,6",
            "borrar" to "M4,7h16M9,7V4h6v3M6,7l1,13h10l1,-13M10,11v5M14,11v5",
            "buscar" to circulo(10.5f, 10.5f, 6.5f) + "M15.5,15.5L20,20",
            "candado" to candado + "M8,10V7a4,4 0 0,1 8,0v3M12,14.5v2",
            "candado_abierto" to candado + "M8,10V7a4,4 0 0,1 7.8,-1.2M12,14.5v2",
            "captura" to "M8,2h8a2,2 0 0,1 2,2v16a2,2 0 0,1 -2,2H8a2,2 0 0,1 -2,-2V4a2,2 0 0,1 2,-2zM10.5,19h3",
            "cast" to "M3,8V6a2,2 0 0,1 2,-2h14a2,2 0 0,1 2,2v12a2,2 0 0,1 -2,2h-5M3,12a8,8 0 0,1 8,8M3,16a4,4 0 0,1 4,4M3,20h0.01",
            "cerrar" to "M6,6l12,12M18,6L6,18",
            "check" to "M5,12.5l4.5,4.5L19,7.5",
            "compartir" to circulo(18f, 5f, 2.5f) + circulo(6f, 12f, 2.5f) + circulo(18f, 19f, 2.5f) + "M8.3,10.8l7.4,-4.4M8.3,13.2l7.4,4.4",
            "corazon" to "M12,20C7,16 3,12.6 3,8.8a4.8,4.8 0 0,1 9,-2.3a4.8,4.8 0 0,1 9,2.3c0,3.8 -4,7.2 -9,11.2z",
            "duplicados" to "M10,8h8a2,2 0 0,1 2,2v9a2,2 0 0,1 -2,2h-8a2,2 0 0,1 -2,-2v-9a2,2 0 0,1 2,-2zM4,16V5a2,2 0 0,1 2,-2h9",
            "descargar" to "M12,4v11M7,10.5l5,5 5,-5M5,20h14",
            "editar" to "M4,20v-4L15.5,4.5a2.1,2.1 0 0,1 3,0l1,1a2.1,2.1 0 0,1 0,3L8,20zM13.5,6.5l4,4",
            "enviar" to "M3,4l18,8 -18,8 3,-8zM6,12h8",
            "galeria" to "M9,3h10a2,2 0 0,1 2,2v10a2,2 0 0,1 -2,2H9a2,2 0 0,1 -2,-2V5a2,2 0 0,1 2,-2zM3,7v12a2,2 0 0,0 2,2h12M9,14l3,-3.5 2,2.5 2,-2 3,3",
            "info" to circulo(12f, 12f, 9f) + "M12,11v5M12,8h0.01",
            "inicio" to "M3,11l9,-8 9,8M5,10v10h5v-6h4v6h5V10",
            "mas" to circulo(12f, 5f, 0.6f) + circulo(12f, 12f, 0.6f) + circulo(12f, 19f, 0.6f),
            "nube" to "M7,19a4.5,4.5 0 0,1 -0.5,-9a6,6 0 0,1 11.4,0.8a4.1,4.1 0 0,1 -0.4,8.2zM12,16v-5M9.5,13.5L12,11l2.5,2.5",
            "pausa" to "M8,5v14M16,5v14",
            "play" to "M8,5l11,7 -11,7z",
            "rotar" to "M9,3l12,12 -6,6L3,9zM15,2.5a9,9 0 0,1 6.5,6.5M9,21.5A9,9 0 0,1 2.5,15",
            "silencio" to "M4,9h4l5,-4v14l-5,-4H4zM16,9.5l5,5M21,9.5l-5,5",
            "volumen" to "M4,9h4l5,-4v14l-5,-4H4zM16,9a4,4 0 0,1 0,6M18.5,6.5a7.5,7.5 0 0,1 0,11",
            "recortar" to "M6,2v16h16M2,6h16v16",
            "encuadre" to "M6,2v16h16M2,6h16v16",
            "cortar" to circulo(6f, 6f, 3f) + circulo(6f, 18f, 3f) + "M8.2,8.2L20,20M8.2,15.8L20,4",
            "controles" to "M4,6h9M17,6h3M15,4v4M4,12h3M11,12h9M9,10v4M4,18h10M18,18h2M16,16v4",
            "filtros" to "M12,3l9,6 -9,6 -9,-6zM3,14l9,6 9,-6",
            "dibujar" to "M20,4c-4,2 -8,6 -11,10l2,2c4,-3 8,-7 9,-12zM8,15c-3,0 -2,4 -5,5c3,1.5 8,0.5 7,-3",
            "texto" to "M5,7V5h14v2M12,5v14M9,19h6",
            "deshacer" to "M9,5L4,10l5,5M4,10h10a6,6 0 0,1 6,6v3",
            "rehacer" to "M15,5l5,5 -5,5M20,10H10a6,6 0 0,0 -6,6v3",
            "girar" to "M12,5a7,7 0 1,1 -7,7M12,2l-3,3 3,3",
            "voltear" to "M10,5L3,19h7zM14,5l7,14h-7z"
        )
    }

    /** Formas más redondas, de línea suave; lo que no esté aquí usa la ruta normal. */
    private val suaves: Map<String, String> by lazy {
        mapOf(
            "ajustes" to circulo(12f, 12f, 3f) + "M10,4.2Q12,3 14,4.2L17.800,6.400Q19.800,7.600 19.800,9.800V14.2Q19.800,16.400 17.800,17.600L14,19.800Q12,21 10,19.800L6.200,17.600Q4.200,16.400 4.200,14.2V9.800Q4.200,7.600 6.200,6.400Z",
            "atras" to "M19.5,12H5M11,5.500Q9,8.500 4.500,12Q9,15.500 11,18.500",
            "borrar" to "M4,6.500h16M9,6.500V6a3,3 0 0,1 6,0v0.500M6,6.500l0.8,11.5a3,3 0 0,0 3,2.8h4.4a3,3 0 0,0 3,-2.8L18,6.500",
            "candado" to "M9,10h6a4,4 0 0,1 4,4v3a4,4 0 0,1 -4,4H9a4,4 0 0,1 -4,-4v-3a4,4 0 0,1 4,-4zM8,10.2V7.500a4,4 0 0,1 8,0v2.7M12,14.500v2",
            "almacen" to "M6.500,3.500h11a3,3 0 0,1 3,3v1a3,3 0 0,1 -3,3h-11a3,3 0 0,1 -3,-3v-1a3,3 0 0,1 3,-3zM6.500,13.500h11a3,3 0 0,1 3,3v1a3,3 0 0,1 -3,3h-11a3,3 0 0,1 -3,-3v-1a3,3 0 0,1 3,-3zM7,7h0.01M7,17h0.01",
            "duplicados" to "M12,8h5a3,3 0 0,1 3,3v7a3,3 0 0,1 -3,3h-5a3,3 0 0,1 -3,-3v-7a3,3 0 0,1 3,-3zM5,16.500Q4,16 4,14V6a3,3 0 0,1 3,-3h6q2,0 2.5,1",
            "galeria" to "M11,3h6a4,4 0 0,1 4,4v6a4,4 0 0,1 -4,4h-6a4,4 0 0,1 -4,-4V7a4,4 0 0,1 4,-4zM3,8v8a5,5 0 0,0 5,5h8M7.500,15l3.500,-3.500q1,-1 2,0l1.500,1.500 2,-2q1,-1 2,0l2.500,2.500",
            "cerrar" to "M6.500,6.500l11,11M17.500,6.500l-11,11"
        )
    }

    private val hechos = HashMap<String, ImageVector>()

    /** Vector de trazo para el estilo actual; null si toca el icono normal. */
    fun vector(nombre: String, estilo: Int = this.estilo): ImageVector? {
        if (estilo == 1) return null
        val ruta = (if (estilo == 4) suaves[nombre] else null) ?: rutas[nombre] ?: return null
        return hechos.getOrPut("$nombre-$estilo") {
            val recto = estilo == 3
            ImageVector.Builder(name = nombre, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
                .addPath(
                    pathData = addPathNodes(ruta),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = if (estilo == 2) 1f else if (estilo == 4) 1.7f else 1.5f,
                    strokeLineCap = if (recto) StrokeCap.Square else StrokeCap.Round,
                    strokeLineJoin = if (recto) StrokeJoin.Miter else StrokeJoin.Round
                ).build()
        }
    }
}

/** Como painterResource, pero con el estilo de iconos elegido. */
@Composable
internal fun pintor(id: Int, estilo: Int = Trazos.estilo): Painter {
    val res = LocalContext.current.resources
    val nombre = remember(id) { res.getResourceEntryName(id).removePrefix("ic_") }
    val v = Trazos.vector(nombre, estilo)
    return if (v != null) rememberVectorPainter(v) else painterResource(id)
}

/** Selector del estilo de iconos para Apariencia. */
@Composable
internal fun SelectorEstiloIconos() {
    val c = MaterialTheme.colorScheme
    val nombres = listOf(txt(R.string.s_thin), txt(R.string.s_normal), txt(R.string.s_extra_thin), txt(R.string.s_straight), txt(R.string.s_rounded))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        nombres.forEachIndexed { i, nombre ->
            val activo = Trazos.estilo == i
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (activo) c.primaryContainer else c.surfaceContainerHighest,
                modifier = Modifier.clickable { Trazos.estilo = i }
            ) {
                Column(
                    Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(R.drawable.ic_galeria, R.drawable.ic_ajustes, R.drawable.ic_borrar).forEach {
                            Icon(pintor(it, i), null, Modifier.size(22.dp), tint = if (activo) c.onPrimaryContainer else c.onSurface)
                        }
                    }
                    Text(nombre, style = MaterialTheme.typography.labelMedium, color = if (activo) c.onPrimaryContainer else c.onSurface, maxLines = 1)
                }
            }
        }
    }
}
