package com.kuzeai.galeriatelegram

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

internal object Permisos {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)

    val deFotos: Array<String> =
        if (Build.VERSION.SDK_INT >= 33) {
            arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    fun fotos(ctx: Context) = deFotos.all {
        ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED
    }

    fun avisos(ctx: Context) = NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    fun bateria(ctx: Context) =
        ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

    val esXiaomi = Build.MANUFACTURER.lowercase() in listOf("xiaomi", "redmi", "poco")

    fun porPedir(ctx: Context) =
        !prefs(ctx).getBoolean("permisos_visto", false) && !(fotos(ctx) && avisos(ctx) && bateria(ctx))

    fun marcarVisto(ctx: Context) = prefs(ctx).edit().putBoolean("permisos_visto", true).apply()

    private fun abrir(ctx: Context, intent: Intent): Boolean =
        runCatching { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

    fun abrirAjustesApp(ctx: Context) {
        abrir(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
    }

    fun pedirBateria(ctx: Context) {
        val pedido = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${ctx.packageName}")
        )
        if (!abrir(ctx, pedido)) abrirAjustesApp(ctx)
    }

    /** MIUI/HyperOS: no se puede saber si está activo, solo abrir su pantalla. */
    fun abrirInicioAutomatico(ctx: Context) {
        val pantalla = Intent().setComponent(
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
        )
        if (!abrir(ctx, pantalla)) abrirAjustesApp(ctx)
    }
}

/** Un permiso por bloque, cada uno con su motivo y su botón. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PantallaPermisos(alCerrar: () -> Unit) {
    val ctx = LocalContext.current
    val actividad = LocalActivity.current as ComponentActivity
    // Al volver de un diálogo o de los ajustes del sistema se revisa todo otra vez
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(actividad) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) revision++ }
        actividad.lifecycle.addObserver(o)
        onDispose { actividad.lifecycle.removeObserver(o) }
    }
    val fotos = remember(revision) { Permisos.fotos(ctx) }
    val avisos = remember(revision) { Permisos.avisos(ctx) }
    val bateria = remember(revision) { Permisos.bateria(ctx) }

    // Si el sistema ya no muestra el diálogo, el botón lleva a los ajustes de la app
    var fotosNegado by remember { mutableStateOf(false) }
    var avisosNegado by remember { mutableStateOf(false) }
    val pedirFotos = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        fotosNegado = !Permisos.fotos(ctx)
        revision++
    }
    val pedirAvisos = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        avisosNegado = !it
        revision++
    }

    PantallaAjuste(
        titulo = "Permisos", subtitulo = "Para que el respaldo no se detenga",
        icono = R.drawable.ic_check, forma = MaterialShapes.Sunny.toShape(), alCerrar = alCerrar
    ) {
        SeccionAjuste("Fotos y videos", 0) {
            Permiso("Para mostrar y subir tu galería. Elige «Permitir todo».", fotos, if (fotosNegado) "Abrir ajustes" else "Permitir") {
                if (fotosNegado) Permisos.abrirAjustesApp(ctx) else pedirFotos.launch(Permisos.deFotos)
            }
        }
        SeccionAjuste("Notificaciones", 1) {
            Permiso("Para ver el avance de las subidas.", avisos, if (avisosNegado || Build.VERSION.SDK_INT < 33) "Abrir ajustes" else "Permitir") {
                if (avisosNegado || Build.VERSION.SDK_INT < 33) Permisos.abrirAjustesApp(ctx)
                else pedirAvisos.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        SeccionAjuste("Batería sin restricciones", 2) {
            Permiso("Para que Android no cierre la app mientras sube en segundo plano.", bateria, "Permitir") {
                Permisos.pedirBateria(ctx)
            }
        }
        if (Permisos.esXiaomi) {
            SeccionAjuste("Inicio automático", 3) {
                Text("En Xiaomi y Redmi actívalo para Gallery; la app no puede hacerlo sola.")
                OutlinedButton(onClick = { Permisos.abrirInicioAutomatico(ctx) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Abrir")
                }
            }
        }
        Button(onClick = alCerrar, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(if (fotos && avisos && bateria) "Listo" else "Ahora no", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun Permiso(motivo: String, dado: Boolean, boton: String, alPedir: () -> Unit) {
    Text(motivo, style = MaterialTheme.typography.bodyLarge)
    Button(onClick = alPedir, enabled = !dado, modifier = Modifier.fillMaxWidth()) {
        Text(if (dado) "Concedido ✓" else boton)
    }
}
