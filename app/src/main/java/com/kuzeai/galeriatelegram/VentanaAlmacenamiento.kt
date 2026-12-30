@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Resumen de lo que hay en el canal de Telegram: cuántas fotos y videos, y cuánto pesa cada tipo. */
private class ResumenTelegram(val fotos: Int, val videos: Int, val pesoFotos: Long, val pesoVideos: Long, val pesados: List<ItemGaleria>)

/** Los conteos y el peso cuentan todo el canal; la lista de lo que más pesa NO incluye la carpeta privada ni la papelera. */
private fun resumir(lista: List<ItemGaleria>, visibles: List<ItemGaleria>): ResumenTelegram {
    var f = 0; var v = 0; var pf = 0L; var pv = 0L
    for (e in lista) {
        if (e.esVideo) { v++; pv += e.tamano } else { f++; pf += e.tamano }
    }
    return ResumenTelegram(f, v, pf, pv, visibles.filter { it.tamano > 0L }.sortedByDescending { it.tamano }.take(5))
}

/** Pantalla de Almacenamiento (se abre desde su burbuja de Álbumes): el teléfono y lo que hay en Telegram. */
@Composable
fun PantallaAlmacenamiento(
    elementos: List<ItemGaleria>?,
    visibles: List<ItemGaleria>?,
    alCargar: (List<ItemGaleria>) -> Unit,
    favoritos: Set<Long>,
    alFavorito: (ItemGaleria) -> Unit,
    albumes: Map<String, Set<Long>>,
    guardarAlbumes: (Map<String, Set<Long>>) -> Unit,
    alCerrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    BackHandler { alCerrar() }
    var datos by remember { mutableStateOf(Espacio.leer()) }
    var liberable by remember { mutableStateOf<Long?>(null) }
    val cambios = Liberar.cambios.intValue
    // Lo privado y la papelera no se suman en Fotos ni Videos: tienen su propia tarjeta. El total sí los incluye
    Papelera.iniciar(ctx)
    val papelera by Papelera.estado.collectAsState()
    val resumen = remember(elementos, visibles, papelera) {
        val aparte = Privada.leer(ctx) + papelera.keys
        resumir(elementos.orEmpty().filterNot { it.id in aparte }, visibles ?: emptyList())
    }
    var abierto by remember { mutableStateOf<ItemGaleria?>(null) }
    var navegables by remember { mutableStateOf<List<ItemGaleria>>(emptyList()) }

    LaunchedEffect(cambios) {
        datos = withContext(Dispatchers.IO) { Espacio.leer() }
        liberable = withContext(Dispatchers.IO) {
            if (!Liberar.puedeBorrar()) 0L
            else try { Liberar.buscar(ctx).sumOf { it.bytes } } catch (e: Exception) { 0L }
        }
    }

    val total = datos.total.coerceAtLeast(1L)
    val libre = datos.libre.coerceIn(0L, total)
    val usado = total - libre
    val lib = (liberable ?: 0L).coerceIn(0L, usado)
    val ocupado = usado - lib

    val resorte = spring<Float>(Spring.DampingRatioLowBouncy, Spring.StiffnessLow)
    val fOcupado by animateFloatAsState(ocupado.toFloat() / total, resorte, label = "ocupadoV")
    val fLiberable by animateFloatAsState(lib.toFloat() / total, resorte, label = "liberableV")

    val colorOcupado = c.primary
    val colorLiberable = c.tertiary
    val colorLibre = c.secondaryContainer
    val porcentaje = (usado * 100L / total).toInt()
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()

    Box(modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().fondoVivo().nestedScroll(scroll.nestedScrollConnection)) {
        BarraPantalla(titulo = txt(R.string.s_storage2), alVolver = alCerrar, scroll = scroll)
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // El teléfono
            Tarjeta(Modifier.aparece(0)) {
                Text(txt(R.string.s_this_phone), style = MaterialTheme.typography.titleMedium)
                Box(Modifier.size(200.dp).align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val grosor = 22.dp.toPx()
                        val tam = Size(size.width - grosor, size.height - grosor)
                        val esquina = Offset(grosor / 2f, grosor / 2f)
                        drawArc(colorLibre, 0f, 360f, false, esquina, tam, style = Stroke(grosor))
                        if (fOcupado > 0.002f) {
                            drawArc(colorOcupado, -90f, 360f * fOcupado, false, esquina, tam, style = Stroke(grosor))
                        }
                        if (fLiberable > 0.002f) {
                            drawArc(colorLiberable, -90f + 360f * fOcupado, 360f * fLiberable, false, esquina, tam, style = Stroke(grosor))
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$porcentaje%", style = MaterialTheme.typography.headlineLarge)
                        Text("usado", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FilaAlmacen(colorOcupado, txt(R.string.s_used), Formatter.formatShortFileSize(ctx, ocupado))
                    if (lib > 0L) FilaAlmacen(colorLiberable, txt(R.string.s_to_free_up2), Formatter.formatShortFileSize(ctx, lib))
                    FilaAlmacen(colorLibre, txt(R.string.s_available2), Formatter.formatShortFileSize(ctx, libre))
                    FilaAlmacen(Color.Transparent, txt(R.string.s_total), Formatter.formatShortFileSize(ctx, total))
                }
            }

            // Telegram: fotos y videos
            Tarjeta(Modifier.aparece(1)) {
                Text(txt(R.string.s_in_your_telegram_channel), style = MaterialTheme.typography.titleMedium)
                if (elementos == null) {
                    Text(txt(R.string.s_loading), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                } else {
                    val enPapelera = remember(elementos, papelera) { elementos.filter { it.id in papelera } }
                    val enPrivado = remember(elementos, papelera) {
                        val privados = Privada.leer(ctx)
                        elementos.filter { it.id in privados && it.id !in papelera }
                    }
                    val pesoPrivado = enPrivado.sumOf { it.tamano }
                    val pesoPapelera = enPapelera.sumOf { it.tamano }
                    val n = resumen.fotos + resumen.videos + enPrivado.size + enPapelera.size
                    val pesoTotal = resumen.pesoFotos + resumen.pesoVideos + pesoPrivado + pesoPapelera
                    Text(
                        if (pesoTotal > 0L) txt(R.string.s_0_files_1, n, Formatter.formatShortFileSize(ctx, pesoTotal)) else txt(R.string.s_0_files2, n),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    val usaPeso = resumen.pesoFotos > 0L && resumen.pesoVideos > 0L
                    val base = if (usaPeso) (resumen.pesoFotos + resumen.pesoVideos).toFloat() else (resumen.fotos + resumen.videos).toFloat().coerceAtLeast(1f)
                    val parteFotos = (if (usaPeso) resumen.pesoFotos.toFloat() else resumen.fotos.toFloat()) / base
                    val animada by animateFloatAsState(parteFotos, resorte, label = "parteFotos")
                    Row(Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(14.dp)).background(c.tertiary)) {
                        Box(Modifier.fillMaxHeight().weight(animada.coerceIn(0.001f, 0.999f)).background(c.primary))
                        Box(Modifier.fillMaxHeight().weight((1f - animada).coerceIn(0.001f, 0.999f)))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        DatoTipo(Modifier.weight(1f), c.primary, R.drawable.ic_galeria, txt(R.string.s_photos), resumen.fotos,
                            if (resumen.pesoFotos > 0L) Formatter.formatShortFileSize(ctx, resumen.pesoFotos) else null)
                        DatoTipo(Modifier.weight(1f), c.tertiary, R.drawable.ic_play, txt(R.string.s_videos), resumen.videos,
                            if (resumen.pesoVideos > 0L) Formatter.formatShortFileSize(ctx, resumen.pesoVideos) else null)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        DatoTipo(Modifier.weight(1f), c.secondary, R.drawable.ic_candado, txt(R.string.s_private_photos), enPrivado.size,
                            if (pesoPrivado > 0L) Formatter.formatShortFileSize(ctx, pesoPrivado) else null)
                        DatoTipo(Modifier.weight(1f), c.error, R.drawable.ic_borrar, txt(R.string.s_trash), enPapelera.size,
                            if (pesoPapelera > 0L) Formatter.formatShortFileSize(ctx, pesoPapelera) else null)
                    }
                }
            }

            // Lo que más pesa
            if (resumen.pesados.isNotEmpty()) {
                Tarjeta(Modifier.aparece(2)) {
                    Text(txt(R.string.s_largest_items), style = MaterialTheme.typography.titleMedium)
                    val maximo = resumen.pesados.first().tamano.toFloat().coerceAtLeast(1f)
                    resumen.pesados.forEach { e ->
                        val frac by animateFloatAsState(e.tamano / maximo, resorte, label = "pesado")
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                .clickable { navegables = resumen.pesados; abierto = e },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(Modifier.size(56.dp)) {
                                Miniatura(e, 256, true, Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)))
                                if (e.esVideo) {
                                    Icon(
                                        pintor(R.drawable.ic_play), null,
                                        Modifier.align(Alignment.BottomStart).padding(3.dp).size(18.dp)
                                            .background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(3.dp),
                                        tint = Color.White
                                    )
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        e.nombre, style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Text(Formatter.formatShortFileSize(ctx, e.tamano), style = MaterialTheme.typography.labelLarge)
                                }
                                Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(c.secondaryContainer)) {
                                    Box(
                                        Modifier.fillMaxHeight().fillMaxWidth(frac.coerceIn(0.02f, 1f)).clip(CircleShape)
                                            .background(if (e.esVideo) c.tertiary else c.primary)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Herramientas
            Tarjeta(Modifier.aparece(3)) {
                BotonLimpiar()
                PanelLiberar()
            }
            Tarjeta(Modifier.aparece(4)) {
                Text(txt(R.string.s_device_folders), style = MaterialTheme.typography.titleMedium)
                PanelCarpetas()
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
                alCargar((visibles ?: emptyList()).filter { it.id != borrado.id })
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
}

@Composable
private fun Tarjeta(modifier: Modifier = Modifier, contenido: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = contenido)
    }
}

@Composable
private fun DatoTipo(modifier: Modifier, color: Color, icono: Int, titulo: String, cantidad: Int, peso: String?) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(36.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
                Icon(pintor(icono), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.surface)
            }
            Text("$cantidad", style = MaterialTheme.typography.headlineMedium)
            Text(titulo, style = MaterialTheme.typography.bodyMedium)
            if (peso != null) Text(peso, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FilaAlmacen(color: Color, titulo: String, valor: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(14.dp).background(color, CircleShape))
        Text(titulo, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(start = 12.dp))
        Text(valor, style = MaterialTheme.typography.titleMedium)
    }
}
