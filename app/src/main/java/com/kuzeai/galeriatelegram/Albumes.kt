@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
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
    alAgregar: (String) -> Unit = {},
    alGaleria: () -> Unit = {}
) {
    var albumAbierto by rememberSaveable { mutableStateOf<String?>(null) }
    val actual = albumAbierto?.takeIf { it in albumes }
    var ultimo by remember { mutableStateOf(actual ?: "") }
    BackHandler(enabled = activa && actual != null) { albumAbierto = null }

    if (actual != null) ultimo = actual
    Box(Modifier.fillMaxSize()) {
        ListaAlbumes(
            activa = activa && actual == null,
            // Deslizar a la derecha vuelve a la galería
            modifier = modifier.pointerInput(Unit) {
                var total = 0f
                val umbral = 80.dp.toPx()
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragCancel = { total = 0f },
                    onDragEnd = {
                        if (total > umbral) alGaleria()
                        total = 0f
                    }
                ) { _, dx -> total += dx }
            },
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
            alCrear = { n, portada ->
                if (n.isNotBlank() && n !in albumes) {
                    // La portada es solo portada: el álbum nace vacío
                    guardarAlbumes(albumes + (n to emptySet<Long>()))
                    if (portada != null) alPortada(n, portada)
                }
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
            portada = portadas[ultimo],
            alRenombrar = { n, portadaElegida ->
                if (n.isNotBlank() && (n == ultimo || n !in albumes)) {
                    val nuevo = LinkedHashMap<String, Set<Long>>()
                    for ((k, v) in albumes) nuevo[if (k == ultimo) n else k] = v
                    guardarAlbumes(nuevo)
                    (portadaElegida ?: portadas[ultimo])?.let { alPortada(n, it) }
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
    activa: Boolean,
    modifier: Modifier,
    elementos: List<ItemGaleria>?,
    albumes: Map<String, Set<Long>>,
    alAbrir: (String) -> Unit,
    alCrear: (String, Long?) -> Unit,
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
    var creando by remember { mutableStateOf(false) }
    var portadaNueva by remember { mutableStateOf<Long?>(null) }
    var nombre by remember { mutableStateOf("") }
    val nombres = albumes.keys.toList()
    val ctx = LocalContext.current
    val vista = androidx.compose.ui.platform.LocalView.current
    val huellasCambios = Duplicados.cambios.intValue
    // Copias de más ya confirmadas
    val repetidos = remember(elementos, huellasCambios) {
        Duplicados.grupos(elementos ?: emptyList(), Duplicados.huellas(ctx)).sumOf { it.size - 1 }
    }

    var guardado by remember { mutableStateOf(Tablero.leer(ctx, ordenBurbujas)) }
    val tablero = guardado.completar(nombres)
    var editando by remember { mutableStateOf(false) }
    BackHandler(enabled = activa && editando) { editando = false }
    val datos = mutableMapOf(
        "crear" to DatosCajon(R.drawable.ic_agregar, txt(R.string.s_create_album), { nombre = ""; portadaNueva = null; creando = true }),
        "favoritos" to DatosCajon(R.drawable.ic_corazon_lleno, txt(R.string.s_favorites), alFavoritos),
        "organizar" to DatosCajon(
            R.drawable.ic_duplicados,
            txt(R.string.s_organize) + if (repetidos > 0) " ($repetidos)" else "",
            alCapturas
        ),
        "privada" to DatosCajon(R.drawable.ic_candado, txt(R.string.s_private), alPrivada),
        "papelera" to DatosCajon(R.drawable.ic_borrar, txt(R.string.s_trash), alPapelera),
        "almacen" to DatosCajon(R.drawable.ic_almacen, txt(R.string.s_storage), alAlmacen),
        "ajustes" to DatosCajon(R.drawable.ic_ajustes, txt(R.string.s_settings), alAjustes),
        "widgets" to DatosCajon(R.drawable.ic_galeria, txt(R.string.s_widgets), {
            // Crece desde la burbuja tocada, como las demás pantallas
            val o = OrigenToque.tomar()
            val opciones = if (o != androidx.compose.ui.geometry.Offset.Unspecified) {
                val p = IntArray(2)
                vista.getLocationInWindow(p)
                android.app.ActivityOptions.makeScaleUpAnimation(vista, o.x.toInt() - p[0], o.y.toInt() - p[1], 0, 0).toBundle()
            } else null
            ctx.startActivity(android.content.Intent(ctx, com.fibelatti.photowidget.home.HomeActivity::class.java), opciones)
        })
    )
    for (n in nombres) {
        datos["album:$n"] = DatosCajon(R.drawable.ic_album, n, { alAbrir(n) }) {
            val fotos = remember(elementos, albumes[n]) {
                val ids = albumes[n] ?: emptySet()
                elementos?.filter { it.id in ids } ?: emptyList()
            }
            CollageAlbum(n, fotos, elementos?.firstOrNull { it.id == portadas[n] })
        }
    }

    Column(modifier.fillMaxSize().windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.statusBars)) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(1),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 140.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "tablero") {
                TableroAccesos(tablero, datos, editando, { editando = it }, { guardado = it })
            }
        }
    }
    if (creando) {
        DialogoApp(
            onDismissRequest = { creando = false },
            title = { Text(txt(R.string.s_create_album)) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    CajaPortada(elementos, portadaNueva) { portadaNueva = it }
                    OutlinedTextField(
                        value = nombre,
                        onValueChange = { nombre = it },
                        singleLine = true,
                        label = { Text(txt(R.string.s_album_name)) }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = nombre.isNotBlank(),
                    onClick = { alCrear(nombre.trim(), portadaNueva); creando = false }
                ) { Text(txt(R.string.s_create)) }
            },
            dismissButton = { TextButton(onClick = { creando = false }) { Text(txt(R.string.s_cancel)) } }
        )
    }
}

/** Cuadro de portada con su rótulo; al tocarlo se elige o cambia la foto. */
@Composable
private fun CajaPortada(elementos: List<ItemGaleria>?, id: Long?, alElegir: (Long) -> Unit) {
    var eligiendo by remember { mutableStateOf(false) }
    val foto = elementos?.firstOrNull { it.id == id }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.size(140.dp).clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable { eligiendo = true },
            contentAlignment = Alignment.Center
        ) {
            if (foto != null) Miniatura(foto, 320, true, Modifier.fillMaxSize())
            else Icon(pintor(R.drawable.ic_foto), contentDescription = null, Modifier.size(36.dp))
        }
        Text(
            txt(if (foto == null) R.string.s_cover_add else R.string.s_cover_change),
            style = MaterialTheme.typography.labelLarge
        )
    }
    if (eligiendo) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { eligiendo = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            SelectorPrivada(
                elementos = elementos?.filter { !it.esVideo },
                privados = emptySet(),
                favoritos = emptySet(),
                titulo = txt(R.string.s_album_cover_pick),
                subtitulo = txt(R.string.s_album_cover_pick_detail),
                unico = true,
                alAgregar = { alElegir(it.first()); eligiendo = false },
                alCerrar = { eligiendo = false }
            )
        }
    }
}

/** Acceso cuadrado al estilo de Google Fotos: icono en un círculo y el nombre debajo. */
@Composable
private fun TarjetaAcceso(icono: Int, texto: String, modifier: Modifier, alTocar: () -> Unit) {
    var centro by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Unspecified) }
    Surface(
        onClick = { OrigenToque.ultimo = centro; alTocar() },
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.onGloballyPositioned { centro = it.boundsInWindow().center }
    ) {
        Column(
            Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier.size(72.dp).background(MaterialTheme.colorScheme.surface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(pintor(icono), null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(texto, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun TarjetaAlbum(
    nombre: String,
    fotos: List<ItemGaleria>,
    portada: ItemGaleria?,
    alTocar: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f)
                .registraToque()
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(onClick = alTocar)
        ) {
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
        Text(
            nombre,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp)
        )
        Text(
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
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.height(52.dp)
    ) {
        Box(Modifier.fillMaxSize()) {
            Icon(
                pintor(icono), null,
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
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(onClick = alTocar),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(64.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    pintor(R.drawable.ic_mas), null,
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
    portada: Long?,
    alRenombrar: (String, Long?) -> Unit,
    alEliminar: () -> Unit,
    alPortada: (Long) -> Unit = {}
) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val estado = rememberLazyGridState()
    var abierto by remember { mutableStateOf<ItemGaleria?>(null) }
    var navegables by remember { mutableStateOf<List<ItemGaleria>>(emptyList()) }
    var dialogo by remember { mutableIntStateOf(0) }
    var texto by remember { mutableStateOf("") }
    var portadaEditada by remember { mutableStateOf<Long?>(null) }
    val lista = remember(elementos, albumes[nombre]) {
        val ids = albumes[nombre] ?: emptySet()
        elementos?.filter { it.id in ids } ?: emptyList()
    }

    Column(modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection)) {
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
            navigationIcon = { BotonAtras(atras, Modifier.padding(start = 8.dp)) },
            actions = {
                IconButton(onClick = alAgregar) {
                    Icon(pintor(R.drawable.ic_agregar), contentDescription = txt(R.string.s_add_to_album))
                }
                IconButton(onClick = { texto = nombre; portadaEditada = null; dialogo = 1 }) {
                    Icon(pintor(R.drawable.ic_editar), contentDescription = txt(R.string.s_edit_album))
                }
                IconButton(onClick = { dialogo = 2 }) {
                    Icon(pintor(R.drawable.ic_borrar), contentDescription = txt(R.string.s_delete_album2))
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
                ) { if (it.esVideo) Streaming.precargar(it); navegables = lista; abierto = it }
            }
        }
    }

    if (dialogo == 1) {
        DialogoApp(
            onDismissRequest = { dialogo = 0 },
            title = { Text(txt(R.string.s_edit_album)) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    CajaPortada(elementos, portadaEditada ?: portada) { portadaEditada = it }
                    OutlinedTextField(
                        value = texto,
                        onValueChange = { texto = it },
                        singleLine = true,
                        label = { Text(txt(R.string.s_album_name)) }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = texto.isNotBlank(),
                    onClick = { dialogo = 0; alRenombrar(texto.trim(), portadaEditada) }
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
