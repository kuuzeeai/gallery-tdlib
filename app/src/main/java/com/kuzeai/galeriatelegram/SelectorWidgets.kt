@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Elegir fotos de Gallery para un widget. Devuelve rutas, o pide abrir el selector del teléfono. */
class SelectorWidgetsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Papelera.iniciar(applicationContext)
        TelegramAuth.iniciar(applicationContext)
        setContent { AppTheme { SelectorFotos(this) } }
    }
}

@Composable
private fun SelectorFotos(actividad: Activity) {
    var fotos by remember { mutableStateOf<List<ItemGaleria>?>(null) }
    var album by remember { mutableStateOf<String?>(null) }
    var elegidas by remember { mutableStateOf(listOf<Long>()) }
    var copiando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val alcance = rememberCoroutineScope()
    val albumes = remember { Carpetas.leer(actividad) }
    val c = MaterialTheme.colorScheme

    LaunchedEffect(Unit) {
        val listo = withTimeoutOrNull(20_000) { TelegramAuth.estado.first { it is TelegramAuth.Estado.Listo } }
        val cliente = TelegramAuth.cliente
        val canal = if (listo != null && cliente != null) buscarCanalExistente(actividad, cliente) else null
        if (cliente == null || canal == null) {
            error = true
            fotos = emptyList()
            return@LaunchedEffect
        }
        val ocultas = Privada.leer(actividad)
        val basura = Papelera.estado.value.keys
        val lista = runCatching { cargarItems(canal, cliente) }.getOrNull()
        error = lista == null
        fotos = lista.orEmpty().filter { !it.esVideo && it.id !in ocultas && it.id !in basura }
    }

    fun listo() {
        val cliente = TelegramAuth.cliente ?: return
        val marcadas = elegidas.mapNotNull { id -> fotos?.firstOrNull { it.id == id } }
        copiando = true
        alcance.launch {
            val rutas = withContext(Dispatchers.IO) {
                val carpeta = File(actividad.cacheDir, "selector_widgets")
                carpeta.deleteRecursively()
                carpeta.mkdirs()
                Miniaturas.ultimoError = ""
                marcadas.mapNotNull { foto ->
                    runCatching {
                        val origen = Miniaturas.rutaArchivo(cliente, foto.archivoId) ?: return@mapNotNull null
                        val ext = foto.nombre.substringAfterLast('.', "jpg")
                        val copia = File(origen).copyTo(File(carpeta, "${foto.id}.$ext"), overwrite = true).absolutePath
                        // No se guarda también la descarga de Telegram (Gallery la vuelve a bajar si la abres)
                        cliente.deleteFile(fileId = foto.archivoId)
                        copia
                    }.onFailure { Miniaturas.ultimoError = "${it.javaClass.simpleName}: ${it.message}" }.getOrNull()
                }
            }
            if (rutas.size < marcadas.size) {
                android.widget.Toast.makeText(
                    actividad,
                    "No se cargaron ${marcadas.size - rutas.size}: ${Miniaturas.ultimoError}",
                    android.widget.Toast.LENGTH_LONG,
                ).show()
            }
            actividad.setResult(Activity.RESULT_OK, Intent().putStringArrayListExtra("rutas", ArrayList(rutas)))
            actividad.finish()
        }
    }

    val visibles = fotos.orEmpty().filter { album == null || it.id in albumes[album].orEmpty() }

    Column(Modifier.fillMaxSize().background(c.surface)) {
        BarraPantalla(
            titulo = txt(R.string.s_photos),
            alVolver = { actividad.finish() },
            scroll = TopAppBarDefaults.pinnedScrollBehavior(),
            acciones = {
                TextButton(onClick = {
                    actividad.setResult(Activity.RESULT_OK, Intent().putExtra("telefono", true))
                    actividad.finish()
                }) { Text(txt(R.string.s_widget_from_phone)) }
            },
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            (listOf<String?>(null) + albumes.keys).forEach { nombre ->
                FilterChip(
                    selected = album == nombre,
                    onClick = { album = nombre },
                    shape = CircleShape,
                    label = { Text(nombre ?: txt(R.string.s_all)) },
                )
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                fotos == null -> LoadingIndicator()
                error -> Text(txt(R.string.s_could_not_open_the_channel))
                else -> LazyVerticalGrid(
                    GridCells.Adaptive(104.dp),
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(visibles, key = { it.id }) { foto ->
                        val orden = elegidas.indexOf(foto.id)
                        Celda(foto, orden) {
                            if (!copiando) elegidas = if (orden >= 0) elegidas - foto.id else elegidas + foto.id
                        }
                    }
                }
            }
        }
        Button(
            onClick = { listo() },
            enabled = elegidas.isNotEmpty() && !copiando,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(52.dp),
        ) {
            if (copiando) LoadingIndicator(Modifier.size(32.dp))
            else Text(txt(R.string.s_widget_add_photos) + if (elegidas.isEmpty()) "" else " (${elegidas.size})")
        }
    }
}

@Composable
private fun Celda(foto: ItemGaleria, orden: Int, alTocar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var imagen by remember(foto.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(foto.id) {
        val cliente = TelegramAuth.cliente ?: return@LaunchedEffect
        imagen = Miniaturas.bitmap(cliente, foto.miniId ?: foto.archivoId, 320, true)
    }
    Box(
        Modifier.aspectRatio(1f).clip(RoundedCornerShape(if (orden >= 0) 28.dp else 16.dp))
            .background(c.surfaceContainerHigh).clickable(onClick = alTocar)
    ) {
        imagen?.let { Image(it.asImageBitmap(), foto.nombre, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        if (orden >= 0) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(8.dp).size(26.dp).background(c.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text("${orden + 1}", color = c.onPrimary, style = MaterialTheme.typography.labelMedium) }
        }
    }
}
