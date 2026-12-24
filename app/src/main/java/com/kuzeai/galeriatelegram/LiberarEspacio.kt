package com.kuzeai.galeriatelegram

import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class Candidato(val uri: Uri, val bytes: Long)

object Liberar {
    const val TANDA = 300

    /** Sube cuando cambia el espacio (borrado o limpieza) para que la barra se actualice. */
    val cambios = androidx.compose.runtime.mutableIntStateOf(0)

    private fun idsSubidos(ctx: Context): Set<Long> {
        val f = File(ctx.filesDir, "subidos.txt")
        if (!f.exists()) return emptySet()
        return f.readLines().mapNotNull { it.trim().toLongOrNull() }.toHashSet() - Respaldo.protegidos(ctx)
    }

    fun buscar(ctx: Context): List<Candidato> {
        val ids = idsSubidos(ctx)
        if (ids.isEmpty()) return emptyList()
        val lista = ArrayList<Candidato>()
        val base = MediaStore.Files.getContentUri("external")
        val imgs = MediaStore.Images.Media.getContentUri("external")
        val vids = MediaStore.Video.Media.getContentUri("external")
        val proyeccion = arrayOf(FileColumns._ID, FileColumns.SIZE, FileColumns.MEDIA_TYPE)
        val filtro = "${FileColumns.MEDIA_TYPE} IN (${FileColumns.MEDIA_TYPE_IMAGE}, ${FileColumns.MEDIA_TYPE_VIDEO})"
        ctx.contentResolver.query(base, proyeccion, filtro, null, null)?.use { c ->
            val iId = c.getColumnIndexOrThrow(FileColumns._ID)
            val iTam = c.getColumnIndexOrThrow(FileColumns.SIZE)
            val iTipo = c.getColumnIndexOrThrow(FileColumns.MEDIA_TYPE)
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                if (id !in ids) continue
                val raiz = if (c.getInt(iTipo) == FileColumns.MEDIA_TYPE_VIDEO) vids else imgs
                lista.add(Candidato(ContentUris.withAppendedId(raiz, id), c.getLong(iTam)))
            }
        }
        return lista
    }

    fun puedeBorrar(): Boolean = Build.VERSION.SDK_INT >= 30

    fun pedirBorrado(ctx: Context, lote: List<Candidato>): android.app.PendingIntent? {
        if (Build.VERSION.SDK_INT < 30) return null
        return MediaStore.createDeleteRequest(ctx.contentResolver, lote.map { it.uri })
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PanelLiberar() {
    val ctx = LocalContext.current
    val alcance = rememberCoroutineScope()
    var buscando by remember { mutableStateOf(false) }
    var lista by remember { mutableStateOf<List<Candidato>?>(null) }
    var lote by remember { mutableStateOf<List<Candidato>>(emptyList()) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    val lanzador = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { r ->
        mensaje = if (r.resultCode == Activity.RESULT_OK) {
            txt(R.string.s_done_freed) + Formatter.formatShortFileSize(ctx, lote.sumOf { it.bytes }) +
                " (" + lote.size + txt(R.string.s_files_if_there_are_more_tap)
        } else txt(R.string.s_nothing_was_deleted)
        Liberar.cambios.intValue++
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        InterruptorBorrado()
        FilledTonalButton(
            onClick = {
                if (!Liberar.puedeBorrar()) {
                    mensaje = txt(R.string.s_this_feature_needs_android_1)
                } else {
                    buscando = true
                    mensaje = null
                    alcance.launch {
                        val r = withContext(Dispatchers.IO) { Liberar.buscar(ctx) }
                        buscando = false
                        if (r.isEmpty()) mensaje = txt(R.string.s_there_are_no_uploaded_files) else lista = r
                    }
                }
            },
            enabled = !buscando,
            shapes = androidx.compose.material3.ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().height(androidx.compose.material3.ButtonDefaults.MediumContainerHeight)
        ) { Text(if (buscando) txt(R.string.s_searching) else txt(R.string.s_free_up_space2)) }
        Text(
            mensaje ?: txt(R.string.s_deletes_from_the_phone_only),
            style = MaterialTheme.typography.bodyMedium
        )
    }
    val pendientes = lista
    if (pendientes != null) {
        val tanda = pendientes.take(Liberar.TANDA)
        DialogoApp(
            onDismissRequest = { lista = null },
            title = { Text(txt(R.string.s_free_up_space)) },
            text = {
                Text(
                    txt(R.string.s_these_will_be_deleted_from_y) + tanda.size + txt(R.string.s_files) +
                        Formatter.formatShortFileSize(ctx, tanda.sumOf { it.bytes }) +
                        txt(R.string.s_already_saved_in_telegram) +
                        txt(R.string.s_deleting_from_the_phone_is_p) +
                        txt(R.string.s_if_any_is_no_longer_in_your) +
                        txt(R.string.s_there_are) + pendientes.size + txt(R.string.s_in_total_they_are_deleted_in) + Liberar.TANDA + "."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    lista = null
                    lote = tanda
                    val pi = Liberar.pedirBorrado(ctx, tanda)
                    if (pi != null) lanzador.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                }) { Text(txt(R.string.s_delete2)) }
            },
            dismissButton = { TextButton(onClick = { lista = null }) { Text(txt(R.string.s_cancel)) } }
        )
    }
}
