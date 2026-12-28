package com.kuzeai.galeriatelegram

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.mediarouter.media.MediaRouter
import android.widget.Toast
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionProvider

/** Opciones de Google Cast: receptor genérico de Google (reproduce cualquier video por URL). */
class CastOptionsProvider : OptionsProvider {
    override fun getCastOptions(context: Context): CastOptions =
        CastOptions.Builder()
            .setReceiverApplicationId(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID)
            .setCastMediaOptions(
                com.google.android.gms.cast.framework.media.CastMediaOptions.Builder()
                    .setNotificationOptions(
                        com.google.android.gms.cast.framework.media.NotificationOptions.Builder()
                            .setActions(
                                listOf(
                                    com.google.android.gms.cast.framework.media.MediaIntentReceiver.ACTION_REWIND,
                                    com.google.android.gms.cast.framework.media.MediaIntentReceiver.ACTION_TOGGLE_PLAYBACK,
                                    com.google.android.gms.cast.framework.media.MediaIntentReceiver.ACTION_FORWARD,
                                    com.google.android.gms.cast.framework.media.MediaIntentReceiver.ACTION_STOP_CASTING
                                ),
                                intArrayOf(0, 1, 2)
                            )
                            .setSkipStepMs(15_000L)
                            .build()
                    )
                    .build()
            )
            .build()

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null
}

/** Manda el video a la TV con la sesión de Cast activa. */
internal object Tv {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile var pendiente: ItemGaleria? = null
    @Volatile var pendienteMs: Long = 0L
    private var wifi: android.net.wifi.WifiManager.WifiLock? = null
    private var cpu: android.os.PowerManager.WakeLock? = null

    /** Mientras se transmite: Wi-Fi y CPU despiertos aunque se apague la pantalla. */
    @Synchronized
    internal fun mantener(app: Context) {
        try {
            if (wifi == null) {
                val wm = app.getSystemService(Context.WIFI_SERVICE) as android.net.wifi.WifiManager
                wifi = wm.createWifiLock(android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF, "galeria:tv")
            }
            if (wifi?.isHeld == false) wifi?.acquire()
            if (cpu == null) {
                val pm = app.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
                cpu = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "galeria:tv")
            }
            if (cpu?.isHeld == false) cpu?.acquire(4 * 60 * 60 * 1000L)
        } catch (e: Exception) { log("mantener(): $e") }
    }

    @Synchronized
    internal fun soltar() {
        try { if (wifi?.isHeld == true) wifi?.release() } catch (_: Exception) { }
        try { if (cpu?.isHeld == true) cpu?.release() } catch (_: Exception) { }
    }
    private var escuchando = false
    private val registro = StringBuilder()

    var fallo by mutableStateOf(false)

    fun log(m: String) {
        if ("ABORTADO" in m || "fallo al iniciar" in m || "ok=false" in m) fallo = true
        else if (m.startsWith("tocada TV") || m.startsWith("dlna enviar")) fallo = false
        synchronized(registro) {
            registro.append(java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())).append(' ').append(m).append('\n')
            if (registro.length > 6000) registro.delete(0, registro.length - 4000)
        }
    }

    fun diagnostico(): String = synchronized(registro) { registro.toString().ifBlank { "(sin eventos)" } }

    fun sesion(ctx: Context): CastSession? = try {
        @Suppress("DEPRECATION")
        CastContext.getSharedInstance(ctx).sessionManager.currentCastSession
    } catch (e: Exception) { log("sesion(): " + e); null }

    @Synchronized
    fun escuchar(ctx: Context) {
        if (escuchando) return
        try {
            @Suppress("DEPRECATION")
            val sm = CastContext.getSharedInstance(ctx).sessionManager
            val app = ctx.applicationContext
            sm.addSessionManagerListener(object : SessionManagerListener<CastSession> {
                override fun onSessionStarted(s: CastSession, id: String) { log("sesion iniciada"); pendiente?.let { cargar(app, it, pendienteMs) } }
                override fun onSessionResumed(s: CastSession, w: Boolean) { log("sesion reanudada"); pendiente?.let { cargar(app, it, pendienteMs) } }
                override fun onSessionStarting(s: CastSession) { log("sesion iniciando") }
                override fun onSessionStartFailed(s: CastSession, e: Int) {
                    log("sesion fallo al iniciar, codigo $e")
                    Toast.makeText(app, txt(R.string.s_tv_no_connect, e), Toast.LENGTH_LONG).show()
                }
                override fun onSessionEnding(s: CastSession) { log("sesion terminando") }
                override fun onSessionEnded(s: CastSession, e: Int) { log("sesion terminada, codigo $e"); if (Dlna.actual == null) soltar() }
                override fun onSessionResuming(s: CastSession, id: String) { log("sesion reanudando") }
                override fun onSessionResumeFailed(s: CastSession, e: Int) { log("sesion fallo al reanudar, codigo $e") }
                override fun onSessionSuspended(s: CastSession, r: Int) { log("sesion suspendida, razon $r") }
            }, CastSession::class.java)
            escuchando = true
        } catch (e: Exception) { log("escuchar(): " + e) }
    }

    fun cargar(ctx: Context, item: ItemGaleria, posMs: Long = 0L) {
        val app = ctx.applicationContext
        alcance.launch {
            log("cargar: ${item.nombre} partes=${item.partes?.size ?: 0}")
            val c = TelegramAuth.cliente
            val url = try { if (c != null) Streaming.urlTv(c, item) else null } catch (e: Exception) { log("urlTv: " + e); null }
            log("url=" + (url ?: "null (sin Wi-Fi o sin Telegram)"))
            var remoto: com.google.android.gms.cast.framework.media.RemoteMediaClient? = null
            for (i in 1..16) {
                val par = withContext(Dispatchers.Main) {
                    val ss = sesion(app)
                    Triple(ss?.remoteMediaClient, ss != null, ss?.isConnected)
                }
                remoto = par.first
                if (i == 1 || remoto != null) log("intento $i: sesion=${par.second} conectada=${par.third} control=${remoto != null}")
                if (remoto != null && par.third == true) break
                remoto = null
                delay(500)
            }
            withContext(Dispatchers.Main) {
                if (remoto == null || url == null) {
                    val msg = txt(if (url == null) R.string.s_tv_no_prepare else R.string.s_tv_no_link)
                    log("ABORTADO: $msg")
                    Toast.makeText(app, txt(R.string.s_tv_see_diag, msg), Toast.LENGTH_LONG).show()
                    return@withContext
                }
                val meta = MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply { putString(MediaMetadata.KEY_TITLE, item.nombre) }
                val info = MediaInfo.Builder(url)
                    .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
                    .setContentType("video/mp4")
                    .setMetadata(meta)
                    .build()
                Toast.makeText(app, txt(R.string.s_tv_sending), Toast.LENGTH_SHORT).show()
                mantener(app)
                remoto.load(MediaLoadRequestData.Builder().setMediaInfo(info).setAutoplay(true).setCurrentTime(posMs).build())
                    .setResultCallback { r ->
                        log("load resultado: codigo=${r.status.statusCode} ok=${r.status.isSuccess} msg=${r.status.statusMessage}")
                        if (!r.status.isSuccess) Toast.makeText(app, txt(R.string.s_tv_fail_code, r.status.statusCode), Toast.LENGTH_LONG).show()
                    }
            }
        }
    }

    fun dejar(ctx: Context) {
        log("dejar()")
        try {
            @Suppress("DEPRECATION")
            CastContext.getSharedInstance(ctx).sessionManager.endCurrentSession(true)
        } catch (_: Exception) { }
    }
}

/** Lista propia de TVs (el diálogo de Google no funciona con el tema translúcido de la app). */
@Composable
internal fun DialogoTransmitir(item: ItemGaleria, video: ControlVideo?, alCerrar: () -> Unit) {
    val ctx = LocalContext.current
    val cast = remember {
        try {
            @Suppress("DEPRECATION")
            CastContext.getSharedInstance(ctx)
        } catch (e: Exception) { null }
    }
    val router = remember { MediaRouter.getInstance(ctx) }
    remember { Tv.escuchar(ctx); 0 }
    val conectada = Tv.sesion(ctx)
    var rutas by remember { mutableStateOf(emptyList<MediaRouter.RouteInfo>()) }
    DisposableEffect(cast) {
        val sel = cast?.mergedSelector
        if (sel == null) {
            onDispose { }
        } else {
            fun refrescar() {
                rutas = router.routes.filter { !it.isDefaultOrBluetooth && it.matchesSelector(sel) }
            }
            val cb = object : MediaRouter.Callback() {
                override fun onRouteAdded(r: MediaRouter, ro: MediaRouter.RouteInfo) = refrescar()
                override fun onRouteRemoved(r: MediaRouter, ro: MediaRouter.RouteInfo) = refrescar()
                override fun onRouteChanged(r: MediaRouter, ro: MediaRouter.RouteInfo) = refrescar()
            }
            router.addCallback(sel, cb, MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY)
            refrescar()
            onDispose { router.removeCallback(cb) }
        }
    }
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(txt(R.string.s_tv_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val rc = conectada?.remoteMediaClient
                if (rc != null && conectada.isConnected) {
                    Row {
                        TextButton(onClick = { rc.seek(com.google.android.gms.cast.MediaSeekOptions.Builder().setPosition((rc.approximateStreamPosition - 15_000L).coerceAtLeast(0L)).build()) }) { Text("−15 s") }
                        TextButton(onClick = { rc.togglePlayback() }) { Text(txt(R.string.s_tv_play)) }
                        TextButton(onClick = { rc.seek(com.google.android.gms.cast.MediaSeekOptions.Builder().setPosition(rc.approximateStreamPosition + 15_000L).build()) }) { Text("+15 s") }
                    }
                }
                if (cast == null) Text(txt(R.string.s_tv_unavailable))
                else if (rutas.isEmpty()) Text(txt(R.string.s_tv_searching))
                else rutas.forEach { r ->
                    TextButton(onClick = {
                        if (Dlna.actual != null) Dlna.mando("detener")
                        Tv.pendiente = item
                        Tv.pendienteMs = (video?.currentPosition ?: 0).toLong()
                        try { video?.pause() } catch (_: Exception) { }
                        Tv.log("tocada TV '${r.name}' conectada=${conectada != null}")
                        val viva = conectada != null && conectada.isConnected && conectada.remoteMediaClient != null
                        if (viva && (router.selectedRoute.id == r.id || conectada?.castDevice?.friendlyName == r.name)) Tv.cargar(ctx, item, Tv.pendienteMs)
                        else if (conectada != null) {
                            // Sesión vieja o a medias: se cierra y se vuelve a conectar desde cero
                            Tv.dejar(ctx)
                            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ r.select() }, 1000)
                        } else r.select()
                        alCerrar()
                    }) { Text(r.name) }
                }
                SeccionDlna(item, video, alCerrar)
            }
        },
        confirmButton = {
            Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                if (Tv.fallo) TextButton(onClick = {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("diagnostico", Tv.diagnostico()))
                    android.widget.Toast.makeText(ctx, txt(R.string.s_tv_copied), android.widget.Toast.LENGTH_SHORT).show()
                }) { Text(txt(R.string.s_tv_copy)) }
                if (Tv.fallo) TextButton(onClick = { ReporteError.abrir(ctx) }) { Text(txt(R.string.s_tv_report)) }
                TextButton(onClick = alCerrar) { Text(txt(R.string.s_tv_close)) }
            }
        },
        dismissButton = if (conectada != null) {
            { TextButton(onClick = { Tv.dejar(ctx); alCerrar() }) { Text(txt(R.string.s_tv_disconnect)) } }
        } else null
    )
}
