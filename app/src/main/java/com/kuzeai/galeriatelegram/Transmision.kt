package com.kuzeai.galeriatelegram

import android.content.Context
import androidx.compose.foundation.layout.Column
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
            .build()

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null
}

/** Manda el video a la TV con la sesión de Cast activa. */
internal object Tv {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile var pendiente: ItemGaleria? = null
    private var escuchando = false

    fun sesion(ctx: Context): CastSession? = try {
        @Suppress("DEPRECATION")
        CastContext.getSharedInstance(ctx).sessionManager.currentCastSession
    } catch (_: Exception) { null }

    @Synchronized
    fun escuchar(ctx: Context) {
        if (escuchando) return
        try {
            @Suppress("DEPRECATION")
            val sm = CastContext.getSharedInstance(ctx).sessionManager
            val app = ctx.applicationContext
            sm.addSessionManagerListener(object : SessionManagerListener<CastSession> {
                override fun onSessionStarted(s: CastSession, id: String) { pendiente?.let { cargar(app, it) } }
                override fun onSessionResumed(s: CastSession, w: Boolean) { pendiente?.let { cargar(app, it) } }
                override fun onSessionStarting(s: CastSession) { }
                override fun onSessionStartFailed(s: CastSession, e: Int) {
                    Toast.makeText(app, "No se pudo conectar a la TV (código $e)", Toast.LENGTH_LONG).show()
                }
                override fun onSessionEnding(s: CastSession) { }
                override fun onSessionEnded(s: CastSession, e: Int) { }
                override fun onSessionResuming(s: CastSession, id: String) { }
                override fun onSessionResumeFailed(s: CastSession, e: Int) { }
                override fun onSessionSuspended(s: CastSession, r: Int) { }
            }, CastSession::class.java)
            escuchando = true
        } catch (_: Exception) { }
    }

    fun cargar(ctx: Context, item: ItemGaleria, posMs: Long = 0L) {
        val app = ctx.applicationContext
        alcance.launch {
            val c = TelegramAuth.cliente
            val remoto = sesion(app)?.remoteMediaClient
            val url = if (c != null) Streaming.urlTv(c, item) else null
            withContext(Dispatchers.Main) {
                if (remoto == null || url == null) {
                    Toast.makeText(app, if (url == null) "No se pudo preparar el video (¿Wi-Fi?)" else "Sin conexión con la TV", Toast.LENGTH_LONG).show()
                    return@withContext
                }
                val meta = MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply { putString(MediaMetadata.KEY_TITLE, item.nombre) }
                val info = MediaInfo.Builder(url)
                    .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
                    .setContentType("video/mp4")
                    .setMetadata(meta)
                    .build()
                Toast.makeText(app, "Enviando a la TV…", Toast.LENGTH_SHORT).show()
                remoto.load(MediaLoadRequestData.Builder().setMediaInfo(info).setAutoplay(true).setCurrentTime(posMs).build())
                    .setResultCallback { r ->
                        if (!r.status.isSuccess) Toast.makeText(app, "La TV no pudo reproducirlo (código ${r.status.statusCode})", Toast.LENGTH_LONG).show()
                    }
            }
        }
    }

    fun dejar(ctx: Context) {
        try {
            @Suppress("DEPRECATION")
            CastContext.getSharedInstance(ctx).sessionManager.endCurrentSession(true)
        } catch (_: Exception) { }
    }
}

/** Lista propia de TVs (el diálogo de Google no funciona con el tema translúcido de la app). */
@Composable
internal fun DialogoTransmitir(item: ItemGaleria, alCerrar: () -> Unit) {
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
        title = { Text("Transmitir a TV") },
        text = {
            Column {
                if (cast == null) Text("Transmitir no está disponible en este teléfono")
                else if (rutas.isEmpty()) Text("Buscando TVs en tu Wi-Fi…")
                else rutas.forEach { r ->
                    TextButton(onClick = {
                        Tv.pendiente = item
                        val viva = conectada != null && conectada.isConnected && conectada.remoteMediaClient != null
                        if (viva && (router.selectedRoute.id == r.id || conectada?.castDevice?.friendlyName == r.name)) Tv.cargar(ctx, item)
                        else if (conectada != null) {
                            // Sesión vieja o a medias: se cierra y se vuelve a conectar desde cero
                            Tv.dejar(ctx)
                            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ r.select() }, 1000)
                        } else r.select()
                        alCerrar()
                    }) { Text(r.name) }
                }
            }
        },
        confirmButton = { TextButton(onClick = alCerrar) { Text("Cerrar") } },
        dismissButton = if (conectada != null) {
            { TextButton(onClick = { Tv.dejar(ctx); alCerrar() }) { Text("Desconectar TV") } }
        } else null
    )
}
