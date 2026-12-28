@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp

/** Sección Favoritos: todo lo marcado con corazón. */
@Composable
fun PantallaFavoritos(
    modifier: Modifier = Modifier,
    elementos: List<ItemGaleria>?,
    alCargar: (List<ItemGaleria>) -> Unit,
    favoritos: Set<Long>,
    alFavorito: (ItemGaleria) -> Unit,
    albumes: Map<String, Set<Long>>,
    guardarAlbumes: (Map<String, Set<Long>>) -> Unit,
    alVolver: () -> Unit
) {
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val estado = rememberLazyGridState()
    var abierto by remember { mutableStateOf<ItemGaleria?>(null) }
    var navegables by remember { mutableStateOf<List<ItemGaleria>>(emptyList()) }
    val lista = remember(elementos, favoritos) {
        elementos?.filter { it.id in favoritos } ?: emptyList()
    }

    var filtro by remember { mutableStateOf(0) }
    var presentacion by remember { mutableStateOf(false) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val visibles = remember(lista, filtro) {
        lista.filter { filtro == 0 || (filtro == 2) == it.esVideo }
    }
    val fotos = visibles.filter { !it.esVideo }

    Column(modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection)) {
        BarraPantalla(
            titulo = txt(R.string.s_favorites),
            subtitulo = textoCantidad(lista.size),
            alVolver = alVolver,
            scroll = scroll
        ) {
            if (fotos.size > 1) IconButton(onClick = {
                navegables = fotos
                presentacion = true
                abierto = fotos.first()
            }) { Icon(pintor(R.drawable.ic_play), contentDescription = null) }
        }
        // Deslizar a un lado u otro cambia entre Todo, Fotos y Videos
        Box(Modifier.fillMaxSize().pointerInput(Unit) {
            var total = 0f
            val umbral = 80.dp.toPx()
            detectHorizontalDragGestures(
                onDragStart = { total = 0f },
                onDragCancel = { total = 0f },
                onDragEnd = {
                    if (total < -umbral) filtro = minOf(2, filtro + 1)
                    else if (total > umbral) filtro = maxOf(0, filtro - 1)
                    total = 0f
                }
            ) { _, dx -> total += dx }
        }) {
            if (lista.isEmpty()) {
                EstadoVacio(
                    R.drawable.ic_corazon,
                    txt(R.string.s_no_favorites_yet),
                    txt(R.string.s_open_a_photo_or_video_and_ta),
                    Modifier.align(Alignment.Center)
                )
            } else {
                CuadriculaSeleccionable(
                    lista = visibles,
                    estado = estado,
                    conCarrusel = lista.size >= 3,
                    listaCarrusel = lista,
                    cabecera = {
                        FiltroTipo(Apariencia.estiloFiltro(ctx), filtro, null) { filtro = it }
                    },
                    mosaico = true,
                    favoritos = favoritos,
                    elementos = elementos,
                    alCargar = alCargar,
                    albumes = albumes,
                    guardarAlbumes = guardarAlbumes
                ) { navegables = if (it in visibles) visibles else lista; abierto = it }
            }
        }
    }

    abierto?.let { item ->
        Visor(
            presentacion = presentacion,
            item = item,
            lista = navegables,
            alBorrado = { borrado ->
                val i = navegables.indexOfFirst { it.id == borrado.id }
                val resto = navegables.filter { it.id != borrado.id }
                alCargar((elementos ?: emptyList()).filter { it.id != borrado.id })
                navegables = resto
                abierto = resto.getOrNull(minOf(i, resto.lastIndex))
            },
            favoritos = favoritos,
            alFavorito = alFavorito,
            carpetas = albumes,
            alAlternar = { n, x ->
                val dentro = albumes[n] ?: emptySet()
                guardarAlbumes(albumes + (n to (if (x.id in dentro) dentro - x.id else dentro + x.id)))
            },
            alNueva = { n, x ->
                guardarAlbumes(albumes + (n to ((albumes[n] ?: emptySet()) + x.id)))
            }
        ) { abierto = null; presentacion = false }
    }
}
