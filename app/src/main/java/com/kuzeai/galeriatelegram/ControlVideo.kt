package com.kuzeai.galeriatelegram

import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.widget.VideoView
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer

/** Lo que el visor necesita de un reproductor: así los controles funcionan igual con cualquiera. */
internal interface ControlVideo {
    fun start()
    fun pause()
    fun seekTo(ms: Int)
    val isPlaying: Boolean
    val currentPosition: Int
    val duration: Int
    fun velocidad(v: Float)
    fun volumen(v: Float)
}

/** VideoView de Android (el reproductor normal). */
internal class ControlVideoNativo(private val vista: VideoView) : ControlVideo {
    var mp: MediaPlayer? = null
    override fun start() = vista.start()
    override fun pause() = vista.pause()
    override fun seekTo(ms: Int) = vista.seekTo(ms)
    override val isPlaying get() = vista.isPlaying
    override val currentPosition get() = vista.currentPosition
    override val duration get() = vista.duration
    override fun velocidad(v: Float) { mp?.let { it.playbackParams = it.playbackParams.setSpeed(v) } }
    override fun volumen(v: Float) { mp?.setVolume(v, v) }
}

/** ExoPlayer: sus órdenes van al hilo principal y la posición se lee de valores ya guardados. */
internal class ControlVideoExo(private val p: ExoPlayer) : ControlVideo {
    @Volatile private var pos = 0
    @Volatile private var dur = 0
    @Volatile private var jugando = false
    private val hilo = Handler(p.applicationLooper)
    private fun enHilo(f: () -> Unit) { if (Looper.myLooper() == p.applicationLooper) f() else hilo.post(f) }

    /** Llamar desde el hilo principal cada poco. */
    fun actualizar() {
        pos = p.currentPosition.toInt().coerceAtLeast(0)
        dur = p.duration.let { if (it < 0) 0 else it.toInt() }
        jugando = p.isPlaying
    }

    override fun start() = enHilo { p.play() }
    override fun pause() = enHilo { p.pause() }
    override fun seekTo(ms: Int) { pos = ms; enHilo { p.seekTo(ms.toLong()) } }
    override val isPlaying get() = jugando
    override val currentPosition get() = pos
    override val duration get() = dur
    override fun velocidad(v: Float) = enHilo { p.playbackParameters = PlaybackParameters(v) }
    override fun volumen(v: Float) = enHilo { p.volume = v }
}
