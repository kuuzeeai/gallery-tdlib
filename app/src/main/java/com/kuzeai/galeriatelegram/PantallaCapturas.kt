@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.*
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

/** Selector con la misma forma que la barra de abajo; el fondo se desliza a la pestaña elegida. */
@Composable
private fun PestanasOrganizar(elegida: Int, alElegir: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    val posicion by animateFloatAsState(
        if (elegida == 0) -1f else 1f,
        spring(0.7f, Spring.StiffnessMediumLow),
        label = "posicion"
    )
    Surface(
        shape = CircleShape,
        color = c.surfaceContainerHigh,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 8.dp)
    ) {
        Box(Modifier.padding(6.dp).height(44.dp)) {
            Box(
                Modifier.align(BiasAlignment(posicion, 0f)).fillMaxWidth(0.5f).fillMaxHeight()
                    .background(c.primary, CircleShape)
            )
            Row(Modifier.fillMaxSize()) {
                listOf(R.string.s_duplicates, R.string.s_screenshots).forEachIndexed { i, nombre ->
                    Box(
                        Modifier.weight(1f).fillMaxHeight()
                            .clickable(interactionSource = null, indication = null) { alElegir(i) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            txt(nombre),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (elegida == i) c.onPrimary else c.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/** Pantalla Organizar: una pestaña para los duplicados y otra para las capturas de pantalla. */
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

    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Box(modifier.fillMaxSize().fondoVivo().pointerInput(Unit) {}) {
        Column(Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection)) {
            BarraPantalla(
                titulo = txt(R.string.s_organize),
                subtitulo = textoCantidad(if (pestana == 0) copias.size else lista.size),
                alVolver = alCerrar,
                scroll = scroll
            )
            PestanasOrganizar(pestana) { pestana = it }
            AnimatedContent(
                targetState = pestana,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    val lado = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 * lado } + fadeIn()) togetherWith
                        (slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { -it / 3 * lado } + fadeOut())
                },
                label = "organizar"
            ) { pagina ->
            Box(Modifier.fillMaxSize()) {
                if (pagina == 0) SeccionDuplicados(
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
