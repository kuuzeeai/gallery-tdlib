@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import com.kyant.backdrop.backdrops.layerBackdrop
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

internal fun textoCantidad(n: Int) = if (n == 1) txt(R.string.s_1_item) else txt(R.string.s_0_items, n)

/** Sección Álbumes: lista de álbumes con portada de 4 miniaturas y, al entrar, su contenido. */
@Composable
fun Albumes(
    modifier: Modifier = Modifier,
    activa: Boolean,
    elementos: List<ItemGaleria>?,
    alCargar: (List<ItemGaleria>) -> Unit,
    favoritos: Set<Long>,
    alFavorito: (ItemGaleria) -> Unit,
    albumes: Map<String, Set<Long>>,
    guardarAlbumes: (Map<String, Set<Long>>) -> Unit,
    alCapturas: () -> Unit = {},
    ordenBurbujas: List<String> = OrdenBurbujas.porDefecto,
    alOrdenarBurbujas: (List<String>) -> Unit = {},
    portadas: Map<String, Long> = emptyMap(),
    alPortada: (String, Long) -> Unit = { _, _ -> },
    alFavoritos: () -> Unit = {},
    alPrivada: () -> Unit = {},
    alPapelera: () -> Unit = {},
    alAlmacen: () -> Unit = {},
    alAjustes: () -> Unit = {},
    alAgregar: (String) -> Unit = {}
) {
    var albumAbierto by rememberSaveable { mutableStateOf<String?>(null) }
    val actual = albumAbierto?.takeIf { it in albumes }
    var ultimo by remember { mutableStateOf(actual ?: "") }
    BackHandler(enabled = activa && actual != null) { albumAbierto = null }

    if (actual != null) ultimo = actual
    Box(Modifier.fillMaxSize()) {
        ListaAlbumes(
            modifier = modifier,
            elementos = elementos,
            albumes = albumes,
            alFavoritos = alFavoritos,
            alCapturas = alCapturas,
            ordenBurbujas = ordenBurbujas,
            alOrdenarBurbujas = alOrdenarBurbujas,
            portadas = portadas,
            alPrivada = alPrivada,
            alPapelera = alPapelera,
            alAlmacen = alAlmacen,
            alAjustes = alAjustes,
            alAbrir = { albumAbierto = it },
            alCrear = { n ->
                if (n.isNotBlank() && n !in albumes) guardarAlbumes(albumes + (n to emptySet<Long>()))
            }
        )
        Crece(actual != null) {
        Box(Modifier.fillMaxSize().fondoVivo().pointerInput(Unit) {}) {
        DetalleAlbum(
            modifier = modifier,
            nombre = ultimo,
            elementos = elementos,
            alCargar = alCargar,
            favoritos = favoritos,
            alFavorito = alFavorito,
            albumes = albumes,
            guardarAlbumes = guardarAlbumes,
            atras = { albumAbierto = null },
            alAgregar = { alAgregar(ultimo) },
            alPortada = { id -> alPortada(ultimo, id) },
            alRenombrar = { n ->
                if (n.isNotBlank() && (n == ultimo || n !in albumes)) {
                    val nuevo = LinkedHashMap<String, Set<Long>>()
                    for ((k, v) in albumes) nuevo[if (k == ultimo) n else k] = v
                    guardarAlbumes(nuevo)
                    portadas[ultimo]?.let { alPortada(n, it) }
                    if (n != ultimo) alPortada(ultimo, -1L)
                    albumAbierto = n
                }
            },
            alEliminar = {
                guardarAlbumes(albumes - ultimo)
                alPortada(ultimo, -1L)
                albumAbierto = null
            }
        )
        }
        }
    }
}

@Composable
private fun ListaAlbumes(
    modifier: Modifier,
    elementos: List<ItemGaleria>?,
    albumes: Map<String, Set<Long>>,
    alAbrir: (String) -> Unit,
    alCrear: (String) -> Unit,
    portadas: Map<String, Long> = emptyMap(),
    ordenBurbujas: List<String> = OrdenBurbujas.porDefecto,
    alOrdenarBurbujas: (List<String>) -> Unit = {},
    alCapturas: () -> Unit = {},
    alFavoritos: () -> Unit = {},
    alPrivada: () -> Unit = {},
    alPapelera: () -> Unit = {},
    alAlmacen: () -> Unit = {},
    alAjustes: () -> Unit = {}
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var creando by remember { mutableStateOf(false) }
    var nombre by remember { mutableStateOf("") }
    val nombres = albumes.keys.toList()

    ConFondoCristal(modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection)) {
        LargeFlexibleTopAppBar(
            colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                scrolledContainerColor = androidx.compose.ui.graphics.Color.Transparent
            ),
            title = { Text(txt(R.string.s_albums), style = MaterialTheme.typography.headlineLargeEmphasized) },
            subtitle = { Text(if (nombres.size == 1) txt(R.string.s_1_album) else txt(R.string.s_0_albums, nombres.size)) },
            scrollBehavior = scroll
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 140.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(nombres, key = { it }) { n ->
                val fotos = remember(elementos, albumes[n]) {
                    val ids = albumes[n] ?: emptySet()
                    elementos?.filter { it.id in ids } ?: emptyList()
                }
                TarjetaAlbum(n, fotos, fotos.firstOrNull { it.id == portadas[n] }) { alAbrir(n) }
            }
            item(key = "crear-album") {
                TarjetaCrear { nombre = ""; creando = true }
            }
            item(key = "colecciones", span = { GridItemSpan(maxLineSpan) }) {
                BurbujasColeccion(
                    orden = ordenBurbujas,
                    burbujas = mapOf(
                        "favoritos" to DatosBurbuja(R.drawable.ic_corazon_lleno, txt(R.string.s_favorites), alFavoritos),
                        "capturas" to DatosBurbuja(R.drawable.ic_captura, txt(R.string.s_screenshots), alCapturas),
                        "privada" to DatosBurbuja(R.drawable.ic_candado, txt(R.string.s_private), alPrivada),
                        "papelera" to DatosBurbuja(R.drawable.ic_borrar, txt(R.string.s_trash), alPapelera),
                        "almacen" to DatosBurbuja(R.drawable.ic_almacen, txt(R.string.s_storage), alAlmacen),
                        "ajustes" to DatosBurbuja(R.drawable.ic_ajustes, txt(R.string.s_settings), alAjustes)
                    ),
                    alOrdenar = alOrdenarBurbujas,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
    }
    if (creando) {
        DialogoApp(
            onDismissRequest = { creando = false },
            title = { Text(txt(R.string.s_create_album)) },
            text = {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    singleLine = true,
                    label = { Text(txt(R.string.s_album_name)) }
                )
            },
            confirmButton = {
                TextButton(
                    enabled = nombre.isNotBlank(),
                    onClick = { alCrear(nombre.trim()); creando = false }
                ) { Text(txt(R.string.s_create)) }
            },
            dismissButton = { TextButton(onClick = { creando = false }) { Text(txt(R.string.s_cancel)) } }
        )
    }
}

@Composable
private fun TarjetaAlbum(
    nombre: String,
    fotos: List<ItemGaleria>,
    portada: ItemGaleria?,
    alTocar: () -> Unit
) {
    val cristal = Apariencia.cristal(androidx.compose.ui.platform.LocalContext.current)
    val fondoPortada = com.kyant.backdrop.backdrops.rememberLayerBackdrop()
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f)
                .registraToque()
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(onClick = alTocar)
        ) {
            Box(Modifier.fillMaxSize().then(if (cristal) Modifier.layerBackdrop(fondoPortada) else Modifier)) {
            if (portada != null) {
                Miniatura(portada, 480, true, Modifier.fillMaxSize())
            } else Column(Modifier.fillMaxSize()) {
                for (fila in 0..1) {
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        for (col in 0..1) {
                            val x = fotos.getOrNull(fila * 2 + col)
                            Box(
                                Modifier.weight(1f).fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            ) {
                                if (x != null) Miniatura(x, 256, true, Modifier.fillMaxSize())
                            }
                        }
                    }
                }
            }
            }
            if (cristal) {
                Text(
                    textoCantidad(fotos.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.BottomStart).padding(10.dp)
                        .cristal(fondoPortada, androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.25f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Text(
            nombre,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp)
        )
        if (!cristal) Text(
            textoCantidad(fotos.size),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}

/** Burbuja alargada de acceso rápido, como "Otras colecciones" de Google Fotos pero con el estilo de la app. */
@Composable
private fun BurbujaColeccion(icono: Int, texto: String, modifier: Modifier, alTocar: () -> Unit) {
    Surface(
        onClick = alTocar,
        shape = CircleShape,
        color = colorCristal(MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = modifier.height(52.dp).cristalSiActivo(CircleShape, MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.4f))
    ) {
        Box(Modifier.fillMaxSize()) {
            Icon(
                painterResource(icono), null,
                Modifier.align(Alignment.CenterStart).padding(start = 18.dp).size(22.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                texto,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 44.dp)
            )
        }
    }
}

@Composable
private fun TarjetaCrear(alTocar: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f)
                .clip(RoundedCornerShape(28.dp))
                .cristalSiActivo(RoundedCornerShape(28.dp), MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.4f))
                .background(colorCristal(MaterialTheme.colorScheme.surfaceContainerHigh))
                .clickable(onClick = alTocar),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(64.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(R.drawable.ic_mas), null,
                    Modifier.size(28.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        Text(
            txt(R.string.s_create_album),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp)
        )
    }
}

@Composable
private fun DetalleAlbum(
    modifier: Modifier,
    nombre: String,
    elementos: List<ItemGaleria>?,
    alCargar: (List<ItemGaleria>) -> Unit,
    favoritos: Set<Long>,
    alFavorito: (ItemGaleria) -> Unit,
    albumes: Map<String, Set<Long>>,
    guardarAlbumes: (Map<String, Set<Long>>) -> Unit,
    atras: () -> Unit,
    alAgregar: () -> Unit,
    alRenombrar: (String) -> Unit,
    alEliminar: () -> Unit,
    alPortada: (Long) -> Unit = {}
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val estado = rememberLazyGridState()
    var abierto by remember { mutableStateOf<ItemGaleria?>(null) }
    var navegables by remember { mutableStateOf<List<ItemGaleria>>(emptyList()) }
    var dialogo by remember { mutableIntStateOf(0) }
    var texto by remember { mutableStateOf("") }
    val lista = remember(elementos, albumes[nombre]) {
        val ids = albumes[nombre] ?: emptySet()
        elementos?.filter { it.id in ids } ?: emptyList()
    }

    ConFondoCristal(modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection)) {
        LargeFlexibleTopAppBar(
            colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                scrolledContainerColor = androidx.compose.ui.graphics.Color.Transparent
            ),
            title = {
                Text(
                    nombre,
                    style = MaterialTheme.typography.headlineLargeEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            subtitle = { Text(textoCantidad(lista.size)) },
            navigationIcon = {
                FilledTonalIconButton(
                    onClick = atras,
                    modifier = Modifier.padding(start = 8.dp).size(52.dp).cristalSiActivo(CircleShape),
                    colors = colorBotonCristal()
                ) {
                    Icon(painterResource(R.drawable.ic_atras), contentDescription = txt(R.string.s_back))
                }
            },
            actions = {
                IconButton(onClick = alAgregar) {
                    Icon(painterResource(R.drawable.ic_agregar), contentDescription = txt(R.string.s_add_to_album))
                }
                IconButton(onClick = { texto = nombre; dialogo = 1 }) {
                    Icon(painterResource(R.drawable.ic_editar), contentDescription = txt(R.string.s_rename_album))
                }
                IconButton(onClick = { dialogo = 2 }) {
                    Icon(painterResource(R.drawable.ic_borrar), contentDescription = txt(R.string.s_delete_album2))
                }
            },
            scrollBehavior = scroll
        )
        Box(Modifier.fillMaxSize()) {
            if (lista.isEmpty()) {
                Column(
                    Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(txt(R.string.s_empty_album), style = MaterialTheme.typography.titleLargeEmphasized)
                    Text(
                        txt(R.string.s_tap_to_add_photos_and_videos),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                CuadriculaSeleccionable(
                    lista = lista,
                    estado = estado,
                    conCarrusel = false,
                    favoritos = favoritos,
                    elementos = elementos,
                    alCargar = alCargar,
                    albumes = albumes,
                    guardarAlbumes = guardarAlbumes,
                    albumActual = nombre,
                    alPortada = { x -> alPortada(x.id) }
                ) { navegables = lista; abierto = it }
            }
        }
    }
    }

    if (dialogo == 1) {
        DialogoApp(
            onDismissRequest = { dialogo = 0 },
            title = { Text(txt(R.string.s_rename_album)) },
            text = {
                OutlinedTextField(
                    value = texto,
                    onValueChange = { texto = it },
                    singleLine = true,
                    label = { Text(txt(R.string.s_album_name)) }
                )
            },
            confirmButton = {
                TextButton(
                    enabled = texto.isNotBlank(),
                    onClick = { dialogo = 0; alRenombrar(texto.trim()) }
                ) { Text(txt(R.string.s_save)) }
            },
            dismissButton = { TextButton(onClick = { dialogo = 0 }) { Text(txt(R.string.s_cancel)) } }
        )
    }
    if (dialogo == 2) {
        DialogoApp(
            onDismissRequest = { dialogo = 0 },
            title = { Text(txt(R.string.s_delete_album)) },
            text = { Text(txt(R.string.s_the_album_0_will_be_deleted, nombre)) },
            confirmButton = {
                TextButton(onClick = { dialogo = 0; alEliminar() }) { Text(txt(R.string.s_delete)) }
            },
            dismissButton = { TextButton(onClick = { dialogo = 0 }) { Text(txt(R.string.s_cancel)) } }
        )
    }

    abierto?.let { item ->
        Visor(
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
        ) { abierto = null }
    }
}
