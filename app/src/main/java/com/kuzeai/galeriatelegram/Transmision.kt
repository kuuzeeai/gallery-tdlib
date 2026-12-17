package com.kuzeai.galeriatelegram

import android.content.Context
import android.widget.Toast
import androidx.mediarouter.app.MediaRouteChooserDialog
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

/** Transmitir a una TV (Chromecast / Google TV). Paso 1: elegir el dispositivo. */
internal object Transmision {
    fun elegirTv(ctx: Context) {
        try {
            @Suppress("DEPRECATION")
            val cast = CastContext.getSharedInstance(ctx)
            val selector = cast.mergedSelector
            if (selector == null) {
                Toast.makeText(ctx, "No se pudo buscar TVs", Toast.LENGTH_SHORT).show()
                return
            }
            val d = MediaRouteChooserDialog(ctx)
            d.routeSelector = selector
            d.show()
        } catch (e: Exception) {
            Toast.makeText(ctx, "Transmitir no está disponible: " + (e.message ?: e.javaClass.simpleName), Toast.LENGTH_LONG).show()
        }
    }
}
