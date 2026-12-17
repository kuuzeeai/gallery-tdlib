package com.kuzeai.galeriatelegram

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import java.io.File

/** Guarda el último cierre y abre un issue en GitHub ya escrito (el usuario lo revisa y lo envía). */
internal object ReporteError {
    private fun archivo(ctx: Context) = File(ctx.filesDir, "ultimo_error.txt")

    fun instalar(ctx: Context) {
        val anterior = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { hilo, e ->
            try {
                // Sin los mensajes de la excepción: el issue es público y podrían traer nombres de archivos
                val t = StringBuilder("v${BuildConfig.VERSION_NAME}\n")
                var x: Throwable? = e
                var n = 0
                while (x != null && n++ < 4) {
                    t.append(x.javaClass.name).append('\n')
                    x.stackTrace.take(15).forEach { t.append("  at ").append(it).append('\n') }
                    x = x.cause
                }
                archivo(ctx).writeText(t.toString().take(2500))
            } catch (_: Throwable) { }
            anterior?.uncaughtException(hilo, e)
        }
    }

    /** Diagnóstico de la TV sin direcciones, nombres de TV ni nombre del video. */
    private fun tv(): String = Tv.diagnostico()
        .replace(Regex("cargar: .* partes="), "cargar: [video] partes=")
        .replace(Regex("tocada TV '.*' conectada"), "tocada TV [tv] conectada")
        .replace(Regex("dlna enviar a .*"), "dlna enviar a [tv]")
        .replace(Regex("https?://\\S+"), "[url]")
        .replace(Regex("\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?"), "[ip]")
        .takeLast(2000)

    fun abrir(ctx: Context) {
        val error = try { archivo(ctx).readText() } catch (_: Exception) { "(ninguno registrado)" }
        val cuerpo = "**¿Qué pasó?**\n(escribe aquí)\n\n---\n" +
            "App: ${BuildConfig.VERSION_NAME}\nTeléfono: ${Build.MANUFACTURER} ${Build.MODEL}\nAndroid: ${Build.VERSION.RELEASE}\n\n" +
            "Último cierre:\n```\n$error\n```\n\nTransmitir a TV:\n```\n${tv()}\n```"
        val url = Uri.parse("https://github.com/kuuzeeai/gallery-tdlib/issues/new").buildUpon()
            .appendQueryParameter("title", "Error: ")
            .appendQueryParameter("body", cuerpo)
            .build()
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            Toast.makeText(ctx, "No se pudo abrir el navegador", Toast.LENGTH_LONG).show()
        }
    }
}
