@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.input.pointer.pointerInput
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

/** Pantalla Organizar: arriba los duplicados y abajo las capturas de pantalla. */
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
    var desplegado by remember { mutableStateOf(false) }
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

    Box(modifier.fillMaxSize().fondoVivo().pointerInput(Unit) {}) {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars))
            val cabecera: @Composable () -> Unit = {
                Column(Modifier.fillMaxWidth().padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(onClick = alCerrar, modifier = Modifier.size(52.dp)) {
                        Icon(pintor(R.drawable.ic_atras), contentDescription = txt(R.string.s_back))
                    }
                    Text(
                        txt(R.string.s_organize),
                        style = MaterialTheme.typography.headlineLargeEmphasized,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
                SeccionDuplicados(
                    grupos = grupos,
                    pendientes = pendientes,
                    avance = avance,
                    fallos = fallos,
                    abierta = desplegado,
                    alAlternar = { desplegado = !desplegado },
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
                Column(Modifier.padding(start = 4.dp, bottom = 12.dp)) {
                    Text(txt(R.string.s_screenshots), style = MaterialTheme.typography.titleLarge)
                    Text(
                        textoCantidad(lista.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                }
            }
            Box(Modifier.fillMaxSize()) {
                if (lista.isEmpty()) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 12.dp)) {
                        cabecera()
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Column(
                                Modifier.padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(txt(R.string.s_no_screenshots), style = MaterialTheme.typography.titleLargeEmphasized)
                                Text(
                                    txt(R.string.s_images_whose_name_starts_wit),
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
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
                        cabecera = cabecera
                    ) { navegables = lista; abierto = it }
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
