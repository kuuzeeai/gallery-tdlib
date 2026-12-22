package com.kuzeai.galeriatelegram

import com.kuzeai.galeriatelegram.NBoton as Button

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

private fun permisosNecesarios(): Array<String> =
    if (Build.VERSION.SDK_INT >= 33) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

private fun permisosAPedir(): Array<String> =
    if (Build.VERSION.SDK_INT >= 33) {
        permisosNecesarios() + Manifest.permission.POST_NOTIFICATIONS
    } else {
        permisosNecesarios()
    }

private fun tienePermiso(ctx: Context): Boolean =
    permisosNecesarios().all {
        ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED
    }

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PanelSubida() {
    val ctx = LocalContext.current
    val p by Subidor.progreso.collectAsState()
    var permiso by remember { mutableStateOf(tienePermiso(ctx)) }
    val pedir = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permiso = tienePermiso(ctx) }

    val elegir = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { Subidor.subirElegidos(ctx, it) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!permiso) {
            Text(
                txt(R.string.s_to_upload_your_photos_and_vi),
                style = MaterialTheme.typography.bodyLarge
            )
            Button(
                onClick = { pedir.launch(permisosAPedir()) },
                shapes = androidx.compose.material3.ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().height(androidx.compose.material3.ButtonDefaults.MediumContainerHeight)
            ) { Text(txt(R.string.s_grant_permission)) }
        } else {
            if (p.total > 0) {
                androidx.compose.material3.LinearWavyProgressIndicator(
                    progress = { p.subidos.toFloat() / p.total },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(txt(R.string.s_uploaded_0_of_1, p.subidos, p.total), style = MaterialTheme.typography.titleMedium)
                if (p.corriendo && p.falta >= 0) {
                    Text(txt(R.string.s_time_left_0, android.text.format.DateUtils.formatElapsedTime(p.falta)), style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (p.errores > 0) {
                Text(txt(R.string.s_failed_0, p.errores), style = MaterialTheme.typography.bodyMedium)
            }
            if (p.actual.isNotEmpty()) {
                Text(txt(R.string.s_uploading_0, p.actual), style = MaterialTheme.typography.bodyMedium)
            }
            p.mensaje?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Text(
                txt(R.string.s_keeps_uploading_even_if_you),
                style = MaterialTheme.typography.bodySmall
            )
            Button(
                onClick = {
                    if (p.corriendo) ServicioSubida.parar(ctx) else ServicioSubida.arrancar(ctx)
                },
                shapes = androidx.compose.material3.ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().height(androidx.compose.material3.ButtonDefaults.MediumContainerHeight)
            ) { Text(if (p.corriendo) txt(R.string.s_pause) else txt(R.string.s_upload_all)) }
            androidx.compose.material3.OutlinedButton(
                onClick = { elegir.launch(arrayOf("image/*", "video/*")) },
                enabled = !p.corriendo,
                modifier = Modifier.fillMaxWidth()
            ) { Text(txt(R.string.s_choose_files)) }
        }
    }
}
