@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import android.app.Activity
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import android.content.ClipData
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import org.json.JSONArray
import org.json.JSONObject
import androidx.core.content.FileProvider
import java.io.File
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaPlayer
import android.provider.Settings
import android.view.Window
import android.util.LruCache
import android.widget.Toast
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import kotlin.math.abs
import kotlin.math.roundToInt
import dev.g000sha256.tdl.TdlClient
import dev.g000sha256.tdl.TdlResult
import dev.g000sha256.tdl.dto.MessageDocument
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Carga la lista al entrar. Si Telegram todavía no responde (la red se está reiniciando, el canal
 * no se ha sincronizado) espera y vuelve a intentar. Devuelve null si no lo logra; así nunca se
 * da por buena una lista vacía que en realidad fue un error.
 */
private suspend fun cargarAlEntrar(ctx: Context): List<ItemGaleria>? {
    var vacioConfirmado = false
    for (n in 0 until 6) {
        if (n > 0) delay(1000L * n)
        val c = TelegramAuth.cliente ?: continue
        try {
            val canal = buscarCanalExistente(ctx, c) ?: continue
            val lista = cargarItemsEstricto(canal, c)
            if (lista.isNotEmpty()) return lista
            vacioConfirmado = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }
    return if (vacioConfirmado) emptyList() else null
}

private val FILTROS_RAPIDOS = listOf(txt(R.string.s_today), txt(R.string.s_this_week), txt(R.string.s_this_month), txt(R.string.s_favorites), txt(R.string.s_large), txt(R.string.s_gifs))

/** Atajos bajo el buscador; tocar el que ya está marcado lo quita. */
@Composable
private fun FiltrosRapidos(seleccion: Int, alElegir: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FILTROS_RAPIDOS.forEachIndexed { i, t ->
            FilterChip(
                selected = seleccion == i,
                onClick = { alElegir(if (seleccion == i) -1 else i) },
                shape = CircleShape,
                label = { Text(t) }
            )
        }
    }
}

@Composable
private fun CabeceraGaleria(
    filtro: Int,
    alFiltrar: (Int) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(txt(R.string.s_all), txt(R.string.s_photos), txt(R.string.s_videos)).forEachIndexed { i, t ->
            FilterChip(
                selected = filtro == i,
                onClick = { alFiltrar(i) },
                shape = CircleShape,
                label = { Text(t) }
            )
        }
    }
}

@Composable
private fun GaleriaContenido(
    modifier: Modifier = Modifier,
    elementos: List<ItemGaleria>?,
    alCargar: (List<ItemGaleria>) -> Unit,
    cuadricula: LazyGridState,
    busqueda: Boolean,
    alCerrarBusqueda: () -> Unit,
    alAjustes: () -> Unit,
    favoritos: Set<Long>,
    alFavorito: (ItemGaleria) -> Unit,
    albumes: Map<String, Set<Long>>,
    guardarAlbumes: (Map<String, Set<Long>>) -> Unit,
    alPrivada: () -> Unit = {},
    extra: ControlExtra? = null,
    barraCanales: @Composable () -> Unit = {}
) {
    val ctx = LocalContext.current
    var abierto by remember { mutableStateOf<ItemGaleria?>(null) }
    var navegables by remember { mutableStateOf<List<ItemGaleria>>(emptyList()) }
    var texto by remember { mutableStateOf("") }
    var filtro by remember { mutableIntStateOf(0) }
    var rapido by remember { mutableIntStateOf(-1) }
    val foco = remember { FocusRequester() }
    val etiquetasVersion by Etiquetado.version.collectAsState()
    val analizando by Etiquetado.pendientes.collectAsState()
    var fallo by remember { mutableStateOf(false) }
    var intento by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) { Streaming.calentar() }

    LaunchedEffect(elementos) {
        val cl = TelegramAuth.cliente
        if (extra == null && cl != null && elementos != null && elementos.isNotEmpty()) Etiquetado.procesar(ctx, cl, elementos)
    }

    LaunchedEffect(intento) {
        // Al entrar solo carga si todavía no hay lista; "Reintentar" fuerza una carga nueva
        if (extra != null) return@LaunchedEffect
        if (intento == 0 && elementos != null) return@LaunchedEffect
        fallo = false
        val nuevos = cargarAlEntrar(ctx)
        if (nuevos != null) alCargar(nuevos) else fallo = true
    }
    LaunchedEffect(busqueda) {
        if (busqueda) { delay(150); runCatching { foco.requestFocus() } } else { texto = ""; rapido = -1 }
    }

    Column(modifier.fillMaxSize()) {
        Spacer(
            Modifier.fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
        )
        AnimatedVisibility(visible = busqueda, enter = fadeIn() + slideInVertically(), exit = fadeOut() + slideOutVertically()) {
            Column {
            TextField(
                value = texto,
                onValueChange = { texto = it },
                placeholder = { Text(if (analizando > 0) txt(R.string.s_search_your_gallery_analyzin, analizando) else txt(R.string.s_search_your_gallery)) },
                singleLine = true,
                shape = CircleShape,
                leadingIcon = { Icon(painterResource(R.drawable.ic_buscar), contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { if (texto.isNotEmpty()) texto = "" else alCerrarBusqueda() }) {
                        Icon(painterResource(R.drawable.ic_cerrar), contentDescription = txt(R.string.s_delete2))
                    }
                },
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                    .focusRequester(foco)
            )
            FiltrosRapidos(rapido) { rapido = it }
            }
        }
        var refrescando by remember { mutableStateOf(false) }
        val alRefrescar = rememberCoroutineScope()
        PullToRefreshBox(
            isRefreshing = refrescando,
            onRefresh = {
                alRefrescar.launch {
                    refrescando = true
                    try {
                        if (extra != null) { extra.refrescar(); return@launch }
                        val cl = TelegramAuth.cliente
                        val canal = if (cl != null) buscarCanalExistente(ctx, cl) ?: 0L else 0L
                        if (cl != null && canal != 0L) {
                            val nuevos = cargarItems(canal, cl)
                            if (nuevos.isNotEmpty()) alCargar(nuevos)
                        }
                    } catch (_: Exception) {
                    } finally {
                        refrescando = false
                    }
                }
            },
            modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                // Deslizar a un lado u otro cambia entre Todo, Fotos y Videos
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
            }
        ) {
            val cabecera: @Composable () -> Unit = {
                CabeceraGaleria(
                    filtro = filtro,
                    alFiltrar = { filtro = it }
                )
            }
            if (elementos == null) {
                Column(Modifier.fillMaxSize()) {
                    barraCanales()
                    cabecera()
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (fallo || extra?.fallo == true) {
                            Column(
                                Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(txt(R.string.s_could_not_load), style = MaterialTheme.typography.titleLargeEmphasized)
                                FilledTonalButton(onClick = { if (extra != null) extra.reintentar() else intento++ }) { Text(txt(R.string.s_retry)) }
                            }
                        } else {
                            ContainedLoadingIndicator(modifier = Modifier.align(Alignment.Center))
                        }
                    }
                }
            } else {
                val visibles = remember(elementos, texto, filtro, etiquetasVersion, rapido, favoritos) {
                    val ahora = java.time.ZonedDateTime.now()
                    val inicioHoy = ahora.toLocalDate().atStartOfDay(ahora.zone).toEpochSecond()
                    val desde = when (rapido) {
                        0 -> inicioHoy
                        1 -> inicioHoy - 6L * 86_400L
                        2 -> ahora.toLocalDate().withDayOfMonth(1).atStartOfDay(ahora.zone).toEpochSecond()
                        else -> 0L
                    }
                    elementos.filter {
                        (filtro == 0 || (filtro == 1 && !it.esVideo) || (filtro == 2 && it.esVideo)) &&
                            (texto.isBlank() || it.nombre.contains(texto, ignoreCase = true) || (extra == null && Etiquetado.coincide(it.id, texto))) &&
                            when (rapido) {
                                0, 1, 2 -> it.fecha.toLong() >= desde
                                3 -> it.id in favoritos
                                4 -> it.esVideo && it.tamano >= 100L * 1024 * 1024
                                5 -> it.nombre.endsWith(".gif", ignoreCase = true)
                                else -> true
                            }
                    }
                }
                if (visibles.isEmpty()) {
                    Column(Modifier.fillMaxSize()) {
                        barraCanales()
                        cabecera()
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            Column(
                                Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Box(
                                    Modifier.size(112.dp)
                                        .background(MaterialTheme.colorScheme.secondaryContainer, MaterialShapes.Cookie9Sided.toShape()),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painterResource(R.drawable.ic_galeria), null,
                                        Modifier.size(48.dp),
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                Text(txt(R.string.s_nothing_here), style = MaterialTheme.typography.titleLargeEmphasized)
                                if (elementos.isEmpty()) {
                                    FilledTonalButton(onClick = { if (extra != null) extra.reintentar() else intento++ }) { Text(txt(R.string.s_retry)) }
                                }
                            }
                        }
                    }
                } else {
                    CuadriculaSeleccionable(
                        lista = visibles,
                        estado = cuadricula,
                        conCarrusel = texto.isBlank() && rapido < 0 && visibles.size >= 3 &&
                            (filtro != 2 || elementos.any { !it.esVideo }),
                        favoritos = favoritos,
                        listaCarrusel = if (filtro == 2) elementos else null,
                        elementos = elementos,
                        alCargar = alCargar,
                        albumes = albumes,
                        guardarAlbumes = guardarAlbumes,
                        soloVer = extra != null,
                        barraSuperior = barraCanales,
                        cabecera = cabecera
                    ) {
                        // Una foto del carrusel puede no estar en la lista de «Videos»
                        navegables = if (it in visibles) visibles else elementos.filter { x -> !x.esVideo }
                        if (it.esVideo) Streaming.precargar(it)
                        abierto = it
                    }
                }
            }
        }
    }
    abierto?.let { item ->
        Visor(
            soloVer = extra != null,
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
            alAlternar = { nombre, x ->
                val dentro = albumes[nombre] ?: emptySet()
                guardarAlbumes(albumes + (nombre to (if (x.id in dentro) dentro - x.id else dentro + x.id)))
            },
            alNueva = { nombre, x ->
                guardarAlbumes(albumes + (nombre to ((albumes[nombre] ?: emptySet()) + x.id)))
            }
        ) { abierto = null }
    }
}

/** Inicio: «Mi Galería» o un canal extra (solo ver) elegido con las burbujas de arriba. */
@Composable
fun Galeria(
    modifier: Modifier = Modifier,
    elementos: List<ItemGaleria>?,
    alCargar: (List<ItemGaleria>) -> Unit,
    cuadricula: LazyGridState,
    busqueda: Boolean,
    alCerrarBusqueda: () -> Unit,
    alAjustes: () -> Unit,
    favoritos: Set<Long>,
    alFavorito: (ItemGaleria) -> Unit,
    albumes: Map<String, Set<Long>>,
    guardarAlbumes: (Map<String, Set<Long>>) -> Unit,
    alPrivada: () -> Unit = {}
) {
    val ctx = LocalContext.current
    var canales by remember { mutableStateOf(CanalesExtra.leer(ctx)) }
    var canalId by remember { mutableStateOf<Long?>(null) }
    var agregando by remember { mutableStateOf(false) }
    var quitando by remember { mutableStateOf<CanalExtra?>(null) }
    val listas = remember { mutableStateMapOf<Long, List<ItemGaleria>>() }
    var fallo by remember { mutableStateOf(false) }
    var intento by remember { mutableIntStateOf(0) }
    val cursores = remember { HashMap<Long, CursorCanal>() }
    var cargandoMas by remember { mutableStateOf(false) }
    val extra = canalId
    var favExtra by remember(extra) { mutableStateOf(if (extra != null) CanalesExtra.favoritos(ctx, extra) else emptySet()) }
    var carpExtra by remember(extra) { mutableStateOf(if (extra != null) CanalesExtra.carpetas(ctx, extra) else emptyMap()) }

    // Canal extra: se lee de a poco; al deslizar cerca del final se pide la siguiente tanda
    suspend fun traerPagina(canal: Long) {
        val cur = cursores.getOrPut(canal) { CursorCanal() }
        if (cur.termino || cargandoMas) return
        cargandoMas = true
        try {
            val c = TelegramAuth.cliente ?: throw FalloCarga("sin cliente")
            val nuevos = cargarPaginaEstricta(canal, c, cur)
            listas[canal] = ((listas[canal] ?: emptyList()) + nuevos).distinctBy { it.id }
            Miniaturas.precalentarFotogramas(nuevos)
        } finally {
            cargandoMas = false
        }
    }
    androidx.compose.runtime.DisposableEffect(extra) { onDispose { Miniaturas.cancelarFondo() } }
    LaunchedEffect(extra, intento) {
        if (extra == null || listas.containsKey(extra)) return@LaunchedEffect
        fallo = false
        try {
            traerPagina(extra)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            fallo = true
        }
    }
    LaunchedEffect(extra) {
        if (extra == null) return@LaunchedEffect
        snapshotFlow {
            val li = cuadricula.layoutInfo
            Triple(li.visibleItemsInfo.lastOrNull()?.index ?: 0, li.totalItemsCount, listas[extra]?.size ?: 0)
        }.collect { (ultimo, total, _) ->
            if (total > 0 && ultimo >= total - 12) {
                try { traerPagina(extra) } catch (e: CancellationException) { throw e } catch (_: Exception) {}
            }
        }
    }
    LaunchedEffect(extra) { cuadricula.scrollToItem(0) }

    val alCargarExtra: (List<ItemGaleria>) -> Unit = { l -> extra?.let { listas[it] = l } }
    val alFavoritoExtra: (ItemGaleria) -> Unit = { x ->
        favExtra = if (x.id in favExtra) favExtra - x.id else favExtra + x.id
        extra?.let { CanalesExtra.guardarFavoritos(ctx, it, favExtra) }
    }
    val guardarAlbumesExtra: (Map<String, Set<Long>>) -> Unit = { n ->
        carpExtra = n
        extra?.let { CanalesExtra.guardarCarpetas(ctx, it, n) }
    }
    val control = if (extra == null) null else ControlExtra(
        fallo = fallo,
        reintentar = { listas.remove(extra); cursores.remove(extra); intento++ },
        refrescar = {
            try {
                val c = TelegramAuth.cliente
                if (c != null) {
                    val cur = CursorCanal()
                    val nuevos = cargarPaginaEstricta(extra, c, cur)
                    if (nuevos.isNotEmpty()) { cursores[extra] = cur; listas[extra] = nuevos }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    )

    key(extra) { GaleriaContenido(
        modifier = modifier,
        elementos = if (extra == null) elementos else listas[extra],
        alCargar = if (extra == null) alCargar else alCargarExtra,
        cuadricula = cuadricula,
        busqueda = busqueda,
        alCerrarBusqueda = alCerrarBusqueda,
        alAjustes = alAjustes,
        favoritos = if (extra == null) favoritos else favExtra,
        alFavorito = if (extra == null) alFavorito else alFavoritoExtra,
        albumes = if (extra == null) albumes else carpExtra,
        guardarAlbumes = if (extra == null) guardarAlbumes else guardarAlbumesExtra,
        alPrivada = alPrivada,
        extra = control,
        barraCanales = {
            BarraCanales(
                canales = canales,
                elegido = canalId,
                alElegir = { canalId = it },
                alAgregar = { agregando = true },
                alQuitar = { quitando = it }
            )
        }
    ) }

    if (agregando) {
        DialogoAgregarCanal(
            excluir = canales.map { it.id }.toSet(),
            alElegir = { c ->
                val nuevos = canales + c
                canales = nuevos
                CanalesExtra.guardar(ctx, nuevos)
                canalId = c.id
                agregando = false
            },
            cerrar = { agregando = false }
        )
    }
    quitando?.let { c ->
        DialogoApp(
            onDismissRequest = { quitando = null },
            title = { Text(c.nombre) },
            text = { Text(txt(R.string.s_remove_channel_msg)) },
            confirmButton = {
                TextButton(onClick = {
                    CanalesExtra.olvidar(ctx, c.id)
                    canales = canales.filter { it.id != c.id }
                    listas.remove(c.id)
                    canalId = null
                    quitando = null
                }) { Text(txt(R.string.s_remove_channel)) }
            },
            dismissButton = { TextButton(onClick = { quitando = null }) { Text(txt(R.string.s_cancel)) } }
        )
    }
}
