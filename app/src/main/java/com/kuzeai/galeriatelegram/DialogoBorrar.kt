package com.kuzeai.galeriatelegram

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Confirmación de borrado: a la papelera o, si se marca la casilla, definitivo. */
@Composable
internal fun DialogoBorrar(titulo: String, alCancelar: () -> Unit, alConfirmar: (Boolean) -> Unit) {
    var definitivo by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    DialogoApp(
        onDismissRequest = alCancelar,
        title = { Text(titulo) },
        text = {
            Column {
                Text(
                    if (definitivo) txt(R.string.s_cannot_be_undone)
                    else txt(R.string.s_restorable_for, Papelera.DIAS)
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth()
                        .toggleable(value = definitivo, role = Role.Checkbox) { definitivo = it }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.material3.RadioButton(selected = definitivo, onClick = null)
                    Spacer(Modifier.width(12.dp))
                    Text(txt(R.string.s_delete_permanently))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { alConfirmar(definitivo) }) {
                Text(
                    txt(if (definitivo) R.string.s_delete2 else R.string.s_move),
                    color = if (definitivo) c.error else c.primary
                )
            }
        },
        dismissButton = { TextButton(onClick = alCancelar) { Text(txt(R.string.s_cancel)) } }
    )
}
