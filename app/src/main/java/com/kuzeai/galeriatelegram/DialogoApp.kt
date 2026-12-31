@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Diálogo con el estilo de la app: esquinas muy redondeadas, campos de texto redondeados y una
 * entrada que crece con un pequeño rebote. Se usa igual que AlertDialog.
 */
@Composable
internal fun DialogoApp(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    rigidez: Float = Spring.StiffnessMediumLow
) {
    val c = MaterialTheme.colorScheme
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, spring(0.62f, rigidez)) }
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        MaterialExpressiveTheme(
            colorScheme = c,
            motionScheme = MaterialTheme.motionScheme,
            shapes = MaterialTheme.shapes.copy(
                extraSmall = RoundedCornerShape(24.dp),
                small = RoundedCornerShape(24.dp)
            ),
            typography = MaterialTheme.typography
        ) {
            Surface(
                shape = RoundedCornerShape(36.dp),
                color = c.surfaceContainerHigh,
                modifier = modifier
                    .padding(horizontal = 28.dp)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val e = 0.6f + 0.4f * p.value
                        scaleX = e
                        scaleY = e
                        alpha = p.value.coerceIn(0f, 1f)
                        translationY = (1f - p.value) * 80f
                    }
            ) {
                Column(Modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    if (title != null) {
                        ProvideTextStyle(MaterialTheme.typography.headlineSmallEmphasized) { title() }
                    }
                    if (text != null) {
                        ProvideTextStyle(MaterialTheme.typography.bodyLarge) { text() }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        if (dismissButton != null) dismissButton()
                        confirmButton()
                    }
                }
            }
        }
    }
}
