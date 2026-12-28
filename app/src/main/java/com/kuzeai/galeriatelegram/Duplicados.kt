package com.kuzeai.galeriatelegram

import android.content.Context
import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.g000sha256.tdl.TdlClient
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Archivos repetidos en el canal: primero se agrupan por tamaño y luego se confirma con el SHA-256
 * del archivo completo. El nombre no cuenta.
 */
internal object Duplicados {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("duplicados", Context.MODE_PRIVATE)

    /** Sube cuando se calcula una huella nueva, para actualizar los números en pantalla. */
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

/** Apartado de Duplicados dentro de Organizar: un resumen que se despliega al tocarlo. */
@Composable
internal fun SeccionDuplicados(
    grupos: List<List<ItemGaleria>>,
    pendientes: List<ItemGaleria>,
    avance: Pair<Int, Int>?,
    fallos: Int,
    abierta: Boolean,
    alAlternar: () -> Unit,
    alAnalizar: () -> Unit,
    alMover: () -> Unit,
    alAbrir: (List<ItemGaleria>, ItemGaleria) -> Unit
) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val copias = grupos.flatMap { it.drop(1) }
    fun peso(l: List<ItemGaleria>) = Formatter.formatShortFileSize(ctx, l.sumOf { it.tamano })
    val resumen = when {
        avance != null -> txt(R.string.s_dup_checking, avance.first + 1, avance.second)
        copias.isNotEmpty() -> txt(R.string.s_dup_summary, copias.size, peso(copias))
        pendientes.isNotEmpty() -> txt(R.string.s_dup_pending, pendientes.size, peso(pendientes))
        else -> txt(R.string.s_dup_none)
    }

    Surface(shape = RoundedCornerShape(28.dp), color = c.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable { alAlternar() }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconoSeccion(R.drawable.ic_duplicados)
                Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                    Text(txt(R.string.s_duplicates), style = MaterialTheme.typography.titleLarge)
                    Text(resumen, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                }
                Text(if (abierta) "▴" else "▾", style = MaterialTheme.typography.titleLarge, color = c.onSurfaceVariant)
            }
            if (abierta) {
                Column(
                    Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (avance != null) {
                        LinearProgressIndicator(progress = { avance.first.toFloat() / avance.second }, modifier = Modifier.fillMaxWidth())
                    } else {
                        if (pendientes.isNotEmpty()) {
                            if (copias.isNotEmpty()) Text(txt(R.string.s_dup_pending, pendientes.size, peso(pendientes)))
                            Button(onClick = alAnalizar) { Text(txt(R.string.s_dup_analyze)) }
                        }
                        if (copias.isNotEmpty()) {
                            Button(onClick = alMover) { Text(txt(R.string.s_dup_trash, copias.size, peso(copias))) }
                        }
                    }
                    if (fallos > 0) Text(txt(R.string.s_dup_failed, fallos), color = c.error)
                    if (grupos.isNotEmpty()) {
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(grupos, key = { it.first().id }) { g ->
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("${g.size} × ${Formatter.formatShortFileSize(ctx, g.first().tamano)}", style = MaterialTheme.typography.titleSmall)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(g, key = { it.id }) { e ->
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Box(Modifier.size(96.dp).clip(RoundedCornerShape(16.dp)).clickable { alAbrir(g, e) }) {
                                                    Miniatura(e, 256, true, Modifier.fillMaxSize())
                                                    if (e.esVideo) InsigniaVideo(Modifier.align(Alignment.BottomStart).padding(6.dp), 21.dp)
                                                }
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
            }
        }
    }
}
