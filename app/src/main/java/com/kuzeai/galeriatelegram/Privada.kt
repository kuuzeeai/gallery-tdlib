@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuzeai.galeriatelegram

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Carpeta privada: las fotos y videos que se meten aquí se esconden de la galería, de álbumes,
 * de favoritos y de la búsqueda. Siguen en tu canal de Telegram; solo se guarda en el teléfono
 * cuáles son privados y la contraseña (cifrada con SHA-256 y sal, nunca en texto).
 */
object Privada {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)

    fun leer(ctx: Context): Set<Long> =
        prefs(ctx).getStringSet("privados", emptySet())!!.mapNotNull { it.toLongOrNull() }.toSet()

    fun guardar(ctx: Context, ids: Set<Long>) {
        prefs(ctx).edit().putStringSet("privados", ids.map { it.toString() }.toSet()).apply()
    }

    /** Carpetas dentro de la privada: nombre -> fotos y videos que contiene. */
    fun leerCarpetas(ctx: Context): Map<String, Set<Long>> =
        prefs(ctx).getStringSet("carpetasPrivadas", emptySet())!!.mapNotNull { e ->
            val p = e.split("|", limit = 2)
            if (p.size < 2) null else p[0] to p[1].split(",").mapNotNull { it.toLongOrNull() }.toSet()
        }.toMap()

    fun guardarCarpetas(ctx: Context, carpetas: Map<String, Set<Long>>) {
        prefs(ctx).edit().putStringSet("carpetasPrivadas", carpetas.map { (n, ids) -> n + "|" + ids.joinToString(",") }.toSet()).apply()
    }

    fun leerPortadas(ctx: Context): Map<String, Long> =
        prefs(ctx).getStringSet("portadasPrivadas", emptySet())!!.mapNotNull { e ->
            val p = e.split("|", limit = 2)
            p.getOrNull(1)?.toLongOrNull()?.let { p[0] to it }
        }.toMap()

    fun guardarPortadas(ctx: Context, portadas: Map<String, Long>) {
        prefs(ctx).edit().putStringSet("portadasPrivadas", portadas.map { (n, id) -> "$n|$id" }.toSet()).apply()
    }

    fun tieneClave(ctx: Context): Boolean = prefs(ctx).getString("privada_hash", null) != null

    /** Sube de versión cuando cambia la contraseña, para que el respaldo se guarde de nuevo. */
    val version = androidx.compose.runtime.mutableIntStateOf(0)

    /** Resumen y sal de la contraseña (nunca la contraseña), para guardarlos en el respaldo. */
    fun claveGuardada(ctx: Context): Pair<String, String>? {
        val p = prefs(ctx)
        val h = p.getString("privada_hash", null) ?: return null
        val s = p.getString("privada_sal", null) ?: return null
        return h to s
    }

    /** Teléfono nuevo: recupera la contraseña del respaldo, solo si aquí aún no hay una. */
    fun restaurarClave(ctx: Context, hash: String, sal: String) {
        if (tieneClave(ctx)) return
        prefs(ctx).edit().putString("privada_sal", sal).putString("privada_hash", hash).apply()
        version.intValue++
    }

    fun definirClave(ctx: Context, clave: String) {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        val sal = hex(bytes)
        prefs(ctx).edit()
            .putString("privada_sal", sal)
            .putString("privada_hash", resumen(sal, clave))
            .apply()
        version.intValue++
    }

    fun verificar(ctx: Context, clave: String): Boolean {
        val p = prefs(ctx)
        val sal = p.getString("privada_sal", null) ?: return false
        val guardado = p.getString("privada_hash", null) ?: return false
        return MessageDigest.isEqual(guardado.toByteArray(), resumen(sal, clave).toByteArray())
    }

    private fun resumen(sal: String, clave: String): String =
        hex(MessageDigest.getInstance("SHA-256").digest((sal + clave).toByteArray()))

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }
}

/**
 * Detecta el zoom con dos dedos (separarlos) sin quitarle los toques a nadie:
 * mira los gestos primero y no consume nada, así el desplazamiento y la selección siguen igual.
 */
@Composable
internal fun Modifier.alZoomConDosDedos(alZoom: () -> Unit): Modifier {
    val actual by rememberUpdatedState(alZoom)
    return pointerInput(Unit) {
        // Hay que separar mucho los dedos (casi el doble y al menos 130 dp) para no abrirla sin querer
        val minimo = 130.dp.toPx()
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var inicial = 0f
            var disparado = false
            do {
                val evento = awaitPointerEvent(PointerEventPass.Initial)
                val activos = evento.changes.filter { it.pressed }
                if (activos.size >= 2 && !disparado) {
                    val d = (activos[0].position - activos[1].position).getDistance()
                    if (inicial == 0f) {
                        inicial = d
                    } else if (d > inicial * 1.8f && d - inicial > minimo) {
                        disparado = true
                        actual()
                    }
                } else if (activos.size < 2) {
                    inicial = 0f
                }
            } while (evento.changes.any { it.pressed })
        }
    }
}

/** Si el teléfono (Android 10+) tiene una huella o biometría registrada y disponible. */
private fun hayHuella(ctx: Context): Boolean =
    android.os.Build.VERSION.SDK_INT >= 29 &&
        ctx.getSystemService(android.hardware.biometrics.BiometricManager::class.java)?.canAuthenticate() ==
        android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS

/** Muestra el aviso de huella del sistema; si se cancela, queda la contraseña. */
@androidx.annotation.RequiresApi(29)
private fun pedirHuella(ctx: Context, senal: android.os.CancellationSignal, alExito: () -> Unit) {
    android.hardware.biometrics.BiometricPrompt.Builder(ctx)
        .setTitle(txt(R.string.s_private_folder))
        .setNegativeButton(txt(R.string.s_password), ctx.mainExecutor) { _, _ -> }
        .build()
        .authenticate(senal, ctx.mainExecutor, object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult) {
                alExito()
            }
        })
}

/** Pantalla completa de la carpeta privada: primero pide o crea la contraseña, luego muestra el contenido. */
@Composable
fun PantallaPrivada(
    modifier: Modifier = Modifier,
    elementos: List<ItemGaleria>?,
    alCargar: (List<ItemGaleria>) -> Unit,
    privados: Set<Long>,
    alCambiarPrivados: (Set<Long>) -> Unit,
    favoritos: Set<Long>,
    alFavorito: (ItemGaleria) -> Unit,
    albumes: Map<String, Set<Long>>,
    guardarAlbumes: (Map<String, Set<Long>>) -> Unit,
    alCerrar: () -> Unit
) {
    val ctx = LocalContext.current
    var tieneClave by remember { mutableStateOf(Privada.tieneClave(ctx)) }
    var desbloqueada by remember { mutableStateOf(false) }
    // Atrás cierra la privada; la selección, el selector y el visor tienen su propio atrás, que tiene prioridad
    BackHandler { alCerrar() }

    Box(modifier.fillMaxSize().fondoVivo().pointerInput(Unit) {}) {
        if (!desbloqueada) {
            PuertaPrivada(
                nueva = !tieneClave,
                alEnviar = { clave, repetida ->
                    if (!tieneClave) {
                        when {
                            clave.isEmpty() -> txt(R.string.s_type_a_password)
                            clave != repetida -> txt(R.string.s_passwords_don_t_match)
                            else -> {
                                Privada.definirClave(ctx, clave)
                                tieneClave = true
                                desbloqueada = true
                                null
                            }
                        }
                    } else if (Privada.verificar(ctx, clave)) {
                        desbloqueada = true
                        null
                    } else {
                        txt(R.string.s_wrong_password2)
                    }
                },
                alDesbloquear = { desbloqueada = true },
                alCerrar = alCerrar
            )
        } else {
            ContenidoPrivada(
                elementos, alCargar, privados, alCambiarPrivados,
                favoritos, alFavorito, albumes, guardarAlbumes, alCerrar
            )
        }
    }
}

/** Campo de contraseña con el mismo estilo del buscador: redondo, relleno y sin línea. */
@Composable
private fun CampoClave(
    valor: String,
    alCambiar: (String) -> Unit,
    etiqueta: String,
    fondo: Color,
    transformacion: VisualTransformation = PasswordVisualTransformation(),
    extremo: (@Composable () -> Unit)? = null,
    accion: ImeAction = ImeAction.Done,
    alAccion: (() -> Unit)? = null,
    foco: androidx.compose.ui.focus.FocusRequester? = null
) {
    TextField(
        value = valor,
        onValueChange = alCambiar,
        singleLine = true,
        shape = CircleShape,
        placeholder = { Text(etiqueta) },
        visualTransformation = transformacion,
        keyboardOptions = KeyboardOptions(imeAction = accion),
        keyboardActions = if (alAccion == null) KeyboardActions.Default else KeyboardActions(onDone = { alAccion() }, onNext = { alAccion() }, onGo = { alAccion() }),
        trailingIcon = extremo,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedContainerColor = fondo,
            unfocusedContainerColor = fondo
        ),
        modifier = Modifier.fillMaxWidth().then(if (foco != null) Modifier.focusRequester(foco) else Modifier)
    )
}

@Composable
private fun PuertaPrivada(nueva: Boolean, alEnviar: (String, String) -> String?, alDesbloquear: () -> Unit, alCerrar: () -> Unit) {
    val ctx = LocalContext.current
    val conHuella = remember { !nueva && hayHuella(ctx) }
    val senal = remember { arrayOfNulls<android.os.CancellationSignal>(1) }
    val huella: () -> Unit = {
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            senal[0]?.cancel()
            val nueva29 = android.os.CancellationSignal()
            senal[0] = nueva29
            pedirHuella(ctx, nueva29, alDesbloquear)
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { senal[0]?.cancel() } }
    var clave by remember { mutableStateOf("") }
    var repetir by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var ver by remember { mutableStateOf(false) }
    val transformacion = if (ver) VisualTransformation.None else PasswordVisualTransformation()
    val foco = LocalFocusManager.current
    val enviar: () -> Unit = { error = alEnviar(clave, repetir) }
    val siguiente: () -> Unit = { foco.moveFocus(FocusDirection.Down) }
    val pedirFoco = remember { androidx.compose.ui.focus.FocusRequester() }
    val teclado = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(150)
        if (conHuella) {
            huella()
        } else {
            pedirFoco.requestFocus()
            teclado?.show()
        }
    }
    // Mismo estilo que Álbumes: título grande a la izquierda y el contenido en una tarjeta redonda
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)
            .imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(64.dp))
        Text(
            if (nueva) txt(R.string.s_create_your_private_folder) else txt(R.string.s_private_folder),
            style = MaterialTheme.typography.headlineLargeEmphasized
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (nueva) txt(R.string.s_choose_a_password_anything_y) +
                txt(R.string.s_if_you_forget_it_it_can_t_be)
            else txt(R.string.s_type_your_password_to_enter),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(28.dp))
        Column(
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(28.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        Box(
            Modifier.size(72.dp).background(MaterialTheme.colorScheme.surface, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(pintor(R.drawable.ic_candado), contentDescription = null, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(20.dp))
        CampoClave(
            valor = clave,
            foco = pedirFoco,
            alCambiar = { clave = it; error = null },
            etiqueta = txt(R.string.s_password),
            fondo = MaterialTheme.colorScheme.surface,
            transformacion = transformacion,
            extremo = { TextButton(onClick = { ver = !ver }) { Text(if (ver) txt(R.string.s_hide) else txt(R.string.s_view)) } },
            accion = if (nueva) ImeAction.Next else ImeAction.Done,
            alAccion = if (nueva) siguiente else enviar
        )
        if (nueva) {
            Spacer(Modifier.height(8.dp))
            CampoClave(
                valor = repetir,
                alCambiar = { repetir = it; error = null },
                accion = ImeAction.Done,
                alAccion = enviar,
                etiqueta = txt(R.string.s_repeat_the_password),
                fondo = MaterialTheme.colorScheme.surface,
                transformacion = transformacion
            )
        }
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(16.dp))
        androidx.compose.material3.Button(onClick = enviar, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(if (nueva) txt(R.string.s_save_and_enter) else txt(R.string.s_enter))
        }
        if (conHuella) {
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.OutlinedButton(onClick = huella, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(txt(R.string.s_use_fingerprint))
            }
        }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = alCerrar, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(txt(R.string.s_cancel)) }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ContenidoPrivada(
    elementos: List<ItemGaleria>?,
    alCargar: (List<ItemGaleria>) -> Unit,
    privados: Set<Long>,
    alCambiarPrivados: (Set<Long>) -> Unit,
    favoritos: Set<Long>,
    alFavorito: (ItemGaleria) -> Unit,
    albumes: Map<String, Set<Long>>,
    guardarAlbumes: (Map<String, Set<Long>>) -> Unit,
    alCerrar: () -> Unit
) {
    val ctx = LocalContext.current
    val estado = rememberLazyGridState()
    var abierto by remember { mutableStateOf<ItemGaleria?>(null) }
    var navegables by remember { mutableStateOf<List<ItemGaleria>>(emptyList()) }
    var agregando by remember { mutableStateOf(false) }
    var cambiarClave by remember { mutableStateOf(false) }
    var carpetas by remember { mutableStateOf(Privada.leerCarpetas(ctx)) }
    var portadas by remember { mutableStateOf(Privada.leerPortadas(ctx)) }
    var abiertoAlbum by remember { mutableStateOf<String?>(null) }
    var llenando by remember { mutableStateOf<String?>(null) } // álbum al que se le eligen fotos
    var creando by remember { mutableStateOf(false) }
    var nombreNueva by remember { mutableStateOf("") }
    var portadaNueva by remember { mutableStateOf<Long?>(null) }
    var tableroGuardado by remember { mutableStateOf(Tablero.leerPrivado(ctx)) }
    var editando by remember { mutableStateOf(false) }
    val guardarCarpetas = { nuevo: Map<String, Set<Long>> ->
        carpetas = nuevo
        Privada.guardarCarpetas(ctx, nuevo)
    }
    val ponerPortada = { n: String, id: Long ->
        portadas = if (id < 0) portadas - n else portadas + (n to id)
        Privada.guardarPortadas(ctx, portadas)
    }
    val lista = remember(elementos, privados) {
        elementos?.filter { it.id in privados } ?: emptyList()
    }
    val actual = abiertoAlbum?.takeIf { it in carpetas }
    var ultimo by remember { mutableStateOf("") }
    if (actual != null) ultimo = actual

    Column(Modifier.fillMaxSize()) {
        Spacer(
            Modifier.fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
        )
        val datos = mutableMapOf(
            "crear" to DatosCajon(R.drawable.ic_agregar, txt(R.string.s_create_album), { nombreNueva = ""; portadaNueva = null; creando = true })
        )
        for (n in carpetas.keys) {
            datos["album:$n"] = DatosCajon(R.drawable.ic_album, n, { abiertoAlbum = n }) {
                val fotos = remember(lista, carpetas[n]) { lista.filter { it.id in carpetas[n].orEmpty() } }
                CollageAlbum(n, fotos, lista.firstOrNull { it.id == portadas[n] })
            }
        }
        val tablero = tableroGuardado.completar(carpetas.keys.toList())
        val cabecera: @Composable () -> Unit = {
          Column {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 28.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(Modifier.weight(1f)) {
                    Text(txt(R.string.s_private), style = MaterialTheme.typography.headlineLargeEmphasized)
                    Text(
                        textoCantidad(lista.size),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalIconButton(onClick = { cambiarClave = true }, modifier = Modifier.size(44.46.dp)) {
                    Icon(
                        pintor(R.drawable.ic_ajustes),
                        contentDescription = txt(R.string.s_change_password),
                        modifier = Modifier.size(20.52.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                FilledTonalIconButton(onClick = { agregando = true }, modifier = Modifier.size(44.46.dp)) {
                    Icon(
                        pintor(R.drawable.ic_agregar),
                        contentDescription = txt(R.string.s_add_from_gallery),
                        modifier = Modifier.size(20.52.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                FilledTonalIconButton(onClick = alCerrar, modifier = Modifier.size(44.46.dp)) {
                    Icon(
                        pintor(R.drawable.ic_candado),
                        contentDescription = txt(R.string.s_lock_and_exit),
                        modifier = Modifier.size(20.52.dp)
                    )
                }
            }
            Box(Modifier.padding(start = 4.dp, end = 4.dp, bottom = 16.dp)) {
                TableroAccesos(tablero, datos, editando, { editando = it }, { tableroGuardado = it })
            }
          }
        }
        Box(Modifier.fillMaxSize()) {
            if (lista.isEmpty()) {
                Column(Modifier.fillMaxSize()) {
                    cabecera()
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(
                            Modifier.padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(txt(R.string.s_nothing_here_yet), style = MaterialTheme.typography.titleLargeEmphasized)
                            Text(
                                txt(R.string.s_tap_to_move_photos_and_video),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            } else {
                CuadriculaSeleccionable(
                    lista = lista,
                    estado = estado,
                    conCarrusel = false,
                    favoritos = favoritos,
                    elementos = elementos,
                    alCargar = alCargar,
                    albumes = carpetas,
                    guardarAlbumes = guardarCarpetas,
                    cabecera = cabecera,
                    alSacar = { sacados ->
                        val ids = sacados.map { it.id }.toSet()
                        alCambiarPrivados(privados - ids)
                        guardarCarpetas(carpetas.mapValues { it.value - ids })
                        Toast.makeText(
                            ctx,
                            if (sacados.size == 1) txt(R.string.s_removed_from_private_folder)
                            else txt(R.string.s_0_removed_from_private_folde, sacados.size),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                ) { navegables = lista; abierto = it }
            }
        }
    }

    if (creando) {
        DialogoApp(
            onDismissRequest = { creando = false },
            rigidez = 150f,
            title = { Text(txt(R.string.s_create_album)) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    CajaPortada(lista, portadaNueva) { portadaNueva = it }
                    OutlinedTextField(
                        value = nombreNueva,
                        onValueChange = { nombreNueva = it.replace("|", "") },
                        singleLine = true,
                        isError = nombreNueva.trim() in carpetas.keys, // nombre repetido
                        label = { Text(txt(R.string.s_album_name)) }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = nombreNueva.isNotBlank() && nombreNueva.trim() !in carpetas.keys,
                    onClick = {
                        val n = nombreNueva.trim()
                        guardarCarpetas(carpetas + (n to emptySet()))
                        portadaNueva?.let { ponerPortada(n, it) }
                        creando = false
                        llenando = n
                    }
                ) { Text(txt(R.string.s_create)) }
            },
            dismissButton = { TextButton(onClick = { creando = false }) { Text(txt(R.string.s_cancel)) } }
        )
    }

    // El álbum abierto es la misma pantalla de los álbumes normales, solo con fotos privadas
    BackHandler(enabled = actual != null) { abiertoAlbum = null }
    Crece(actual != null, rigidez = 150f, salida = 360) {
        Box(Modifier.fillMaxSize().fondoVivo().pointerInput(Unit) {}) {
            DetalleAlbum(
                modifier = Modifier,
                nombre = ultimo,
                elementos = elementos,
                alCargar = alCargar,
                favoritos = favoritos,
                alFavorito = alFavorito,
                albumes = carpetas,
                guardarAlbumes = guardarCarpetas,
                atras = { abiertoAlbum = null },
                alAgregar = { llenando = ultimo },
                portada = portadas[ultimo],
                alPortada = { id -> ponerPortada(ultimo, id) },
                elementosPortada = lista,
                alRenombrar = { n, portadaElegida ->
                    if (n.isNotBlank() && "|" !in n && (n == ultimo || n !in carpetas)) {
                        val viejo = ultimo
                        val foto = portadaElegida ?: portadas[viejo]
                        guardarCarpetas(carpetas.entries.associate { (k, v) -> (if (k == viejo) n else k) to v })
                        if (n != viejo) ponerPortada(viejo, -1L)
                        foto?.let { ponerPortada(n, it) }
                        abiertoAlbum = n
                    }
                },
                alEliminar = {
                    guardarCarpetas(carpetas - ultimo)
                    ponerPortada(ultimo, -1L)
                    abiertoAlbum = null
                }
            )
        }
    }

    SubeSelector(llenando?.takeIf { it in carpetas }) { n ->
        val yaDentro = remember { carpetas[n].orEmpty() }
        SelectorPrivada(
            elementos = lista,
            privados = yaDentro,
            favoritos = favoritos,
            titulo = txt(R.string.s_add_to_0, n),
            subtitulo = txt(R.string.s_tap_the_photos_and_videos_yo),
            boton = txt(R.string.s_add),
            alAgregar = { ids ->
                guardarCarpetas(carpetas + (n to (carpetas[n].orEmpty() + ids)))
                llenando = null
                Toast.makeText(
                    ctx,
                    if (ids.size == 1) txt(R.string.s_added_to_album) else txt(R.string.s_0_added_to_the_album, ids.size),
                    Toast.LENGTH_SHORT
                ).show()
            },
            alCerrar = { llenando = null }
        )
    }

    abierto?.let { item ->
        Visor(
            item = item,
            lista = navegables,
            alBorrado = { borrado ->
                val i = navegables.indexOfFirst { it.id == borrado.id }
                val resto = navegables.filter { it.id != borrado.id }
                alCargar((elementos ?: emptyList()).filter { it.id != borrado.id })
                navegables = resto
                abierto = resto.getOrNull(minOf(i, resto.lastIndex))
            },
            favoritos = favoritos,
            alFavorito = alFavorito,
            carpetas = carpetas,
            alAlternar = { n, x ->
                val dentro = carpetas[n] ?: emptySet()
                guardarCarpetas(carpetas + (n to (if (x.id in dentro) dentro - x.id else dentro + x.id)))
            },
            alNueva = { n, x ->
                guardarCarpetas(carpetas + (n.replace("|", "") to ((carpetas[n] ?: emptySet()) + x.id)))
            }
        ) { abierto = null }
    }

    SubeSelector(if (agregando) true else null) { _ ->
        val yaDentro = remember { privados }
        SelectorPrivada(
            elementos = elementos,
            privados = yaDentro,
            favoritos = favoritos,
            alAgregar = { ids ->
                alCambiarPrivados(privados + ids)
                agregando = false
                Toast.makeText(
                    ctx,
                    if (ids.size == 1) txt(R.string.s_moved_to_private_folder) else txt(R.string.s_0_moved_to_private_folder, ids.size),
                    Toast.LENGTH_SHORT
                ).show()
            },
            alCerrar = { agregando = false }
        )
    }

    if (cambiarClave) {
        var nueva by remember { mutableStateOf("") }
        var repetida by remember { mutableStateOf("") }
        DialogoApp(
            onDismissRequest = { cambiarClave = false },
            title = { Text(txt(R.string.s_change_password)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CampoClave(
                        valor = nueva,
                        alCambiar = { nueva = it },
                        etiqueta = txt(R.string.s_new_password),
                        fondo = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                    CampoClave(
                        valor = repetida,
                        alCambiar = { repetida = it },
                        etiqueta = txt(R.string.s_repeat_the_password),
                        fondo = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = nueva.isNotEmpty() && nueva == repetida,
                    onClick = {
                        Privada.definirClave(ctx, nueva)
                        cambiarClave = false
                        Toast.makeText(ctx, txt(R.string.s_password_changed), Toast.LENGTH_SHORT).show()
                    }
                ) { Text(txt(R.string.s_save)) }
            },
            dismissButton = { TextButton(onClick = { cambiarClave = false }) { Text(txt(R.string.s_cancel)) } }
        )
    }
}

/** El "+" de la carpeta privada: la galería normal para elegir qué mover. */
@Composable
internal fun SelectorPrivada(
    elementos: List<ItemGaleria>?,
    privados: Set<Long>,
    favoritos: Set<Long>,
    titulo: String = txt(R.string.s_move_to_private),
    subtitulo: String = txt(R.string.s_tap_the_photos_and_videos_yo2),
    boton: String = txt(R.string.s_move),
    unico: Boolean = false, // al tocar una foto se elige y se cierra
    alAgregar: (Set<Long>) -> Unit,
    alCerrar: () -> Unit
) {
    val disponibles = remember(elementos, privados) {
        elementos?.filter { it.id !in privados } ?: emptyList()
    }
    val estado = rememberLazyGridState()
    var marcados by remember { mutableStateOf<Set<Long>>(emptySet()) }
    BackHandler { alCerrar() }
    val alternar = { x: ItemGaleria ->
        if (unico) alAgregar(setOf(x.id))
        else marcados = if (x.id in marcados) marcados - x.id else marcados + x.id
    }

    Box(Modifier.fillMaxSize().fondoVivo().pointerInput(Unit) {}) {
        Column(Modifier.fillMaxSize()) {
            Spacer(
                Modifier.fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
            )
            Box(Modifier.fillMaxSize()) {
                Cuadricula(
                    lista = disponibles,
                    estado = estado,
                    conCarrusel = false,
                    favoritos = favoritos,
                    cabecera = {
                        Column(Modifier.fillMaxWidth().padding(start = 4.dp, top = 72.dp, bottom = 12.dp)) {
                            Text(titulo, style = MaterialTheme.typography.headlineLargeEmphasized)
                            Text(
                                subtitulo,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    seleccion = marcados,
                    alSeleccionar = alternar,
                    alTocar = alternar
                )
                Surface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(36.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shadowElevation = 6.dp
                ) {
                    Row(
                        Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = alCerrar) {
                            Icon(pintor(R.drawable.ic_cerrar), contentDescription = txt(R.string.s_cancel))
                        }
                        Text(
                            "${marcados.size}",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f).padding(start = 4.dp)
                        )
                        TextButton(onClick = { marcados = disponibles.map { it.id }.toSet() }) { Text(txt(R.string.s_all)) }
                        FilledTonalButton(
                            enabled = marcados.isNotEmpty(),
                            onClick = { alAgregar(marcados) }
                        ) { Text(boton) }
                    }
                }
            }
        }
    }
}
