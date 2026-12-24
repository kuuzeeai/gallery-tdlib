package com.kuzeai.galeriatelegram

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object BorradoAuto {
    private var ultimoIntento: List<Uri> = emptyList()

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("borrado_auto", Context.MODE_PRIVATE)

    fun permitido(ctx: Context): Boolean = Build.VERSION.SDK_INT >= 31 && MediaStore.canManageMedia(ctx)

    fun activo(ctx: Context): Boolean = prefs(ctx).getBoolean("activo", false) && permitido(ctx)

    fun activar(ctx: Context, si: Boolean) {
        prefs(ctx).edit().putBoolean("activo", si).apply()
        if (si && Build.VERSION.SDK_INT >= 31 && !MediaStore.canManageMedia(ctx)) {
            ctx.startActivity(
                Intent(Settings.ACTION_REQUEST_MANAGE_MEDIA, Uri.parse("package:" + ctx.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /** Subidos que siguen en el teléfono, sin los que se bajaron de Telegram. */
    fun pendientes(ctx: Context): List<Candidato> {
        val f = File(ctx.filesDir, "descargados.txt")
        val bajados = if (f.exists()) f.readLines().mapNotNull { it.toLongOrNull() }.toHashSet() else hashSetOf()
        return Liberar.buscar(ctx).filter { it.uri.lastPathSegment?.toLongOrNull() !in bajados }.take(Liberar.TANDA)
    }

    /**
     * Con Activity borra al instante. Sin ella (segundo plano) lo intenta; si Android lo bloquea,
     * los archivos siguen ahí y se borran al volver a entrar.
     */
    fun ejecutar(ctx: Context) {
        val app = ctx.applicationContext
        if (!activo(app)) return
        Thread {
            try {
                val uris = pendientes(app).map { it.uri }
                if (uris.isEmpty() || Build.VERSION.SDK_INT < 31) return@Thread
                val pi = MediaStore.createDeleteRequest(app.contentResolver, uris)
                if (ctx is Activity) {
                    if (uris == ultimoIntento) return@Thread
                    ultimoIntento = uris
                    ctx.runOnUiThread { ctx.startIntentSenderForResult(pi.intentSender, 0, null, 0, 0, 0) }
                } else if (Build.VERSION.SDK_INT >= 34) {
                    val op = ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                    pi.send(app, 0, null, null, null, null, op.toBundle())
                } else {
                    pi.send()
                }
            } catch (_: Exception) {
            }
        }.start()
    }
}

@Composable
fun InterruptorBorrado() {
    if (Build.VERSION.SDK_INT < 31) return
    val ctx = LocalContext.current
    val dueno = LocalLifecycleOwner.current
    var activo by remember { mutableStateOf(BorradoAuto.activo(ctx)) }
    DisposableEffect(dueno) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) activo = BorradoAuto.activo(ctx) }
        dueno.lifecycle.addObserver(o)
        onDispose { dueno.lifecycle.removeObserver(o) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            txt(R.string.s_auto_delete_uploaded),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = activo,
            onCheckedChange = {
                BorradoAuto.activar(ctx, it)
                activo = BorradoAuto.activo(ctx)
                Liberar.cambios.intValue++
                if (activo) BorradoAuto.ejecutar(ctx)
            }
        )
    }
    Text(txt(R.string.s_auto_delete_note), style = MaterialTheme.typography.bodySmall)
}

/** Burbuja para borrar lo ya subido cuando el borrado automático está apagado. */
@Composable
fun BurbujaBorrar(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val dueno = LocalLifecycleOwner.current
    var revision by remember { mutableIntStateOf(0) }
    var lista by remember { mutableStateOf<List<Candidato>>(emptyList()) }
    var confirmar by remember { mutableStateOf(false) }
    val subida by Subidor.progreso.collectAsState()
    DisposableEffect(dueno) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) revision++ }
        dueno.lifecycle.addObserver(o)
        onDispose { dueno.lifecycle.removeObserver(o) }
    }
    LaunchedEffect(revision, subida.corriendo, Liberar.cambios.intValue) {
        lista = withContext(Dispatchers.IO) {
            if (!Liberar.puedeBorrar() || BorradoAuto.activo(ctx)) emptyList() else BorradoAuto.pendientes(ctx)
        }
    }
    val lanzador = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        Liberar.cambios.intValue++
    }
    fun borrar() {
        val pi = Liberar.pedirBorrado(ctx, lista) ?: return
        lanzador.launch(IntentSenderRequest.Builder(pi.intentSender).build())
    }
    if (lista.isEmpty()) return
    Surface(
        // Con el permiso concedido Android no pregunta: se confirma aquí
        onClick = { if (BorradoAuto.permitido(ctx)) confirmar = true else borrar() },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        shadowElevation = 4.dp,
        modifier = modifier
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(pintor(R.drawable.ic_borrar), null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(txt(R.string.s_delete_uploaded, lista.size), style = MaterialTheme.typography.labelLarge)
        }
    }
    if (confirmar) {
        DialogoApp(
            onDismissRequest = { confirmar = false },
            title = { Text(txt(R.string.s_free_up_space)) },
            text = { Text(txt(R.string.s_confirm_delete_uploaded, lista.size)) },
            confirmButton = { TextButton(onClick = { confirmar = false; borrar() }) { Text(txt(R.string.s_delete2)) } },
            dismissButton = { TextButton(onClick = { confirmar = false }) { Text(txt(R.string.s_cancel)) } }
        )
    }
}
