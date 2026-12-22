package com.kuzeai.galeriatelegram

import com.kuzeai.galeriatelegram.NBotonT as FilledTonalButton

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PanelRespaldo() {
    val ctx = LocalContext.current
    val p by Respaldo.estado.collectAsState()
    var confirmar by remember { mutableStateOf(false) }
    val elegirCarpeta = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {}
            ServicioRespaldo.arrancar(ctx, uri)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        if (p.corriendo) {
            if (p.total > 0) {
                LinearProgressIndicator(
                    progress = { p.hechos.toFloat() / p.total },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(txt(R.string.s_downloaded_0_of_1, p.hechos, p.total), style = MaterialTheme.typography.titleMedium)
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            if (p.errores > 0) Text(txt(R.string.s_failed_0, p.errores), style = MaterialTheme.typography.bodyMedium)
            if (p.actual.isNotEmpty()) Text(txt(R.string.s_now_0, p.actual), style = MaterialTheme.typography.bodyMedium)
            p.mensaje?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            FilledTonalButton(
                onClick = { ServicioRespaldo.parar(ctx) },
                shapes = androidx.compose.material3.ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().height(androidx.compose.material3.ButtonDefaults.MediumContainerHeight)
            ) { Text(txt(R.string.s_cancel)) }
        } else {
            Text(
                txt(R.string.s_downloads_all_photos_and_vid),
                style = MaterialTheme.typography.bodyLarge
            )
            FilledTonalButton(
                onClick = { confirmar = true },
                shapes = androidx.compose.material3.ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().height(androidx.compose.material3.ButtonDefaults.MediumContainerHeight)
            ) { Text(txt(R.string.s_download_all_to_gallery)) }
            FilledTonalButton(
                onClick = { elegirCarpeta.launch(null) },
                shapes = androidx.compose.material3.ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().height(androidx.compose.material3.ButtonDefaults.MediumContainerHeight)
            ) { Text(txt(R.string.s_download_all_as_zip)) }
            Text(
                p.mensaje ?: txt(R.string.s_the_zip_is_saved_in_the_fold),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
    if (confirmar) {
        DialogoApp(
            onDismissRequest = { confirmar = false },
            title = { Text(txt(R.string.s_download_all)) },
            text = {
                Text(
                    txt(R.string.s_all_photos_and_videos_from_y) +
                        txt(R.string.s_this_may_use_a_lot_of_space) +
                        txt(R.string.s_they_are_not_uploaded_again)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmar = false
                    ServicioRespaldo.arrancar(ctx, null)
                }) { Text(txt(R.string.s_download)) }
            },
            dismissButton = { TextButton(onClick = { confirmar = false }) { Text(txt(R.string.s_cancel)) } }
        )
    }
}
