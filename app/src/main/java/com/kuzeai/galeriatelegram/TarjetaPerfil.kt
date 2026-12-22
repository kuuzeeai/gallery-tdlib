@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import com.kuzeai.galeriatelegram.NBotonT as FilledTonalButton
import com.kuzeai.galeriatelegram.NIcono as FilledTonalIconButton

import androidx.compose.animation.core.VectorConverter
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/** Fecha en que se instaló la app, como «15 dic 2026». */
@Composable
internal fun fechaDelCanal(): String {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("galeria", android.content.Context.MODE_PRIVATE) }
    var segundos by remember { mutableStateOf(prefs.getInt("canal_fecha", 0)) }
    LaunchedEffect(Unit) {
        runCatching {
            val c = TelegramAuth.cliente ?: return@runCatching
            val canal = buscarCanalExistente(ctx, c) ?: return@runCatching
            val chat = c.getChat(chatId = canal) as? dev.g000sha256.tdl.TdlResult.Success ?: return@runCatching
            val tipo = chat.result.type as? dev.g000sha256.tdl.dto.ChatTypeSupergroup ?: return@runCatching
            // Para el dueño del canal, esta fecha es la de creación
            val grupo = c.getSupergroup(supergroupId = tipo.supergroupId) as? dev.g000sha256.tdl.TdlResult.Success
                ?: return@runCatching
            segundos = grupo.result.date
            prefs.edit().putInt("canal_fecha", segundos).apply()
        }
    }
    if (segundos == 0) return ""
    return java.text.SimpleDateFormat(txt(R.string.s_mmm_d_yyyy), java.util.Locale(txt(R.string.lang)))
        .format(java.util.Date(segundos * 1000L)).replace(".", "")
}

/**
 * Tarjeta de identidad metálica: entra girando, flota despacio, brilla de vez en cuando y se
 * inclina siguiendo el dedo (al soltar vuelve a su sitio con un resorte).
 */
@Composable
internal fun TarjetaIdentidad(d: Perfil.Datos?, desde: String, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val entrada = remember { Animatable(0f) }
    val arrastre = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    LaunchedEffect(Unit) { entrada.animateTo(1f, spring(0.6f, Spring.StiffnessVeryLow)) }
    val inf = rememberInfiniteTransition(label = "tarjeta")
    val flota by inf.animateFloat(
        0f, 1f, infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "flota"
    )
    val brillo by inf.animateFloat(
        -0.5f, 1.5f, infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart), label = "brillo"
    )
    val forma = RoundedCornerShape(28.dp)
    Box(
        modifier.fillMaxWidth().aspectRatio(1.75f)
            .graphicsLayer {
                val p = entrada.value
                cameraDistance = 14f * density
                rotationY = (1f - p) * -100f + (arrastre.value.x * 0.15f).coerceIn(-35f, 35f)
                rotationX = (-arrastre.value.y * 0.15f).coerceIn(-35f, 35f)
                translationX = arrastre.value.x * 0.25f
                translationY = (1f - p) * 500f + arrastre.value.y * 0.25f + (flota - 0.5f) * 12f
                val e = 0.8f + 0.2f * p
                scaleX = e
                scaleY = e
                alpha = (p * 2f).coerceIn(0f, 1f)
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { scope.launch { arrastre.animateTo(Offset.Zero, spring(0.4f, Spring.StiffnessLow)) } },
                    onDragCancel = { scope.launch { arrastre.animateTo(Offset.Zero, spring(0.4f, Spring.StiffnessLow)) } }
                ) { cambio, delta ->
                    cambio.consume()
                    scope.launch { arrastre.snapTo(arrastre.value + delta) }
                }
            }
            .clip(forma)
            .drawBehind {
                drawRect(
                    Brush.linearGradient(
                        listOf(Color(0xFFD5D7DD), Color(0xFFF5F6F9), Color(0xFFC8CAD2)),
                        Offset.Zero, Offset(size.width, size.height)
                    )
                )
                val x = size.width * brillo
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent),
                        startX = x - size.width * 0.25f, endX = x + size.width * 0.25f
                    )
                )
                // Borde ondulado, como un boleto rasgado
                val x0 = size.width * 0.86f
                val onda = size.width * 0.018f
                val tira = Path().apply {
                    moveTo(size.width, 0f)
                    var y = 0f
                    while (y <= size.height) {
                        lineTo(x0 + sin(y / size.height * 2f * PI.toFloat() * 3f) * onda, y)
                        y += 4f
                    }
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(tira, Color(0xFFA9ABB3))
                drawIntoCanvas { lienzo ->
                    val pincel = android.graphics.Paint().apply {
                        isAntiAlias = true
                        color = 0xFF6B6D75.toInt()
                        textSize = size.width * 0.05f
                        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                        letterSpacing = 0.12f
                    }
                    val nc = lienzo.nativeCanvas
                    nc.save()
                    nc.translate(size.width * 0.93f, 0f)
                    nc.rotate(90f)
                    nc.drawText("GALERÍA   GALERÍA   GALERÍA   GALERÍA", pincel.textSize * 0.8f, pincel.textSize * 0.35f, pincel)
                    nc.restore()
                }
            }
    ) {
        Row(
            Modifier.fillMaxSize().padding(start = 20.dp, end = 54.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                Modifier.size(78.dp).clip(CircleShape).background(Color(0xFF4A4D57)),
                contentAlignment = Alignment.Center
            ) {
                val foto = d?.foto
                if (foto != null) {
                    Image(foto.asImageBitmap(), txt(R.string.s_profile_photo), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Text(d?.inicial ?: "", fontSize = 30.sp, color = Color.White)
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight().padding(vertical = 18.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(
                        txt(R.string.s_id_card_of), fontSize = 9.sp, fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp, color = Color(0xFF3B3D45), maxLines = 1
                    )
                    Text(
                        d?.titulo ?: "…", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF15161A),
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    if (desde.isNotEmpty()) Text(txt(R.string.s_joined_0, desde), fontSize = 13.sp, color = Color(0xFF3B3D45), maxLines = 1)
                }
                if ((d?.id ?: 0L) != 0L) {
                    Text(
                        "USR #${d?.id}", fontSize = 11.sp, fontFamily = FontFamily.Monospace,
                        color = Color(0xFF3B3D45), maxLines = 1, modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    }
}

/** Pantalla del perfil: la tarjeta en el centro sobre un resplandor y un saludo grande abajo. */
@Composable
internal fun PantallaPerfil(alCerrar: () -> Unit) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    BackHandler { alCerrar() }
    val d by Perfil.datos.collectAsState()
    val uso by Perfil.uso.collectAsState()
    val desde = fechaDelCanal()
    val brillo = remember { Animatable(0f) }
    LaunchedEffect(Unit) { brillo.animateTo(1f, tween(900)) }
    LaunchedEffect(Unit) { runCatching { Perfil.cargarUso(ctx) } }
    var editando by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().fondoVivo().pointerInput(Unit) {}) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(c.primary.copy(alpha = 0.30f * brillo.value), Color.Transparent),
                        Offset(size.width / 2f, size.height * 0.42f), size.width * 0.9f
                    )
                )
            }
        )
        FilledTonalIconButton(
            onClick = alCerrar,
            modifier = Modifier.statusBarsPadding().padding(start = 16.dp, top = 12.dp).size(52.dp)
        ) {
            Icon(painterResource(R.drawable.ic_atras), contentDescription = txt(R.string.s_back))
        }
        TarjetaIdentidad(d, desde, Modifier.align(Alignment.Center).padding(horizontal = 24.dp))
        FilledTonalButton(
            onClick = { editando = true },
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end = 16.dp, top = 12.dp).height(52.dp)
        ) {
            Icon(painterResource(R.drawable.ic_editar), null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(txt(R.string.s_edit_profile))
        }
        if (editando) {
            val actual = d
            var nombre by remember { mutableStateOf(PerfilLocal.nombre(ctx) ?: actual?.titulo?.trimStart('@') ?: "") }
            var foto by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
            DialogoApp(
                onDismissRequest = { editando = false },
                title = { Text(txt(R.string.s_edit_profile)) },
                text = {
                    EditorPerfil(
                        nombre = nombre, alNombre = { nombre = it },
                        foto = foto ?: actual?.foto,
                        inicial = nombre.trim().firstOrNull()?.uppercase() ?: actual?.inicial ?: "T",
                        alFoto = { foto = it }
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        PerfilLocal.guardar(ctx, nombre.trim().ifBlank { null }, foto)
                        editando = false
                    }) { Text(txt(R.string.s_save)) }
                },
                dismissButton = { TextButton(onClick = { editando = false }) { Text(txt(R.string.s_cancel)) } }
            )
        }
        Column(
            Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(start = 28.dp, end = 28.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(txt(R.string.s_hello), style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.aparece(2))
            Text(txt(R.string.s_your_private_gallery_lives_i), style = MaterialTheme.typography.titleMedium, modifier = Modifier.aparece(3))
            Text(
                uso?.let { txt(R.string.s_space_used) + Formatter.formatShortFileSize(ctx, it) } ?: txt(R.string.s_calculating_used_space),
                style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.aparece(4)
            )
        }
    }
}


/** Tarjeta de identidad dentro de Ajustes; al tocarla abre la pantalla de perfil. */
@Composable
internal fun TarjetaPerfilAjustes(alTocar: () -> Unit) {
    val ctx = LocalContext.current
    val d by Perfil.datos.collectAsState()
    val desde = fechaDelCanal()
    LaunchedEffect(Unit) {
        var intentos = 0
        while (Perfil.datos.value == null && intentos < 5) {
            runCatching { Perfil.cargar() }
            if (Perfil.datos.value == null) kotlinx.coroutines.delay(2000)
            intentos++
        }
    }
    // Sin recorte: la tarjeta se inclina y necesita aire alrededor
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 14.dp)
            .registraToque()
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) { alTocar() }
    ) {
        TarjetaIdentidad(d, desde, Modifier.fillMaxWidth())
    }
}
