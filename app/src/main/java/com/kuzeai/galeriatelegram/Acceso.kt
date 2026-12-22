@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import com.kuzeai.galeriatelegram.NBoton as Button

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.telephony.TelephonyManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.android.gms.auth.api.phone.SmsRetriever
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Status
import com.google.i18n.phonenumbers.PhoneNumberUtil
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale

// ---------- Países ----------

internal class Pais(val iso: String, val nombre: String, val codigo: String, val bandera: String) {
    val buscable: String = sinTildes(nombre)
}

private fun sinTildes(t: String): String =
    Normalizer.normalize(t, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

internal object Paises {
    val todos: List<Pais> by lazy {
        val u = PhoneNumberUtil.getInstance()
        val es = Locale(txt(R.string.lang))
        u.supportedRegions.mapNotNull { r ->
            if (r.length != 2) return@mapNotNull null
            val nombre = Locale("", r).getDisplayCountry(es)
            if (nombre.isBlank() || nombre == r) return@mapNotNull null
            Pais(r, nombre, u.getCountryCodeForRegion(r).toString(), bandera(r))
        }.sortedBy { sinTildes(it.nombre) }
    }

    private fun bandera(iso: String): String =
        String(Character.toChars(0x1F1E6 + (iso[0] - 'A'))) + String(Character.toChars(0x1F1E6 + (iso[1] - 'A')))

    fun porIso(iso: String): Pais? = todos.firstOrNull { it.iso == iso }

    /** País del teléfono: SIM, luego red, luego idioma del sistema. */
    fun inicial(ctx: Context): Pais {
        val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val candidatos = listOf(tm?.simCountryIso, tm?.networkCountryIso, Locale.getDefault().country)
        for (c in candidatos) {
            val p = c?.takeIf { it.length == 2 }?.uppercase()?.let { porIso(it) }
            if (p != null) return p
        }
        return porIso("US") ?: todos.first()
    }

    /** País para un código escrito a mano (+57, +1…); el principal de ese código si hay varios. */
    fun porCodigo(codigo: String, actual: Pais?): Pais? {
        if (codigo.isEmpty()) return null
        if (actual?.codigo == codigo) return actual
        val u = PhoneNumberUtil.getInstance()
        val principal = codigo.toIntOrNull()?.let { u.getRegionCodeForCountryCode(it) }
        return todos.firstOrNull { it.iso == principal && it.codigo == codigo }
            ?: todos.firstOrNull { it.codigo == codigo }
    }
}

/** Da formato al número mientras se escribe (según el país), sin cambiar los dígitos. */
private class FormatoTelefono(val region: String) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digitos = text.text
        val formateado = try {
            val f = PhoneNumberUtil.getInstance().getAsYouTypeFormatter(region)
            var s = ""
            for (ch in digitos) s = f.inputDigit(ch)
            s
        } catch (e: Exception) {
            digitos
        }
        if (formateado.count { it.isDigit() } != digitos.length) return TransformedText(text, OffsetMapping.Identity)
        val aTransformado = IntArray(digitos.length + 1)
        val aOriginal = IntArray(formateado.length + 1)
        var d = 0
        for (i in formateado.indices) {
            aOriginal[i] = d
            if (formateado[i].isDigit()) {
                d++
                aTransformado[d] = i + 1
            }
        }
        aOriginal[formateado.length] = d
        val mapa = object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = aTransformado[offset.coerceIn(0, digitos.length)]
            override fun transformedToOriginal(offset: Int) = aOriginal[offset.coerceIn(0, formateado.length)]
        }
        return TransformedText(AnnotatedString(formateado), mapa)
    }
}

// ---------- Pantalla de acceso ----------

private fun mensajeError(e: String): String = when {
    "PHONE_CODE_INVALID" in e -> txt(R.string.s_that_code_is_not_correct)
    "PHONE_CODE_EXPIRED" in e -> txt(R.string.s_the_code_expired_close_and_r)
    "PHONE_NUMBER_INVALID" in e -> txt(R.string.s_that_number_is_not_valid_che)
    "PASSWORD_HASH_INVALID" in e -> txt(R.string.s_wrong_password)
    "FLOOD" in e || "Error 429" in e -> txt(R.string.s_too_many_attempts_wait_a_whi)
    else -> e
}

@Composable
internal fun PantallaAcceso(estado: TelegramAuth.Estado, cargando: Boolean, error: String?) {
    val c = MaterialTheme.colorScheme
    val paso = when (estado) {
        is TelegramAuth.Estado.Iniciando -> 0
        is TelegramAuth.Estado.PedirTelefono -> 1
        is TelegramAuth.Estado.PedirCodigo -> 2
        is TelegramAuth.Estado.PedirPassword -> 3
        else -> 4
    }
    val subtitulo = when (paso) {
        1 -> txt(R.string.s_sign_in)
        2 -> txt(R.string.s_verification_code)
        3 -> txt(R.string.s_two_step_verification)
        else -> txt(R.string.s_connecting)
    }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Text("Gallery", style = MaterialTheme.typography.displaySmall, modifier = Modifier.aparece(0))
            Text(subtitulo, style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant, modifier = Modifier.aparece(1))
        }
        AnimatedContent(
            targetState = paso, label = "iconoPaso",
            transitionSpec = {
                (scaleIn(spring(0.55f, Spring.StiffnessLow), initialScale = 0.4f) + fadeIn(tween(200))) togetherWith
                    (scaleOut(tween(150), targetScale = 0.4f) + fadeOut(tween(150)))
            }
        ) { p ->
            val forma = when (p) {
                1 -> MaterialShapes.Cookie12Sided
                2 -> MaterialShapes.Sunny
                3 -> MaterialShapes.Cookie9Sided
                else -> MaterialShapes.Cookie12Sided
            }.toShape()
            val icono = when (p) {
                2 -> R.drawable.ic_check
                3 -> R.drawable.ic_candado
                else -> R.drawable.ic_enviar
            }
            Box(Modifier.size(104.dp).background(c.primaryContainer, forma), contentAlignment = Alignment.Center) {
                Icon(painterResource(icono), null, Modifier.size(48.dp), tint = c.onPrimaryContainer)
            }
        }
        Surface(shape = RoundedCornerShape(32.dp), color = c.surfaceContainerHigh, modifier = Modifier.neu(RoundedCornerShape(32.dp)).fillMaxWidth()) {
            AnimatedContent(
                targetState = paso, label = "pasoAcceso",
                transitionSpec = {
                    val adelante = targetState >= initialState
                    val dir = if (adelante) 1 else -1
                    (slideInHorizontally(spring(0.8f, Spring.StiffnessLow)) { it / 2 * dir } + fadeIn(tween(250))) togetherWith
                        (slideOutHorizontally(tween(250)) { -it / 3 * dir } + fadeOut(tween(150)))
                }
            ) { p ->
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when (p) {
                        0 -> Conectando()
                        1 -> PasoTelefono(cargando)
                        2 -> PasoCodigo(cargando, error)
                        3 -> PasoPassword(cargando)
                        else -> Text(
                            txt(R.string.s_step_not_supported_yet) + ((estado as? TelegramAuth.Estado.NoSoportado)?.nombre ?: ""),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    error?.let { mensaje ->
                        Text(
                            mensajeError(mensaje), color = c.error, style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.aparece(5)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BotonPrincipal(texto: String, activo: Boolean, cargando: Boolean, alTocar: () -> Unit) {
    Button(
        onClick = alTocar,
        enabled = activo && !cargando,
        shapes = ButtonDefaults.shapes(),
        modifier = Modifier.fillMaxWidth().height(ButtonDefaults.MediumContainerHeight)
    ) {
        if (cargando) CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp) else Text(texto)
    }
}

// ---------- Paso 1: país y número ----------

@Composable
private fun PasoTelefono(cargando: Boolean) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    var iso by rememberSaveable { mutableStateOf(Paises.inicial(ctx).iso) }
    var codigo by rememberSaveable { mutableStateOf(Paises.porIso(iso)?.codigo ?: "") }
    var numero by rememberSaveable { mutableStateOf("") }
    var verPaises by remember { mutableStateOf(false) }
    val pais = Paises.porIso(iso)

    Text(txt(R.string.s_your_telegram_number), style = MaterialTheme.typography.headlineMediumEmphasized, modifier = Modifier.aparece(2))
    Text(
        txt(R.string.s_choose_your_country_and_type), style = MaterialTheme.typography.bodyLarge,
        color = c.onSurfaceVariant, modifier = Modifier.aparece(3)
    )
    Surface(
        onClick = { verPaises = true },
        shape = RoundedCornerShape(28.dp), color = c.surfaceContainerHighest,
        modifier = Modifier.neu(RoundedCornerShape(28.dp)).fillMaxWidth().aparece(4)
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(pais?.bandera ?: "🌍", style = MaterialTheme.typography.headlineSmall)
            Text(
                pais?.nombre ?: txt(R.string.s_country), style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f).padding(horizontal = 14.dp)
            )
            Icon(
                painterResource(R.drawable.ic_atras), null,
                Modifier.size(22.dp).graphicsLayer { rotationZ = 270f }, tint = c.onSurfaceVariant
            )
        }
    }
    Row(Modifier.fillMaxWidth().aparece(5), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = codigo,
            onValueChange = { nuevo ->
                val d = nuevo.filter(Char::isDigit).take(4)
                codigo = d
                Paises.porCodigo(d, pais)?.let { iso = it.iso }
            },
            prefix = { Text("+") },
            label = { Text(txt(R.string.s_code)) },
            singleLine = true,
            shape = CircleShape,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.width(112.dp)
        )
        OutlinedTextField(
            value = numero,
            onValueChange = { numero = it.filter(Char::isDigit).take(15) },
            label = { Text(txt(R.string.s_number)) },
            singleLine = true,
            shape = CircleShape,
            visualTransformation = if (pais != null && pais.codigo == codigo) FormatoTelefono(pais.iso) else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.weight(1f)
        )
    }
    Box(Modifier.aparece(6)) {
        BotonPrincipal(txt(R.string.s_send_code), codigo.isNotEmpty() && numero.length >= 6, cargando) {
            TelegramAuth.enviarTelefono("+$codigo$numero")
        }
    }
    if (verPaises) {
        SelectorPais(
            alElegir = { p ->
                iso = p.iso
                codigo = p.codigo
                verPaises = false
            },
            alCerrar = { verPaises = false }
        )
    }
}

@Composable
private fun SelectorPais(alElegir: (Pais) -> Unit, alCerrar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val hoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var busca by remember { mutableStateOf("") }
    val lista = remember(busca) {
        val q = sinTildes(busca.trim()).removePrefix("+")
        if (q.isEmpty()) Paises.todos
        else Paises.todos.filter { q in it.buscable || it.codigo.startsWith(q) || it.iso.equals(q, true) }
    }
    ModalBottomSheet(
        onDismissRequest = alCerrar, sheetState = hoja,
        containerColor = c.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(txt(R.string.s_choose_your_country), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 8.dp))
            OutlinedTextField(
                value = busca, onValueChange = { busca = it },
                placeholder = { Text(txt(R.string.s_search_country_or_code)) },
                singleLine = true, shape = CircleShape, modifier = Modifier.fillMaxWidth()
            )
            LazyColumn(Modifier.fillMaxWidth().height(420.dp)) {
                items(lista, key = { it.iso }) { p ->
                    Row(
                        Modifier.fillMaxWidth().clickable { scope.launch { hoja.hide(); alElegir(p) } }
                            .padding(horizontal = 8.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(p.bandera, style = MaterialTheme.typography.headlineSmall)
                        Text(p.nombre, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(horizontal = 14.dp))
                        Text("+" + p.codigo, style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// ---------- Paso 2: código ----------

@Composable
private fun PasoCodigo(cargando: Boolean, error: String?) {
    val c = MaterialTheme.colorScheme
    val info by TelegramAuth.infoCodigo.collectAsState()
    val longitud = info?.longitud ?: 5
    val medio = info?.medio ?: "telegram"
    val destino = info?.telefono?.let { "+" + it.removePrefix("+") } ?: txt(R.string.s_your_number)
    var codigo by remember { mutableStateOf("") }
    val entrada = remember { System.currentTimeMillis() }
    val enviar = { cod: String -> TelegramAuth.enviarCodigo(cod) }

    // Si el código no era correcto, se borra para escribirlo de nuevo
    LaunchedEffect(error) { if (error != null) codigo = "" }

    Text(txt(R.string.s_enter_the_code), style = MaterialTheme.typography.headlineMediumEmphasized, modifier = Modifier.aparece(2))
    Text(
        when (medio) {
            "telegram" -> txt(R.string.s_we_sent_it_to_your_telegram)
            "sms" -> txt(R.string.s_we_sent_it_by_sms_to_0, destino)
            "llamada" -> txt(R.string.s_we_ll_call_0_and_a_robot_wil, destino)
            else -> txt(R.string.s_telegram_sent_the_code_to_0, destino)
        },
        style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, modifier = Modifier.aparece(3)
    )
    if (medio == "otro") {
        Formulario(
            titulo = "", ayuda = "", etiqueta = txt(R.string.s_code), boton = txt(R.string.s_enter), teclado = KeyboardType.Number,
            secreto = false, cargando = cargando, onEnviar = { enviar(it) }
        )
        return
    }
    DeteccionCodigo(longitud, entrada) { encontrado ->
        if (!cargando && codigo != encontrado) {
            codigo = encontrado
            enviar(encontrado)
        }
    }
    Box(Modifier.aparece(4)) {
        CampoCodigo(longitud, codigo, error != null) { nuevo ->
            codigo = nuevo
            if (nuevo.length == longitud && !cargando) enviar(nuevo)
        }
    }
    Box(Modifier.aparece(5)) {
        BotonPrincipal(txt(R.string.s_enter), codigo.length == longitud, cargando) { enviar(codigo) }
    }
}

/** Casillas del código; un campo invisible encima recibe lo que escribes. */
@Composable
private fun CampoCodigo(longitud: Int, valor: String, hayError: Boolean, alCambiar: (String) -> Unit) {
    val c = MaterialTheme.colorScheme
    val foco = remember { FocusRequester() }
    val sacudida = remember { Animatable(0f) }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
    LaunchedEffect(hayError) {
        if (hayError) {
            repeat(3) {
                sacudida.animateTo(14f, tween(45))
                sacudida.animateTo(-14f, tween(45))
            }
            sacudida.animateTo(0f, tween(45))
        }
    }
    Box(Modifier.fillMaxWidth().graphicsLayer { translationX = sacudida.value }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(longitud) { i ->
                val lleno = i < valor.length
                val activo = i == valor.length
                val escala by animateFloatAsState(if (lleno) 1f else 0.94f, spring(0.5f, Spring.StiffnessMedium), label = "casilla")
                val forma = RoundedCornerShape(18.dp)
                Box(
                    Modifier.weight(1f).height(64.dp)
                        .graphicsLayer { scaleX = escala; scaleY = escala }
                        .background(if (lleno) c.primaryContainer else c.surfaceContainerHighest, forma)
                        .border(if (activo) 2.dp else 0.dp, if (hayError) c.error else c.primary, forma),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        valor.getOrNull(i)?.toString() ?: "", style = MaterialTheme.typography.headlineMedium,
                        color = c.onPrimaryContainer
                    )
                }
            }
        }
        BasicTextField(
            value = valor,
            onValueChange = { alCambiar(it.filter(Char::isDigit).take(longitud)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().height(64.dp).alpha(0.01f).focusRequester(foco)
        )
    }
}

private fun sacarCodigo(texto: String?, longitud: Int): String? =
    texto?.let { Regex("(?<!\\d)\\d{$longitud}(?!\\d)").find(it)?.value }

private fun codigoDelPortapapeles(ctx: Context, longitud: Int, desde: Long): String? = try {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val descripcion = cm.primaryClipDescription
    // Solo vale lo copiado después de llegar a este paso (así no se manda un número viejo)
    if (descripcion == null || descripcion.timestamp < desde) null
    else sacarCodigo(cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString(), longitud)
} catch (e: Exception) {
    null
}

/**
 * Detecta el código solo: lo que copies de la notificación de Telegram y el SMS (Android te pide
 * permiso para leer solo ese mensaje).
 */
@Composable
private fun DeteccionCodigo(longitud: Int, desde: Long, alEncontrar: (String) -> Unit) {
    val ctx = LocalContext.current
    val actual by rememberUpdatedState(alEncontrar)
    val enfocada = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(enfocada) {
        if (enfocada) codigoDelPortapapeles(ctx, longitud, desde)?.let { actual(it) }
    }
    val consentimiento = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            sacarCodigo(r.data?.getStringExtra(SmsRetriever.EXTRA_SMS_MESSAGE), longitud)?.let { actual(it) }
        }
    }
    DisposableEffect(longitud) {
        var receptor: BroadcastReceiver? = null
        runCatching {
            val r = object : BroadcastReceiver() {
                @Suppress("DEPRECATION")
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent?.action != SmsRetriever.SMS_RETRIEVED_ACTION) return
                    val extras = intent.extras ?: return
                    val estado = extras.get(SmsRetriever.EXTRA_STATUS) as? Status
                    if (estado?.statusCode == CommonStatusCodes.SUCCESS) {
                        val pedido = extras.getParcelable<Intent>(SmsRetriever.EXTRA_CONSENT_INTENT)
                        if (pedido != null) runCatching { consentimiento.launch(pedido) }
                    }
                }
            }
            ContextCompat.registerReceiver(
                ctx, r, IntentFilter(SmsRetriever.SMS_RETRIEVED_ACTION),
                SmsRetriever.SEND_PERMISSION, null, ContextCompat.RECEIVER_EXPORTED
            )
            receptor = r
            SmsRetriever.getClient(ctx).startSmsUserConsent(null)
        }
        onDispose { receptor?.let { runCatching { ctx.unregisterReceiver(it) } } }
    }
}

// ---------- Paso 3: contraseña ----------

@Composable
private fun PasoPassword(cargando: Boolean) {
    val c = MaterialTheme.colorScheme
    val pista by TelegramAuth.pista.collectAsState()
    var clave by remember { mutableStateOf("") }
    var ver by remember { mutableStateOf(false) }
    Text(txt(R.string.s_your_password), style = MaterialTheme.typography.headlineMediumEmphasized, modifier = Modifier.aparece(2))
    Text(
        txt(R.string.s_your_account_has_two_step_ve) + if (pista.isNotBlank()) txt(R.string.s_hint_0, pista) else "",
        style = MaterialTheme.typography.bodyLarge, color = c.onSurfaceVariant, modifier = Modifier.aparece(3)
    )
    OutlinedTextField(
        value = clave, onValueChange = { clave = it },
        label = { Text(txt(R.string.s_password)) }, singleLine = true, shape = CircleShape,
        visualTransformation = if (ver) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = { TextButton(onClick = { ver = !ver }) { Text(if (ver) txt(R.string.s_hide) else txt(R.string.s_show)) } },
        modifier = Modifier.fillMaxWidth().aparece(4)
    )
    Box(Modifier.aparece(5)) {
        BotonPrincipal(txt(R.string.s_continue), clave.isNotEmpty(), cargando) { TelegramAuth.enviarPassword(clave) }
    }
}
