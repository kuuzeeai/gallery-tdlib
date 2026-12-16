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
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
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
        !prefs(ctx).getBoolean("permisos_pasos", false) &&
            !(fotos(ctx) && avisos(ctx) && bateria(ctx) && Automatico.activo(ctx))

    fun marcarVisto(ctx: Context) = prefs(ctx).edit().putBoolean("permisos_pasos", true).apply()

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

private enum class Paso { FOTOS, AVISOS, BATERIA, INICIO, AUTO }

/** Tras iniciar sesión: una hoja por cada permiso que falte y al final la subida automática. */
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
    var inicioAbierto by remember { mutableStateOf(false) }
    val pedirFotos = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        fotosNegado = !Permisos.fotos(ctx)
        revision++
    }
    val pedirAvisos = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        avisosNegado = !it
        revision++
    }

    // La lista se fija al entrar: solo lo que falta
    val pasos = remember {
        buildList {
            if (!Permisos.fotos(ctx)) add(Paso.FOTOS)
            if (!Permisos.avisos(ctx)) add(Paso.AVISOS)
            if (!Permisos.bateria(ctx)) add(Paso.BATERIA)
            if (Permisos.esXiaomi) add(Paso.INICIO)
            if (!Automatico.activo(ctx)) add(Paso.AUTO)
        }
    }
    var i by remember { mutableIntStateOf(0) }
    val paso = pasos.getOrNull(i)
    if (paso == null) {
        LaunchedEffect(Unit) { alCerrar() }
        return
    }
    val siguiente = { if (i < pasos.lastIndex) i++ else alCerrar() }
    val dado = when (paso) {
        Paso.FOTOS -> fotos
        Paso.AVISOS -> avisos
        Paso.BATERIA -> bateria
        else -> false
    }
    // Al conceder, pasa sola a la hoja siguiente
    LaunchedEffect(revision) { if (dado) siguiente() }
    BackHandler { if (i > 0) i-- else alCerrar() }

    val pedirLasFotos = {
        if (fotosNegado) Permisos.abrirAjustesApp(ctx) else pedirFotos.launch(Permisos.deFotos)
    }

    Column(Modifier.fillMaxSize().fondoVivo().pointerInput(Unit) {}.statusBarsPadding().navigationBarsPadding()) {
        Text(
            "Paso ${i + 1} de ${pasos.size}", style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp)
        )
        Box(Modifier.weight(1f)) {
            when (paso) {
                Paso.FOTOS -> PaginaTexto(
                    R.drawable.ic_galeria, MaterialShapes.Sunny.toShape(),
                    "Tus fotos y videos", "Para mostrarlos y subirlos. Elige «Permitir todo»."
                )
                Paso.AVISOS -> PaginaTexto(
                    R.drawable.ic_check, MaterialShapes.Cookie9Sided.toShape(),
                    "Notificaciones", "Para que veas el avance de las subidas."
                )
                Paso.BATERIA -> PaginaTexto(
                    R.drawable.ic_play, MaterialShapes.Cookie12Sided.toShape(),
                    "Batería sin restricciones", "Para que Android no cierre la app mientras sube en segundo plano."
                )
                Paso.INICIO -> PaginaTexto(
                    R.drawable.ic_candado, MaterialShapes.Sunny.toShape(),
                    "Inicio automático", "En Xiaomi y Redmi actívalo para Gallery; la app no puede hacerlo sola."
                )
                Paso.AUTO -> PaginaTexto(
                    R.drawable.ic_nube, MaterialShapes.Cookie9Sided.toShape(),
                    "Subida automática",
                    if (fotos) "Tus fotos y videos se suben solos a tu canal, solo con Wi-Fi. Puedes cambiarlo en Ajustes."
                    else "Primero necesita permiso para ver tus fotos y videos."
                )
            }
        }
        val texto = when (paso) {
            Paso.FOTOS -> if (dado) "Siguiente" else if (fotosNegado) "Abrir ajustes" else "Permitir"
            Paso.AVISOS -> if (dado) "Siguiente" else if (avisosNegado || Build.VERSION.SDK_INT < 33) "Abrir ajustes" else "Permitir"
            Paso.BATERIA -> if (dado) "Siguiente" else "Permitir"
            Paso.INICIO -> if (inicioAbierto) "Siguiente" else "Abrir ajustes"
            Paso.AUTO -> if (fotos) "Activar subida automática" else "Permitir fotos"
        }
        Button(
            onClick = {
                when {
                    dado -> siguiente()
                    paso == Paso.FOTOS -> pedirLasFotos()
                    paso == Paso.AVISOS ->
                        if (avisosNegado || Build.VERSION.SDK_INT < 33) Permisos.abrirAjustesApp(ctx)
                        else pedirAvisos.launch(Manifest.permission.POST_NOTIFICATIONS)
                    paso == Paso.BATERIA -> Permisos.pedirBateria(ctx)
                    paso == Paso.INICIO ->
                        if (inicioAbierto) siguiente()
                        else { inicioAbierto = true; Permisos.abrirInicioAutomatico(ctx) }
                    !fotos -> pedirLasFotos()
                    else -> { Automatico.activar(ctx, true); alCerrar() }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(56.dp)
        ) { Text(texto, style = MaterialTheme.typography.titleMedium) }
        TextButton(
            onClick = { siguiente() },
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp)
        ) { Text("Ahora no") }
    }
}
