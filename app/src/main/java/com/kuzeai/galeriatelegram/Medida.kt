package com.kuzeai.galeriatelegram

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import java.util.concurrent.atomic.AtomicLong

/** TEMPORAL: mide red/TDLib vs decodificación de miniaturas y lo muestra en un Toast. Quitar tras medir. */
object Medida {
    var ctx: Context? = null
    private val redMs = AtomicLong(); private val decMs = AtomicLong(); private val n = AtomicLong()
    fun ahora() = SystemClock.elapsedRealtime()
    fun registrar(red: Long, dec: Long) {
        redMs.addAndGet(red); decMs.addAndGet(dec)
        val k = n.incrementAndGet()
        if (k % 40L == 0L) {
            val msg = "n=$k red/TDLib=${redMs.get() / k}ms decod=${decMs.get() / k}ms"
            Handler(Looper.getMainLooper()).post { ctx?.let { Toast.makeText(it, msg, Toast.LENGTH_LONG).show() } }
        }
    }
}
