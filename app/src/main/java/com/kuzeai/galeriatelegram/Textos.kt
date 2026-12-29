package com.kuzeai.galeriatelegram

import android.app.Application
import android.content.Context
import androidx.annotation.StringRes

/** Da acceso a los textos desde cualquier sitio (pantallas, servicios y trabajos). */
@dagger.hilt.android.HiltAndroidApp
class App : Application(), androidx.work.Configuration.Provider {
    override val workManagerConfiguration: androidx.work.Configuration
        get() = com.fibelatti.photowidget.InicioWidgets.configuracionTrabajos(this)

    override fun onCreate() {
        super.onCreate()
        contexto = this
        // Una sola vez: el gris pasa a ser el icono, aunque antes se hubiera elegido otro.
        val icono = getSharedPreferences("icono", Context.MODE_PRIVATE)
        if (!icono.getBoolean("gris", false)) runCatching {
            IconoApp.fijar(this, 0)
            icono.edit().putBoolean("gris", true).apply()
        }
        ReporteError.instalar(this)
        com.fibelatti.photowidget.InicioWidgets.iniciar(this)
        CopiaWidgetsCanal.vigilar(this)
        com.fibelatti.photowidget.home.SelectorFotosAnfitrion.pantalla = SelectorWidgetsActivity::class.java
        com.fibelatti.ui.theme.TemaExterno.esquema = { coloresWidgets() }
        com.fibelatti.photowidget.home.EstiloAnfitrion.cabecera = { CabeceraWidgets() }
        com.fibelatti.photowidget.home.EstiloAnfitrion.marco = { visible, contenido -> Crece(visible) { contenido() } }
        com.fibelatti.photowidget.home.EstiloAnfitrion.toque = androidx.compose.ui.Modifier.registraToque()
        com.fibelatti.photowidget.home.EstiloAnfitrion.fondo = { androidx.compose.ui.Modifier.fondoVivo() }
        com.fibelatti.photowidget.home.SelectorAnfitrion.contenido = { nombres, elegido, alElegir ->
            FiltroTipo(
                Apariencia.estiloFiltro(androidx.compose.ui.platform.LocalContext.current), elegido, null,
                nombres, listOf(R.drawable.ic_filtro_todo, R.drawable.ic_foto, R.drawable.ic_video), alElegir
            )
        }
        Thread { try { java.io.File(cacheDir, "compartir").deleteRecursively() } catch (_: Exception) {} }.start()
    }

    companion object {
        lateinit var contexto: Context
    }
}

/** Texto en el idioma del teléfono; inglés si no hay traducción. */
fun txt(@StringRes id: Int, vararg datos: Any?): String =
    if (datos.isEmpty()) App.contexto.getString(id) else App.contexto.getString(id, *datos)
