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
import com.google.android.gms.cast.CastMediaControlIntent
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

/** Lista propia de TVs (el diálogo de Google no funciona con el tema translúcido de la app). */
@Composable
internal fun DialogoTransmitir(alCerrar: () -> Unit) {
    val ctx = LocalContext.current
    val cast = remember {
        try {
            @Suppress("DEPRECATION")
            CastContext.getSharedInstance(ctx)
        } catch (e: Exception) { null }
    }
    val router = remember { MediaRouter.getInstance(ctx) }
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
                    TextButton(onClick = { r.select(); alCerrar() }) { Text(r.name) }
                }
            }
        },
        confirmButton = { TextButton(onClick = alCerrar) { Text("Cerrar") } }
    )
}
