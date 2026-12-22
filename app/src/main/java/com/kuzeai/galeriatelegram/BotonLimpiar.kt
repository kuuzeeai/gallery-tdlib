package com.kuzeai.galeriatelegram

import com.kuzeai.galeriatelegram.NBotonT as FilledTonalButton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BotonLimpiar() {
    val alcance = rememberCoroutineScope()
    var trabajando by remember { mutableStateOf(false) }
    var resultado by remember { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(
            onClick = {
                trabajando = true
                resultado = null
                alcance.launch {
                    val ok = Limpieza.todo()
                    resultado = if (ok) txt(R.string.s_cache_cleared_you_can_close) else txt(R.string.s_could_not_clear)
                    Liberar.cambios.intValue++
                    trabajando = false
                }
            },
            enabled = !trabajando,
            shapes = androidx.compose.material3.ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().height(androidx.compose.material3.ButtonDefaults.MediumContainerHeight)
        ) { Text(if (trabajando) txt(R.string.s_clearing) else txt(R.string.s_clear_cache)) }
        Text(
            resultado ?: txt(R.string.s_use_it_before_closing_the_ap),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
