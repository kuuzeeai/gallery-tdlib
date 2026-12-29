package com.kuzeai.galeriatelegram

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import com.fibelatti.photowidget.backup.CopiaWidgets
import dev.g000sha256.tdl.TdlClient
import dev.g000sha256.tdl.TdlResult
import dev.g000sha256.tdl.dto.InputDocument
import dev.g000sha256.tdl.dto.InputFileLocal
import dev.g000sha256.tdl.dto.InputMessageDocument
import dev.g000sha256.tdl.dto.MessageDocument
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Copia de los widgets en el canal: se restaura al iniciar sesión y se sube al salir de Widgets. */
object CopiaWidgetsCanal {
    private const val NOMBRE = "TeleGaleria_widgets.zip"
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cerrojo = Mutex()

    fun sincronizar(contexto: Context) {
        val ctx = contexto.applicationContext
        alcance.launch {
            cerrojo.withLock {
                runCatching { hacer(ctx) }
                    .onFailure { Diagnostico.anotar(ctx, "copia de widgets: " + it.javaClass.simpleName + " " + it.message) }
            }
        }
    }

    /** Sube la copia cada vez que se cierra una pantalla de widgets. */
    fun vigilar(app: Application) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStopped(activity: Activity) {
                if (activity.javaClass.name.startsWith("com.fibelatti.photowidget")) sincronizar(activity)
            }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }

    private suspend fun copias(c: TdlClient, canal: Long): List<Pair<Long, Int>>? {
        c.getChat(chatId = canal)
        val lista = ArrayList<Pair<Long, Int>>()
        var ultimo = 0L
        var revisados = 0
        while (revisados < 200_000) {
            val r = c.getChatHistory(chatId = canal, fromMessageId = ultimo, offset = 0, limit = 100, onlyLocal = false)
            if (r !is TdlResult.Success) return null
            val msgs = r.result.messages.filterNotNull()
            if (msgs.isEmpty()) break
            for (m in msgs) {
                val cont = m.content
                if (cont is MessageDocument && cont.document.fileName == NOMBRE) lista.add(m.id to cont.document.document.id)
            }
            // Con la más reciente basta
            if (lista.isNotEmpty()) break
            revisados += msgs.size
            ultimo = msgs.last().id
        }
        return lista
    }

    private suspend fun hacer(ctx: Context) {
        if (TelegramAuth.estado.value !is TelegramAuth.Estado.Listo) return
        val c = TelegramAuth.cliente ?: return
        val canal = buscarCanalExistente(ctx, c) ?: return
        val prefs = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)

        // Primero restaurar: hasta entonces no se sube nada, para no pisar la copia que ya existe
        if (!prefs.getBoolean("widgets_restaurados", false)) {
            if (!CopiaWidgets.hayWidgets(ctx)) {
                val ultima = (copias(c, canal) ?: return).firstOrNull()
                if (ultima != null) {
                    val ruta = Miniaturas.rutaArchivo(c, ultima.second) ?: return
                    CopiaWidgets.restaurar(ctx, File(ruta))
                }
            }
            prefs.edit().putBoolean("widgets_restaurados", true).apply()
        }

        // Se borraron todos los widgets que ya tenían copia: se quita también del canal
        if (prefs.getString("widgets_huella", null) != null && !CopiaWidgets.quedaAlguno(ctx)) {
            if (borrarTodas(c, canal)) prefs.edit().remove("widgets_huella").apply()
            return
        }

        val zip = CopiaWidgets.crear(ctx) ?: return
        val carpeta = File(ctx.cacheDir, "datos").also { it.mkdirs() }
        val archivo = File(carpeta, NOMBRE)
        try {
            val huella = CopiaWidgets.huella(zip)
            if (prefs.getString("widgets_huella", null) == huella) return
            zip.copyTo(archivo, overwrite = true)
            val r = c.sendMessage(
                chatId = canal,
                inputMessageContent = InputMessageDocument(
                    document = InputDocument(
                        document = InputFileLocal(path = archivo.path),
                        thumbnail = null,
                        disableContentTypeDetection = true
                    ),
                    caption = null
                )
            )
            if (r !is TdlResult.Success) return
            val id = r.result.id
            var res: String? = null
            var intentos = 0
            while (res == null && intentos < 1200) {
                res = Subidor.resultados.remove(id)
                if (res == null) { delay(500); intentos++ }
            }
            if (res == null || res.isNotEmpty()) return
            prefs.edit().putString("widgets_huella", huella).apply()
            borrarViejas(c, canal)
        } finally {
            archivo.delete()
            zip.delete()
        }
    }

    /** Quita del canal todas las copias de widgets; false si algo falló, para reintentar. */
    private suspend fun borrarTodas(c: TdlClient, canal: Long): Boolean {
        repeat(20) {
            val ids = (copias(c, canal) ?: return false).map { it.first }
            if (ids.isEmpty()) return true
            val r = c.deleteMessages(chatId = canal, messageIds = ids.toLongArray(), revoke = true)
            if (r !is TdlResult.Success) return false
        }
        return false
    }

    /** Deja solo la copia más reciente. */
    private suspend fun borrarViejas(c: TdlClient, canal: Long) {
        val todas = ArrayList<Long>()
        val r = c.getChatHistory(chatId = canal, fromMessageId = 0L, offset = 0, limit = 100, onlyLocal = false)
        if (r !is TdlResult.Success) return
        for (m in r.result.messages.filterNotNull()) {
            val cont = m.content
            if (cont is MessageDocument && cont.document.fileName == NOMBRE) todas.add(m.id)
        }
        val viejas = todas.drop(1)
        if (viejas.isNotEmpty()) c.deleteMessages(chatId = canal, messageIds = viejas.toLongArray(), revoke = true)
    }
}
