@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import com.kuzeai.galeriatelegram.NBotonT as FilledTonalButton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Respaldo de favoritos y álbumes dentro de tu canal (ver [RespaldoDatos]). */
@Composable
fun PanelDatos(
    favoritos: Set<Long>,
    albumes: Map<String, Set<Long>>,
    alRestaurar: (DatosGuardados) -> Unit
) {
    val ctx = LocalContext.current
    val alcance = rememberCoroutineScope()
    var ocupado by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(
            txt(R.string.s_your_favorites_albums_and_pr) +
                txt(R.string.s_if_you_change_phones_they_co),
            style = MaterialTheme.typography.bodyLarge
        )
        FilledTonalButton(
            onClick = {
                alcance.launch {
                    ocupado = true
                    mensaje = txt(R.string.s_saving)
                    val error = RespaldoDatos.subir(ctx, favoritos, albumes, forzar = true)
                    mensaje = error ?: txt(R.string.s_saved_to_your_channel)
                    ocupado = false
                }
            },
            enabled = !ocupado,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight)
        ) { Text(txt(R.string.s_save_now)) }
        FilledTonalButton(
            onClick = {
                alcance.launch {
                    ocupado = true
                    mensaje = txt(R.string.s_looking_for_the_backup)
                    when (val r = RespaldoDatos.restaurar(ctx)) {
                        is RespaldoDatos.Resultado.Hallado -> {
                            alRestaurar(r.datos)
                            mensaje = txt(R.string.s_recovered_0_favorites_and_1, r.datos.favoritos.size, r.datos.albumes.size)
                        }
                        is RespaldoDatos.Resultado.NoHay -> mensaje = txt(R.string.s_there_is_no_backup_in_your_c)
                        is RespaldoDatos.Resultado.Fallo -> mensaje = r.motivo
                    }
                    ocupado = false
                }
            },
            enabled = !ocupado,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight)
        ) { Text(txt(R.string.s_restore_from_telegram)) }
        mensaje?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}
