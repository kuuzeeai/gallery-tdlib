@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import com.kuzeai.galeriatelegram.NBoton as Button

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Nombre y foto que tú eliges para tu perfil. Se guardan en el teléfono y también viajan en la
 * copia de tu canal «Mi Galería» (RespaldoDatos), igual que favoritos y álbumes.
 */
object PerfilLocal {
    /** Sube cada vez que cambia algo, para disparar la copia al canal. */
    val version = mutableIntStateOf(0)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)
    private fun archivo(ctx: Context) = File(ctx.filesDir, "perfil.jpg")

    fun nombre(ctx: Context): String? = prefs(ctx).getString("perfil_nombre", null)?.takeIf { it.isNotBlank() }

    fun bienvenidaHecha(ctx: Context): Boolean = prefs(ctx).getBoolean("bienvenida_hecha", false)

    /** La presentación inicial (antes de iniciar sesión) sale una sola vez; quien ya usa la app no la ve. */
    fun introHecha(ctx: Context): Boolean {
        val p = prefs(ctx)
        return p.getBoolean("intro_hecha", false) || p.getBoolean("bienvenida_hecha", false) ||
            p.contains("canal_id") || p.getBoolean("datos_restaurados", false)
    }

    fun marcarIntro(ctx: Context) {
        prefs(ctx).edit().putBoolean("intro_hecha", true).apply()
    }

    fun marcarBienvenida(ctx: Context) {
        prefs(ctx).edit().putBoolean("bienvenida_hecha", true).apply()
    }

    /** Lee lo guardado y lo aplica al perfil que se ve en la app. */
    fun cargar(ctx: Context) {
        Perfil.pNombre = nombre(ctx)
        Perfil.pFoto = archivo(ctx).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
        Perfil.combinar()
    }

    /** [foto] null = dejar la que había. */
    fun guardar(ctx: Context, nombre: String?, foto: Bitmap?) {
        prefs(ctx).edit().putString("perfil_nombre", nombre?.trim().orEmpty()).apply()
        if (foto != null) {
            runCatching { archivo(ctx).outputStream().use { foto.compress(Bitmap.CompressFormat.JPEG, 82, it) } }
        }
        cargar(ctx)
        version.intValue++
    }

    fun fotoBase64(ctx: Context): String? {
        val f = archivo(ctx)
        if (!f.exists()) return null
        return runCatching { Base64.encodeToString(f.readBytes(), Base64.NO_WRAP) }.getOrNull()
    }

    /** Aplica lo que vino de la copia del canal (teléfono nuevo). */
    fun restaurar(ctx: Context, nombre: String?, fotoB64: String?) {
        if (nombre != null) prefs(ctx).edit().putString("perfil_nombre", nombre).apply()
        if (fotoB64 != null) {
            runCatching { archivo(ctx).writeBytes(Base64.decode(fotoB64, Base64.NO_WRAP)) }
        }
        if (nombre != null || fotoB64 != null) marcarBienvenida(ctx)
        cargar(ctx)
    }

    /** Foto elegida de la galería, recortada en cuadrado y reducida (así pesa poco en el canal). */
    fun bitmapDe(ctx: Context, uri: Uri): Bitmap? = runCatching {
        val lado = 320
        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, limites) }
        var muestra = 1
        while (minOf(limites.outWidth, limites.outHeight) / (muestra * 2) >= lado) muestra *= 2
        val opc = BitmapFactory.Options().apply { inSampleSize = muestra }
        val grande = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opc) }
            ?: return null
        val m = minOf(grande.width, grande.height)
        val cuadro = Bitmap.createBitmap(grande, (grande.width - m) / 2, (grande.height - m) / 2, m, m)
        Bitmap.createScaledBitmap(cuadro, lado, lado, true)
    }.getOrNull()
}

/** Foto redonda (toca para cambiarla) y campo de nombre. */
@Composable
internal fun EditorPerfil(
    nombre: String,
    alNombre: (String) -> Unit,
    foto: Bitmap?,
    inicial: String,
    alFoto: (Bitmap) -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val selector = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) PerfilLocal.bitmapDe(ctx, uri)?.let(alFoto)
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(
            Modifier.size(120.dp).clip(CircleShape).background(c.primaryContainer)
                .clickable { selector.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            contentAlignment = Alignment.Center
        ) {
            if (foto != null) {
                Image(foto.asImageBitmap(), txt(R.string.s_profile_photo), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Text(inicial, style = MaterialTheme.typography.displayMedium, color = c.onPrimaryContainer)
            }
            Box(
                Modifier.align(Alignment.BottomEnd).padding(6.dp).size(34.dp).background(c.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(painterResource(R.drawable.ic_editar), null, Modifier.size(18.dp), tint = c.onPrimary)
            }
        }
        OutlinedTextField(
            value = nombre,
            onValueChange = { if (it.length <= 30) alNombre(it) },
            label = { Text(txt(R.string.s_your_name)) },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Icono grande en una forma que entra girando, como la cabecera de las pantallas de ajustes. */
@Composable
private fun IconoGrande(icono: Int, forma: Shape) {
    val c = MaterialTheme.colorScheme
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, spring(0.55f, Spring.StiffnessLow)) }
    Box(
        Modifier.size(132.dp)
            .graphicsLayer {
                val e = 0.3f + 0.7f * p.value
                scaleX = e; scaleY = e
                rotationZ = (1f - p.value) * 60f
            }
            .background(c.primary, forma),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icono), null, Modifier.size(60.dp), tint = c.onPrimary)
    }
}

@Composable
internal fun PaginaTexto(icono: Int, forma: Shape, titulo: String, texto: String, contenido: @Composable () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        IconoGrande(icono, forma)
        Spacer(Modifier.height(28.dp))
        Text(titulo, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center, modifier = Modifier.aparece(1))
        Spacer(Modifier.height(8.dp))
        Text(
            texto, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.aparece(2)
        )
        Spacer(Modifier.height(20.dp))
        contenido()
    }
}

@Composable
private fun FilaInfo(icono: Int, titulo: String, resumen: String, indice: Int) {
    val c = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(28.dp), color = c.surfaceContainerHigh,
        modifier = Modifier.neu(RoundedCornerShape(28.dp)).fillMaxWidth().aparece(indice)
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(c.secondaryContainer, MaterialShapes.Cookie9Sided.toShape()), contentAlignment = Alignment.Center) {
                Icon(painterResource(icono), null, Modifier.size(22.dp), tint = c.onSecondaryContainer)
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium)
                Text(resumen, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
        }
    }
}

/**
 * Presentación de la primera vez: tres hojas (bienvenida, respaldo automático y tu perfil con foto y
 * nombre). Lo que elijas se guarda en tu canal de Telegram con el resto de tus datos.
 */
@Composable
internal fun PantallaBienvenida(modo: Int, alTerminar: () -> Unit) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    // modo 0: presentación antes de iniciar sesión (hojas 0 y 1); modo 1: tu perfil, ya con la sesión iniciada
    val ids = if (modo == 0) listOf(0, 1) else listOf(2)
    val paginas = ids.size
    val pager = rememberPagerState(pageCount = { paginas })
    var nombre by remember { mutableStateOf(PerfilLocal.nombre(ctx) ?: "") }
    var foto by remember { mutableStateOf<Bitmap?>(null) }
    val d by Perfil.datos.collectAsState()
    val terminar = {
        if (modo == 0) {
            PerfilLocal.marcarIntro(ctx)
        } else {
            val n = nombre.trim().ifBlank { null }
            if (n != null || foto != null) PerfilLocal.guardar(ctx, n, foto)
            PerfilLocal.marcarBienvenida(ctx)
        }
        alTerminar()
    }
    Box(Modifier.fillMaxSize().fondoVivo().pointerInput(Unit) {}) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (modo == 1 || pager.currentPage < paginas - 1) {
                    TextButton(onClick = {
                        if (modo == 0) PerfilLocal.marcarIntro(ctx) else PerfilLocal.marcarBienvenida(ctx)
                        alTerminar()
                    }) { Text(txt(R.string.s_skip)) }
                }
            }
            HorizontalPager(pager, Modifier.weight(1f)) { pagina ->
                when (ids[pagina]) {
                    0 -> PaginaTexto(
                        R.drawable.ic_galeria, MaterialShapes.Sunny.toShape(),
                        txt(R.string.s_your_private_gallery),
                        txt(R.string.s_your_photos_and_videos_live)
                    )
                    1 -> PaginaTexto(
                        R.drawable.ic_nube, MaterialShapes.Cookie9Sided.toShape(),
                        txt(R.string.s_everything_is_backed_up),
                        txt(R.string.s_if_you_change_phones_everyth)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilaInfo(R.drawable.ic_corazon, txt(R.string.s_favorites_and_albums), txt(R.string.s_uploaded_to_your_channel), 3)
                            FilaInfo(R.drawable.ic_candado, txt(R.string.s_private_folder), txt(R.string.s_protected_with_your_password), 4)
                            FilaInfo(R.drawable.ic_editar, txt(R.string.s_your_profile), txt(R.string.s_photo_and_name_are_saved_too), 5)
                        }
                    }
                    else -> PaginaTexto(
                        R.drawable.ic_editar, MaterialShapes.Cookie12Sided.toShape(),
                        txt(R.string.s_make_it_yours),
                        txt(R.string.s_choose_your_photo_and_name_y)
                    ) {
                        Surface(shape = RoundedCornerShape(28.dp), color = c.surfaceContainerHigh, modifier = Modifier.neu(RoundedCornerShape(28.dp)).fillMaxWidth().aparece(3)) {
                            EditorPerfil(
                                nombre = nombre, alNombre = { nombre = it },
                                foto = foto ?: d?.foto,
                                inicial = nombre.trim().firstOrNull()?.uppercase() ?: d?.inicial ?: "T",
                                alFoto = { foto = it },
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
                if (paginas > 1) repeat(paginas) { i ->
                    val ancho by animateDpAsState(if (i == pager.currentPage) 28.dp else 8.dp, label = "punto")
                    Box(
                        Modifier.padding(horizontal = 4.dp).size(width = ancho, height = 8.dp)
                            .background(if (i == pager.currentPage) c.primary else c.outlineVariant, CircleShape)
                    )
                }
            }
            Button(
                onClick = {
                    if (pager.currentPage < paginas - 1) scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    else terminar()
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp).height(56.dp)
            ) {
                Text(if (pager.currentPage < paginas - 1) txt(R.string.s_next) else if (modo == 0) txt(R.string.s_get_started) else txt(R.string.s_start2), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
