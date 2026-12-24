package com.kuzeai.galeriatelegram

import android.content.ContentValues
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Si la app se queda cargando, deja en Descargas un archivo con lo que estaba pasando. */
object Diagnostico {
    private const val ESPERA = 60_000L
    private const val MAXIMO = 60_000L

    /** true cuando ya se ve la galería o la pantalla de acceso. */
    @Volatile var listo = false
    private var turno = 0

    private fun hora() = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())

    /** Historial corto que sobrevive al cierre de la app. */
    @Synchronized
    fun anotar(ctx: Context, texto: String) {
        runCatching {
            val f = File(ctx.filesDir, "diagnostico.log")
            if (f.length() > MAXIMO) f.writeText(f.readText().takeLast(MAXIMO.toInt() / 2))
            f.appendText("${hora()} [${android.os.Process.myPid()}] $texto\n")
        }
    }

    /** Se llama al entrar. Usa un hilo aparte para avisar aunque la pantalla esté congelada. */
    fun vigilar(ctx: Context) {
        val app = ctx.applicationContext
        val mio = ++turno
        anotar(app, "entrar (listo=$listo)")
        Thread {
            Thread.sleep(ESPERA)
            if (mio != turno || listo) return@Thread
            anotar(app, "SIGUE CARGANDO tras ${ESPERA / 1000} s")
            val ok = runCatching { guardar(app) }.isSuccess
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(app, txt(if (ok) R.string.s_diag_saved else R.string.s_diag_failed), Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    fun dejarDeVigilar() {
        turno++
    }

    private fun informe(ctx: Context): String = buildString {
        appendLine("Diagnóstico ${hora()}")
        appendLine("App ${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} · ${Build.MODEL}")
        appendLine("Estado: ${TelegramAuth.estado.value.javaClass.simpleName} · error: ${TelegramAuth.error.value}")
        appendLine("Cliente creado: ${TelegramAuth.cliente != null} · subiendo: ${Subidor.progreso.value.corriendo}")
        val red = ctx.getSystemService(ConnectivityManager::class.java)
        val cap = red.getNetworkCapabilities(red.activeNetwork)
        appendLine(
            "Red: activa=${cap != null} internet=${cap?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)} " +
                "wifi=${cap?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)} vpn=${cap?.hasTransport(NetworkCapabilities.TRANSPORT_VPN)}"
        )
        appendLine("Espacio libre: ${ctx.filesDir.usableSpace / 1_000_000} MB")
        appendLine("\n== Historial ==")
        appendLine(runCatching { File(ctx.filesDir, "diagnostico.log").readText() }.getOrDefault(""))
        appendLine("== Hilos ==")
        Thread.getAllStackTraces().forEach { (h, pila) ->
            appendLine("-- ${h.name} (${h.state})")
            pila.take(15).forEach { appendLine("   $it") }
        }
        appendLine("\n== Logcat ==")
        appendLine(runCatching {
            Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", "400", "--pid=${android.os.Process.myPid()}"))
                .inputStream.bufferedReader().readText()
        }.getOrDefault("no disponible"))
    }
        // Sin teléfonos ni claves
        .replace(Regex("\\+?\\b\\d{8,15}\\b"), "[número]")
        .replace(Regex("\\b[0-9a-fA-F]{32}\\b"), "[clave]")

    private fun guardar(ctx: Context) {
        val nombre = "galeria-diagnostico-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".txt"
        val texto = informe(ctx)
        if (Build.VERSION.SDK_INT >= 29) {
            val datos = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, nombre)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, datos)!!
            ctx.contentResolver.openOutputStream(uri)!!.use { it.write(texto.toByteArray()) }
        } else {
            File(ctx.getExternalFilesDir(null), nombre).writeText(texto)
        }
    }
}
