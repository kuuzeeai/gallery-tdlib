@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import com.kyant.backdrop.backdrops.layerBackdrop
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.g000sha256.tdl.TdlResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * La misma cuadrícula de siempre, pero con selección múltiple: se mantiene presionada una foto o
 * video para empezar a elegir; luego cada toque marca o desmarca. Arriba aparecen las acciones
 * (descargar, agregar a un álbum, eliminar).
 */
@Composable
internal fun CuadriculaSeleccionable(
    lista: List<ItemGaleria>,
    estado: LazyGridState,
    conCarrusel: Boolean,
    favoritos: Set<Long>,
    listaCarrusel: List<ItemGaleria>? = null,
    elementos: List<ItemGaleria>?,
    alCargar: (List<ItemGaleria>) -> Unit,
    albumes: Map<String, Set<Long>>,
    guardarAlbumes: (Map<String, Set<Long>>) -> Unit,
    albumActual: String? = null,
    cabecera: (@Composable () -> Unit)? = null,
    alSacar: ((List<ItemGaleria>) -> Unit)? = null,
    alPortada: ((ItemGaleria) -> Unit)? = null,
    alTocar: (ItemGaleria) -> Unit
) {
    var marcados by remember { mutableStateOf<Set<Long>>(emptySet()) }
    // Solo cuentan los marcados que siguen en esta lista
    val elegidos = remember(lista, marcados) { lista.filter { it.id in marcados } }
    val ids = remember(elegidos) { elegidos.map { it.id }.toSet() }
    BackHandler(enabled = ids.isNotEmpty()) { marcados = emptySet() }

    val cristalS = Apariencia.cristal(LocalContext.current)
    val fondoS = com.kyant.backdrop.backdrops.rememberLayerBackdrop()
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().then(if (cristalS) Modifier.layerBackdrop(fondoS) else Modifier)) {
        Cuadricula(
            lista = lista,
            estado = estado,
            conCarrusel = conCarrusel,
            favoritos = favoritos,
            listaCarrusel = listaCarrusel,
            cabecera = cabecera,
            seleccion = ids,
            alSeleccionar = { x -> marcados = if (x.id in marcados) marcados - x.id else marcados + x.id },
            alMantenerDia = { dia ->
                val delDia = dia.map { it.id }.toSet()
                marcados = if (marcados.containsAll(delDia)) marcados - delDia else marcados + delDia
            },
            alTocar = alTocar
        )
        }
        if (ids.isNotEmpty()) {
            DisposableEffect(Unit) {
                Apariencia.seleccionando++
                onDispose { Apariencia.seleccionando-- }
            }
            BarraSeleccion(
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding(),
                fondoCristal = if (cristalS) fondoS else null,
                elegidos = elegidos,
                elementos = elementos,
                alCargar = alCargar,
                albumes = albumes,
                guardarAlbumes = guardarAlbumes,
                albumActual = albumActual,
                alSacar = alSacar,
                alPortada = alPortada,
                alTodo = { marcados = lista.map { it.id }.toSet() },
                alSalir = { marcados = emptySet() }
            )
        }
    }
}

@Composable
private fun BarraSeleccion(
    modifier: Modifier,
    fondoCristal: com.kyant.backdrop.Backdrop? = null,
    elegidos: List<ItemGaleria>,
    elementos: List<ItemGaleria>?,
    alCargar: (List<ItemGaleria>) -> Unit,
    albumes: Map<String, Set<Long>>,
    guardarAlbumes: (Map<String, Set<Long>>) -> Unit,
    albumActual: String?,
    alSacar: ((List<ItemGaleria>) -> Unit)?,
    alPortada: ((ItemGaleria) -> Unit)?,
    alTodo: () -> Unit,
    alSalir: () -> Unit
) {
    val ctx = LocalContext.current
    val alcance = rememberCoroutineScope()
    var dialogo by remember { mutableIntStateOf(0) } // 1 = álbum, 2 = eliminar
    var tarea by remember { mutableStateOf<String?>(null) }
    var detalle by remember { mutableStateOf("") }
    var avance by remember { mutableFloatStateOf(-1f) }
    var trabajo by remember { mutableStateOf<Job?>(null) }
    var nueva by remember { mutableStateOf("") }
    val ocupado = tarea != null

    fun descargar() {
        val items = elegidos
        trabajo = alcance.launch {
            tarea = txt(R.string.s_downloading)
            avance = 0f
            var ok = 0
            try {
                for ((i, x) in items.withIndex()) {
                    detalle = txt(R.string.s_file_0_of_1, i + 1, items.size)
                    if (guardarEnTelefono(ctx, x) { avance = (i + it) / items.size }) ok++
                    Limpieza.borrar(x.archivoId)
                }
            } finally {
                tarea = null
                val mensaje = when {
                    Build.VERSION.SDK_INT < 29 -> txt(R.string.s_needs_android_10_or_later)
                    ok == items.size && ok == 1 -> txt(R.string.s_saved_to_phone_telegaler_a)
                    ok == items.size -> txt(R.string.s_0_saved_to_phone_telegaler_a, ok)
                    else -> txt(R.string.s_saved_0_of_1, ok, items.size)
                }
                Toast.makeText(ctx, mensaje, Toast.LENGTH_SHORT).show()
            }
            alSalir()
        }
    }

    fun eliminar() {
        val ids = elegidos.map { it.id }
        Papelera.enviar(ctx, ids)
        Toast.makeText(
            ctx,
            if (ids.size == 1) txt(R.string.s_moved_to_trash) else txt(R.string.s_0_moved_to_trash, ids.size),
            Toast.LENGTH_SHORT
        ).show()
        alSalir()
    }

    fun agregar(nombre: String) {
        val ids = elegidos.map { it.id }
        guardarAlbumes(albumes + (nombre to ((albumes[nombre] ?: emptySet()) + ids)))
        dialogo = 0
        Toast.makeText(
            ctx,
            if (ids.size == 1) txt(R.string.s_added_to_0, nombre) else txt(R.string.s_0_added_to_1, ids.size, nombre),
            Toast.LENGTH_SHORT
        ).show()
        alSalir()
    }

    fun quitar() {
        val a = albumActual
        val ids = elegidos.map { it.id }.toSet()
        if (a != null) guardarAlbumes(albumes + (a to ((albumes[a] ?: emptySet()) - ids)))
        dialogo = 0
        alSalir()
    }

    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
            .then(if (fondoCristal != null) Modifier.cristal(fondoCristal, MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f), RoundedCornerShape(36.dp)) else Modifier),
        shape = RoundedCornerShape(36.dp),
        color = if (fondoCristal != null) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (fondoCristal != null) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
        shadowElevation = if (fondoCristal != null) 0.dp else 6.dp
    ) {
        Row(
            Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = alSalir, enabled = !ocupado) {
                Icon(painterResource(R.drawable.ic_cerrar), contentDescription = txt(R.string.s_exit_selection))
            }
            Text(
                "${elegidos.size}",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).padding(start = 4.dp)
            )
            TextButton(onClick = alTodo, enabled = !ocupado) { Text(txt(R.string.s_all)) }
            IconButton(onClick = { descargar() }, enabled = !ocupado) {
                Icon(painterResource(R.drawable.ic_descargar), contentDescription = txt(R.string.s_download))
            }
            IconButton(onClick = { nueva = ""; dialogo = 1 }, enabled = !ocupado) {
                Icon(painterResource(R.drawable.ic_almacen), contentDescription = txt(R.string.s_add_to_album))
            }
            if (alPortada != null && elegidos.size == 1) {
                TextButton(
                    onClick = {
                        alPortada(elegidos[0])
                        Toast.makeText(ctx, txt(R.string.s_album_cover_changed), Toast.LENGTH_SHORT).show()
                        alSalir()
                    },
                    enabled = !ocupado
                ) { Text(txt(R.string.s_cover)) }
            }
            if (alSacar != null) {
                IconButton(onClick = { alSacar(elegidos); alSalir() }, enabled = !ocupado) {
                    Icon(
                        painterResource(R.drawable.ic_candado_abierto),
                        contentDescription = txt(R.string.s_remove_from_private_folder)
                    )
                }
            }
            IconButton(onClick = { dialogo = 2 }, enabled = !ocupado) {
                Icon(painterResource(R.drawable.ic_borrar), contentDescription = txt(R.string.s_delete))
            }
        }
    }

    if (dialogo == 1) {
        DialogoApp(
            onDismissRequest = { dialogo = 0 },
            title = { Text(txt(R.string.s_add_to_album)) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (albumActual != null) {
                        TextButton(onClick = { quitar() }) {
                            Text(txt(R.string.s_remove_from_0, albumActual), color = MaterialTheme.colorScheme.error)
                        }
                    }
                    if (albumes.isEmpty()) {
                        Text(txt(R.string.s_no_albums_yet_create_the_fir))
                    }
                    albumes.keys.forEach { nombre ->
                        Row(
                            Modifier.fillMaxWidth().clickable { agregar(nombre) }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(painterResource(R.drawable.ic_almacen), contentDescription = null)
                            Text(
                                nombre,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 12.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = nueva,
                        onValueChange = { nueva = it },
                        singleLine = true,
                        label = { Text(txt(R.string.s_create_album)) },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = nueva.isNotBlank(),
                    onClick = { agregar(nueva.trim()) }
                ) { Text(txt(R.string.s_create_and_add)) }
            },
            dismissButton = { TextButton(onClick = { dialogo = 0 }) { Text(txt(R.string.s_cancel)) } }
        )
    }

    if (dialogo == 2) {
        DialogoApp(
            onDismissRequest = { dialogo = 0 },
            title = {
                Text(
                    if (elegidos.size == 1) txt(R.string.s_move_1_item_to_trash)
                    else txt(R.string.s_move_0_items_to_trash, elegidos.size)
                )
            },
            text = {
                Text(
                    txt(R.string.s_they_will_no_longer_show_in) +
                        txt(R.string.s_after_30_days_they_are_remov)
                )
            },
            confirmButton = {
                TextButton(onClick = { dialogo = 0; eliminar() }) { Text(txt(R.string.s_move)) }
            },
            dismissButton = { TextButton(onClick = { dialogo = 0 }) { Text(txt(R.string.s_cancel)) } }
        )
    }

    tarea?.let { t ->
        DialogoApp(
            onDismissRequest = {},
            title = { Text(t) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(detalle)
                    if (avance >= 0f) {
                        LinearProgressIndicator(
                            progress = { avance.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                if (t == txt(R.string.s_downloading)) {
                    TextButton(onClick = { trabajo?.cancel() }) { Text(txt(R.string.s_cancel)) }
                }
            }
        )
    }
}
