package com.kuzeai.galeriatelegram

import android.app.Application
import android.content.Context
import androidx.annotation.StringRes

/** Da acceso a los textos desde cualquier sitio (pantallas, servicios y trabajos). */
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        contexto = this
        ReporteError.instalar(this)
        Thread { try { java.io.File(cacheDir, "compartir").deleteRecursively() } catch (_: Exception) {} }.start()
    }

    companion object {
        lateinit var contexto: Context
    }
}

/** Texto en el idioma del teléfono; inglés si no hay traducción. */
fun txt(@StringRes id: Int, vararg datos: Any?): String =
    if (datos.isEmpty()) App.contexto.getString(id) else App.contexto.getString(id, *datos)
