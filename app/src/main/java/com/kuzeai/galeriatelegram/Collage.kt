package com.kuzeai.galeriatelegram

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** Cambia en cada arranque: el collage es distinto cada vez, pero no salta mientras usas la app. */
private val semilla = Random.nextInt()

/** Portada de un álbum como collage aleatorio (o la portada elegida), con el nombre encima. */
@Composable
internal fun CollageAlbum(nombre: String, fotos: List<ItemGaleria>, portada: ItemGaleria?) {
    val hueco = Arrangement.spacedBy(2.dp)
    val columnas = remember(nombre, fotos) {
        val azar = Random(semilla + nombre.hashCode())
        val elegidas = fotos.shuffled(azar).take(5)
        val partes = when {
            elegidas.size <= 1 -> listOf(elegidas)
            elegidas.size <= 3 -> listOf(elegidas.take(1), elegidas.drop(1))
            else -> listOf(elegidas.take(2), elegidas.drop(2))
        }.shuffled(azar)
        // Cada columna y cada trozo toman un tamaño distinto al azar
        partes.map { col -> (0.8f + azar.nextFloat() * 0.6f) to col.map { it to (0.7f + azar.nextFloat() * 0.8f) } }
    }
    Box(Modifier.fillMaxSize()) {
        if (portada != null) {
            Miniatura(portada, 480, true, Modifier.fillMaxSize())
        } else if (fotos.isNotEmpty()) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = hueco) {
                for ((ancho, col) in columnas) {
                    Column(Modifier.weight(ancho).fillMaxHeight(), verticalArrangement = hueco) {
                        for ((foto, alto) in col) {
                            Miniatura(foto, 256, true, Modifier.weight(alto).fillMaxWidth())
                        }
                    }
                }
            }
        }
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))
                .padding(start = 14.dp, end = 14.dp, top = 20.dp, bottom = 10.dp)
        ) {
            Text(nombre, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(textoCantidad(fotos.size), style = MaterialTheme.typography.bodySmall, color = Color.White, maxLines = 1)
        }
    }
}
