@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.verticalScroll
import android.widget.Toast
import kotlinx.coroutines.launch
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Las capturas de pantalla se reconocen por el nombre que les pone Android (Screenshot_...). */
internal fun esCaptura(x: ItemGaleria): Boolean {
    if (x.esVideo) return false
    val n = x.nombre.lowercase()
    return "screenshot" in n || "captura de pantalla" in n || "screen_shot" in n ||
        "screen shot" in n || "pantallazo" in n
}

/** Pantalla Organizar: capturas, documentos y duplicados. */
@Composable
fun PantallaCapturas(
    modifier: Modifier = Modifier,
    elementos: List<ItemGaleria>?,
    alCargar: (List<ItemGaleria>) -> Unit,
    favoritos: Set<Long>,
    alFavorito: (ItemGaleria) -> Unit,
    albumes: Map<String, Set<Long>>,
    guardarAlbumes: (Map<String, Set<Long>>) -> Unit,
    alCerrar: () -> Unit
) {
    BackHandler { alCerrar() }
    val estado = rememberLazyGridState()
    var abierto by remember { mutableStateOf<ItemGaleria?>(null) }
    var navegables by remember { mutableStateOf<List<ItemGaleria>>(emptyList()) }
    val lista = remember(elementos) { elementos?.filter { esCaptura(it) } ?: emptyList() }

    // El estado de Duplicados vive aquí para que no se pierda al desplazar la cabecera
    val ctx = LocalContext.current
    val alcance = rememberCoroutineScope()
    var avance by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var fallos by remember { mutableStateOf(0) }
    var pestana by remember { mutableStateOf(0) }
    var confirmar by remember { mutableStateOf(false) }
    val cambios = Duplicados.cambios.intValue
    val huellas = remember(cambios) { Duplicados.huellas(ctx) }
    val preferidos = remember(favoritos, albumes) { favoritos + albumes.values.flatten() }
    val pendientes = remember(elementos, huellas) {
        Duplicados.candidatos(elementos ?: emptyList()).filter { it.id !in huellas }
    }
    val grupos = remember(elementos, huellas, preferidos) {
        Duplicados.grupos(elementos ?: emptyList(), huellas, preferidos)
    }
    val copias = grupos.flatMap { it.drop(1) }

    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val versionDocs by Documentos.version.collectAsState()
    val porLeer by Documentos.pendientes.collectAsState()
    val documentos = remember(elementos, versionDocs) { Documentos.lista(ctx, elementos ?: emptyList()) }
    // Solo se leen las fotos cuando se abre la pestaña
    LaunchedEffect(pestana == 1, elementos) {
        if (pestana == 1) Documentos.procesar(ctx, elementos ?: emptyList())
    }
    val estadoDocs = rememberLazyGridState()

    Box(modifier.fillMaxSize().fondoVivo().pointerInput(Unit) {}) {
        Column(Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection)) {
            BarraPantalla(
                titulo = txt(R.string.s_organize),
                subtitulo = if (pestana == 1 && porLeer > 0) txt(R.string.s_docs_reading, porLeer)
                    else textoCantidad(when (pestana) { 0 -> lista.size; 1 -> documentos.size; else -> copias.size }),
                alVolver = alCerrar,
                scroll = scroll
            )
            // Mismo filtro (y estilo elegido en Ajustes) que la galería
            Box(Modifier.padding(horizontal = 12.dp)) {
                FiltroTipo(
                    estilo = Apariencia.estiloFiltro(ctx),
                    filtro = pestana,
                    cantidad = null,
                    nombres = listOf(txt(R.string.s_screenshots), txt(R.string.s_docs_tab), txt(R.string.s_duplicates)),
                    iconos = listOf(R.drawable.ic_captura, R.drawable.ic_documento, R.drawable.ic_duplicados)
                ) { pestana = it }
            }
            AnimatedContent(
                targetState = pestana,
                // Deslizar a un lado u otro cambia de pestaña, como en la galería
                modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                    var total = 0f
                    val umbral = 80.dp.toPx()
                    detectHorizontalDragGestures(
                        onDragStart = { total = 0f },
                        onDragCancel = { total = 0f },
                        onDragEnd = {
                            if (total < -umbral) pestana = minOf(2, pestana + 1)
                            else if (total > umbral) pestana = maxOf(0, pestana - 1)
                            total = 0f
                        }
                    ) { _, dx -> total += dx }
                },
                transitionSpec = {
                    val lado = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 * lado } + fadeIn()) togetherWith
                        (slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { -it / 3 * lado } + fadeOut())
                },
                label = "organizar"
            ) { pagina ->
            Box(Modifier.fillMaxSize()) {
                if (pagina == 2) SeccionDuplicados(
                    grupos = grupos,
                    pendientes = pendientes,
                    avance = avance,
                    fallos = fallos,
                    alAnalizar = {
                        val porRevisar = pendientes
                        avance = 0 to porRevisar.size
                        alcance.launch {
                            try {
                                fallos = Duplicados.analizar(ctx, porRevisar) { i, n -> avance = i to n }
                            } finally {
                                avance = null
                            }
                        }
                    },
                    alMover = { confirmar = true },
                    alAbrir = { g, e -> navegables = g; abierto = e }
                )
                else if (pagina == 1) {
                    if (documentos.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EstadoVacio(R.drawable.ic_documento, txt(R.string.s_docs_empty), txt(R.string.s_docs_empty_detail))
                    } else CuadriculaSeleccionable(
                        lista = documentos,
                        estado = estadoDocs,
                        conCarrusel = false,
                        favoritos = favoritos,
                        elementos = elementos,
                        alCargar = alCargar,
                        albumes = albumes,
                        guardarAlbumes = guardarAlbumes,
                        alPdf = { elegidos -> alcance.launch { crearPdf(ctx, elegidos) } }
                    ) { navegables = documentos; abierto = it }
                }
                else if (lista.isEmpty()) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                        EstadoVacio(
                            R.drawable.ic_captura,
                            txt(R.string.s_no_screenshots),
                            txt(R.string.s_images_whose_name_starts_wit),
                            Modifier.align(Alignment.CenterHorizontally)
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
                        guardarAlbumes = guardarAlbumes
                    ) { navegables = lista; abierto = it }
                }
            }
            }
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
        if (confirmar) {
            DialogoApp(
                onDismissRequest = { confirmar = false },
                title = { Text(txt(R.string.s_duplicates)) },
                text = { Text(txt(R.string.s_dup_confirm, copias.size, Papelera.DIAS)) },
                confirmButton = {
                    TextButton(onClick = {
                        confirmar = false
                        Papelera.enviar(ctx, copias.map { it.id })
                        Toast.makeText(ctx, txt(R.string.s_dup_moved), Toast.LENGTH_SHORT).show()
                    }) { Text(txt(R.string.s_dup_move)) }
                },
                dismissButton = { TextButton(onClick = { confirmar = false }) { Text(txt(R.string.s_cancel)) } }
            )
        }
    }
}
