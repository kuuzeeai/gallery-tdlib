package com.kuzeai.galeriatelegram

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

/** Iconos de la app. Cada uno es un activity-alias del manifest; solo uno queda activo. */
object IconoApp {
    class Opcion(val nombre: String, val alias: String, val vista: Int)

    // El primero es el predeterminado (el del manifest viene habilitado).
    val OPCIONES = listOf(
        Opcion(txt(R.string.s_owl), "IconoBuho", R.drawable.ic_vista_buho),
        Opcion(txt(R.string.s_white), "IconoBlanco", R.drawable.ic_vista_blanco),
        Opcion(txt(R.string.s_black), "IconoNegro", R.drawable.ic_vista_negro),
        Opcion(txt(R.string.s_blue), "IconoAzul", R.drawable.ic_vista_azul),
        Opcion(txt(R.string.s_pink), "IconoRosa", R.drawable.ic_vista_rosa),
        Opcion(txt(R.string.s_night), "IconoNoche", R.drawable.ic_vista_noche),
        Opcion(txt(R.string.s_gray), "IconoGris", R.drawable.ic_vista_gris)
    )

    private fun componente(ctx: Context, o: Opcion) = ComponentName(ctx, "com.kuzeai.galeriatelegram.${o.alias}")

    /** Índice del icono activo (0 si ninguno se ha cambiado todavía). */
    fun actual(ctx: Context): Int {
        val pm = ctx.packageManager
        for (i in OPCIONES.indices) {
            if (pm.getComponentEnabledSetting(componente(ctx, OPCIONES[i])) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return i
        }
        return 0
    }

    /** Activa primero el nuevo y luego apaga los demás, para no quedarse sin icono. */
    fun fijar(ctx: Context, indice: Int) {
        val pm = ctx.packageManager
        pm.setComponentEnabledSetting(
            componente(ctx, OPCIONES[indice]),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP
        )
        for (i in OPCIONES.indices) {
            if (i == indice) continue
            pm.setComponentEnabledSetting(
                componente(ctx, OPCIONES[i]),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP
            )
        }
    }
}

/** Selector de icono para Apariencia: miniaturas, la elegida lleva una marca. */
@Composable
internal fun SelectorIcono() {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    var elegido by remember { mutableIntStateOf(IconoApp.actual(ctx)) }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        IconoApp.OPCIONES.forEachIndexed { i, o ->
            val activo = i == elegido
            Column(
                Modifier.clickable { IconoApp.fijar(ctx, i); elegido = i }.padding(2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                    Image(
                        painterResource(o.vista), o.nombre, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))
                            .border(if (activo) 3.dp else 1.dp, if (activo) c.primary else c.outlineVariant, RoundedCornerShape(22.dp))
                    )
                    if (activo) {
                        Box(Modifier.size(28.dp).background(Color.Black.copy(alpha = 0.75f), CircleShape), contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.ic_check), null, Modifier.size(16.dp), tint = Color.White)
                        }
                    }
                }
                Text(o.nombre, style = MaterialTheme.typography.labelMedium, color = if (activo) c.primary else c.onSurface, maxLines = 1)
            }
        }
    }
    Text(
        txt(R.string.s_the_change_may_take_a_few_se),
        style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant
    )
}
