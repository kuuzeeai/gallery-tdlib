package com.kuzeai.galeriatelegram

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Vigila fotos y videos nuevos (de cualquier app) y los sube aunque cierres la app desde recientes. */
class ServicioVigilante : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var espera: Job? = null
    private var subiendo = false
    private var hayNuevo = false
    private var observador: ContentObserver? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        crearCanal()
        val n = normal(this)
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(ID, n)
            }
        } catch (e: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Automatico.activo(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (observador == null) {
            val o = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    alCambiar()
                }
            }
            contentResolver.registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, o)
            contentResolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, o)
            observador = o
        }
        alCambiar()
        return START_STICKY
    }

    private fun alCambiar() {
        hayNuevo = true
        espera?.cancel()
        espera = scope.launch {
            delay(8_000)
            ciclo()
        }
    }

    private fun ciclo() {
        if (subiendo) return
        subiendo = true
        scope.launch {
            try {
                while (hayNuevo) {
                    hayNuevo = false
                    subirAhora()
                }
            } finally {
                subiendo = false
            }
        }
    }

    private suspend fun subirAhora() {
        if (!Automatico.activo(this)) return
        if (!redLista()) {
            Automatico.subirYa(this, true)
            return
        }
        TelegramAuth.iniciar(this)
        val listo = withTimeoutOrNull(60_000) {
            TelegramAuth.estado.first { it is TelegramAuth.Estado.Listo }
        }
        if (listo == null) {
            Automatico.subirYa(this, true)
            return
        }
        reconectarTelegram()
        delay(1_500)
        Subidor.iniciar(this, Int.MAX_VALUE)
        Subidor.esperar()
    }

    private fun redLista(): Boolean {
        val cm = getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
        if (Automatico.soloWifi(this) && !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) return false
        return true
    }

    override fun onDestroy() {
        observador?.let { contentResolver.unregisterContentObserver(it) }
        observador = null
        scope.cancel()
        super.onDestroy()
    }

    private fun crearCanal() {
        val m = getSystemService(NotificationManager::class.java)
        m.createNotificationChannel(
            NotificationChannel(CANAL, txt(R.string.s_new_file_watcher), NotificationManager.IMPORTANCE_MIN)
        )
    }

    companion object {
        private const val ID = 3
        private const val CANAL = "vigilante"

        /** La notificación de reposo; las subidas usan su mismo número y luego la reponen. */
        fun normal(ctx: Context): Notification {
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CANAL, txt(R.string.s_new_file_watcher), NotificationManager.IMPORTANCE_MIN)
            )
            return Notification.Builder(ctx, CANAL)
                .setSmallIcon(android.R.drawable.stat_sys_upload_done)
                .setContentTitle("TeleGalería")
                .setContentText(txt(R.string.s_watching_for_new_photos_and))
                .setOngoing(true)
                .build()
        }

        fun arrancar(ctx: Context) {
            try {
                ContextCompat.startForegroundService(ctx, Intent(ctx, ServicioVigilante::class.java))
            } catch (e: Exception) {
            }
        }

        fun parar(ctx: Context) {
            ctx.stopService(Intent(ctx, ServicioVigilante::class.java))
        }
    }
}
