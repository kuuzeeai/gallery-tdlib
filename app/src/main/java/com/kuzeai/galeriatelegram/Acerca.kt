@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

internal const val REPO_URL = "https://github.com/kuuzeeai/gallery-tdlib"

@Composable
private fun FilaAcerca(icono: Int, titulo: String, resumen: String, peligro: Boolean = false, alTocar: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    val color = if (peligro) c.error else c.onSurface
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .then(if (alTocar != null) Modifier.clickable { alTocar() } else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(pintor(icono), null, Modifier.size(26.dp), tint = if (peligro) c.error else c.primary)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, color = color)
            Text(resumen, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
    }
}

/** Acerca de: versión, enlace del repositorio y cerrar sesión. Se abre con el círculo de Ajustes. */
@Composable
internal fun PantallaAcerca(alCerrar: () -> Unit, cerrarSesion: suspend () -> String?) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var confirmar by remember { mutableStateOf(false) }
    var trabajando by remember { mutableStateOf(false) }
    var fallo by remember { mutableStateOf<String?>(null) }
    PantallaAjuste(
        txt(R.string.s_about), txt(R.string.s_gallery_version_0, BuildConfig.VERSION_NAME),
        R.drawable.ic_info, MaterialShapes.Cookie9Sided.toShape(), alCerrar
    ) {
        SeccionAjuste(txt(R.string.s_app)) {
            FilaAcerca(R.drawable.ic_info, "ひとコマ", txt(R.string.s_version_0, BuildConfig.VERSION_NAME))
            FilaAcerca(R.drawable.ic_compartir, txt(R.string.s_code_on_github), txt(R.string.s_kuuzeeai_gallery_tdlib_give)) {
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL))) }
            }
            FilaAcerca(R.drawable.ic_galeria, "Widgets", "Material Photo Widget · Filipe Belatti · Apache-2.0") {
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/fibelatti/photo-widget"))) }
            }
            FilaAcerca(R.drawable.ic_info, txt(R.string.s_report_error), txt(R.string.s_report_error_sub)) { ReporteError.abrir(ctx) }
        }
        SeccionAjuste(txt(R.string.s_account), indice = 1) {
            FilaAcerca(R.drawable.ic_cerrar, txt(R.string.s_sign_out), txt(R.string.s_uploads_your_backup_and_leav), peligro = true) {
                fallo = null
                confirmar = true
            }
            fallo?.let { Text(it, color = c.error, style = MaterialTheme.typography.bodyMedium) }
        }
    }
    if (confirmar) {
        DialogoApp(
            onDismissRequest = { if (!trabajando) confirmar = false },
            title = { Text(txt(R.string.s_sign_out)) },
            text = {
                if (trabajando) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator()
                        Text(txt(R.string.s_uploading_your_backup))
                    }
                } else {
                    Text(
                        txt(R.string.s_first_your_backup_is_uploade) +
                            txt(R.string.s_then_you_are_signed_out_and) +
                            txt(R.string.s_your_photos_and_videos_stay)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !trabajando,
                    onClick = {
                        scope.launch {
                            trabajando = true
                            val e = cerrarSesion()
                            trabajando = false
                            if (e != null) {
                                fallo = e
                                confirmar = false
                            }
                        }
                    }
                ) { Text(txt(R.string.s_sign_out), color = c.error) }
            },
            dismissButton = { TextButton(enabled = !trabajando, onClick = { confirmar = false }) { Text(txt(R.string.s_cancel)) } }
        )
    }
}
