package com.kuzeai.galeriatelegram

import android.view.TextureView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import java.io.File

/** Para los videos que el lector de Android rechaza (algunos MP4 cortos): ExoPlayer, en bucle. */
@Composable
internal fun ReproductorRespaldo(archivoId: Int, ruta: String, tapado: Boolean, fijarVideo: (ControlVideo?) -> Unit, alPintar: () -> Unit = {}, alFallar: (Int) -> Unit) {
    val ctx = LocalContext.current
    var local by remember { mutableStateOf(if (ruta.startsWith("http")) null else ruta) }
    LaunchedEffect(Unit) {
        val c = TelegramAuth.cliente
        if (local == null && c != null) local = bajarArchivo(c, archivoId) {}
    }
    val archivo = local ?: return
    var proporcion by remember { mutableFloatStateOf(16f / 9f) }
    val reproductor = remember(archivo) {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(File(archivo))))
            repeatMode = Player.REPEAT_MODE_ONE
        }
    }
    DisposableEffect(reproductor) {
        val oyente = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    proporcion = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                }
            }

            override fun onRenderedFirstFrame() = alPintar()

            override fun onPlayerError(error: PlaybackException) = alFallar(error.errorCode)
        }
        reproductor.addListener(oyente)
        reproductor.prepare()
        onDispose { reproductor.release() }
    }
    LaunchedEffect(reproductor) {
        val ctl = ControlVideoExo(reproductor)
        fijarVideo(ctl)
        try {
            while (true) { ctl.actualizar(); kotlinx.coroutines.delay(150) }
        } finally { fijarVideo(null) }
    }
    LaunchedEffect(reproductor, tapado) { reproductor.playWhenReady = !tapado }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AndroidView(
            modifier = Modifier.aspectRatio(proporcion),
            factory = { TextureView(it) },
            update = { reproductor.setVideoTextureView(it) }
        )
    }
}
