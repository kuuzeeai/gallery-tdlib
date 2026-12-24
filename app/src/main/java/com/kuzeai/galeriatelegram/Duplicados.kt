@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import android.content.Context
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.g000sha256.tdl.TdlClient
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Archivos repetidos en el canal: primero se agrupan por tamaño y luego se confirma con el SHA-256
 * del archivo completo. El nombre no cuenta.
 */
internal object Duplicados {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("duplicados", Context.MODE_PRIVATE)

    /** Sube cuando se calcula una huella nueva, para que la burbuja actualice su número. */
    val cambios = mutableIntStateOf(0)

    fun huellas(ctx: Context): Map<Long, String> =
        prefs(ctx).all.mapNotNull { (k, v) -> k.toLongOrNull()?.let { it to (v as String) } }.toMap()

    /** Elementos con el mismo tamaño que otro: los únicos que vale la pena revisar. */
    fun candidatos(lista: List<ItemGaleria>): List<ItemGaleria> =
        lista.filter { it.tamano > 0L }.groupBy { it.tamano }.values.filter { it.size > 1 }.flatten()

    /** Grupos confirmados; el primero es el que se conserva: favorito o en un álbum y, si no, el más antiguo. */
    fun grupos(lista: List<ItemGaleria>, huellas: Map<Long, String>, preferidos: Set<Long> = emptySet()): List<List<ItemGaleria>> =
        lista.filter { it.id in huellas }.groupBy { it.tamano to huellas[it.id] }.values
            .filter { it.size > 1 }
            .map { g -> g.sortedWith(compareBy<ItemGaleria> { it.id !in preferidos }.thenBy { it.fecha }.thenBy { it.id }) }
            .sortedByDescending { it.first().tamano }

    /** Baja el archivo (o todos sus trozos), calcula la huella y borra la copia de la caché. */
    private suspend fun huella(c: TdlClient, item: ItemGaleria): String? {
        val md = MessageDigest.getInstance("SHA-256")
        val archivos = item.partes?.map { it.archivoId } ?: listOf(item.archivoId)
        for (id in archivos) {
            val ruta = Miniaturas.rutaArchivo(c, id) ?: return null
            withContext(Dispatchers.IO) {
                File(ruta).inputStream().use { entrada ->
                    val buf = ByteArray(1 shl 16)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = entrada.read(buf)
                        if (n < 0) break
                        md.update(buf, 0, n)
                    }
                }
            }
            Limpieza.borrarSeguro(c, id)
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** Calcula las huellas que faltan. Devuelve cuántos archivos no se pudieron revisar. */
    suspend fun analizar(ctx: Context, lista: List<ItemGaleria>, avance: (Int, Int) -> Unit): Int {
        val c = TelegramAuth.cliente ?: return lista.size
        var fallos = 0
        lista.forEachIndexed { i, item ->
            avance(i, lista.size)
            val h = try {
                huella(c, item)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (h == null) fallos++
            else {
                prefs(ctx).edit().putString(item.id.toString(), h).apply()
                cambios.intValue++
            }
        }
        return fallos
    }
}

/** Pantalla de Duplicados (se abre desde su burbuja de Álbumes). */
@Composable
fun PantallaDuplicados(
    elementos: List<ItemGaleria>?,
    alCargar: (List<ItemGaleria>) -> Unit,
    favoritos: Set<Long>,
    alFavorito: (ItemGaleria) -> Unit,
    albumes: Map<String, Set<Long>>,
    guardarAlbumes: (Map<String, Set<Long>>) -> Unit,
    alCerrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val preferidos = remember(favoritos, albumes) { favoritos + albumes.values.flatten() }
    var abierto by remember { mutableStateOf<ItemGaleria?>(null) }
    var navegables by remember { mutableStateOf<List<ItemGaleria>>(emptyList()) }
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    BackHandler { alCerrar() }
    val alcance = rememberCoroutineScope()
    var avance by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var fallos by remember { mutableStateOf(0) }
    var confirmar by remember { mutableStateOf(false) }
    val cambios = Duplicados.cambios.intValue
    val huellas = remember(cambios) { Duplicados.huellas(ctx) }
    val pendientes = remember(elementos, huellas) {
        Duplicados.candidatos(elementos ?: emptyList()).filter { it.id !in huellas }
    }
    val grupos = remember(elementos, huellas, preferidos) { Duplicados.grupos(elementos ?: emptyList(), huellas, preferidos) }
    val copias = grupos.flatMap { it.drop(1) }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Box(modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().fondoVivo().nestedScroll(scroll.nestedScrollConnection)) {
        LargeFlexibleTopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent
            ),
            title = { Text(txt(R.string.s_duplicates), style = MaterialTheme.typography.headlineLargeEmphasized) },
            navigationIcon = {
                FilledTonalIconButton(onClick = alCerrar, modifier = Modifier.padding(start = 8.dp).size(52.dp)) {
                    Icon(pintor(R.drawable.ic_atras), contentDescription = txt(R.string.s_back))
                }
            },
            scrollBehavior = scroll
        )
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                val a = avance
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (elementos == null) {
                        Text(txt(R.string.s_loading))
                    } else if (a != null) {
                        Text(txt(R.string.s_dup_checking, a.first + 1, a.second))
                        LinearProgressIndicator(progress = { a.first.toFloat() / a.second }, modifier = Modifier.fillMaxWidth())
                    } else if (pendientes.isNotEmpty()) {
                        Text(txt(R.string.s_dup_pending, pendientes.size, Formatter.formatShortFileSize(ctx, pendientes.sumOf { it.tamano })))
                        Button(onClick = {
                            val lista = pendientes
                            avance = 0 to lista.size
                            alcance.launch {
                                try {
                                    fallos = Duplicados.analizar(ctx, lista) { i, n -> avance = i to n }
                                } finally {
                                    avance = null
                                }
                            }
                        }) { Text(txt(R.string.s_dup_analyze)) }
                    } else if (grupos.isEmpty()) {
                        Text(txt(R.string.s_dup_none))
                    }
                    if (fallos > 0) Text(txt(R.string.s_dup_failed, fallos), color = c.error)
                    if (copias.isNotEmpty() && a == null) {
                        Button(onClick = { confirmar = true }) {
                            Text(txt(R.string.s_dup_trash, copias.size, Formatter.formatShortFileSize(ctx, copias.sumOf { it.tamano })))
                        }
                    }
                }
            }
            items(grupos, key = { it.first().id }) { g ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${g.size} × ${Formatter.formatShortFileSize(ctx, g.first().tamano)}", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(g, key = { it.id }) { e ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(96.dp).clip(RoundedCornerShape(16.dp)).clickable { navegables = g; abierto = e }) {
                                    Miniatura(e, 256, true, Modifier.fillMaxSize())
                                    if (e.esVideo) {
                                        Icon(
                                            pintor(R.drawable.ic_play), null,
                                            Modifier.align(Alignment.Center).size(32.dp)
                                                .background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(6.dp),
                                            tint = Color.White
                                        )
                                    }
                                }
                                Row {
                                    Text(
                                        txt(if (e.id == g.first().id) R.string.s_dup_keep else R.string.s_dup_copy),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (e.id == g.first().id) c.primary else c.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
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
