package com.kuzeai.galeriatelegram

import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import android.content.Context
import android.os.Build
import android.os.Bundle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex

class MainActivity : ComponentActivity() {
    private var limpieza: Job? = null

    override fun onStart() {
        super.onStart()
        limpieza?.cancel()
        Diagnostico.vigilar(this)
        // Copias temporales de Compartir: se borran al volver a la app (las de menos de 1 h se dejan por si aún se están enviando)
        Thread {
            try {
                java.io.File(cacheDir, "compartir").listFiles()?.forEach {
                    if (System.currentTimeMillis() - it.lastModified() > 3_600_000L) it.delete()
                }
            } catch (_: Exception) {}
        }.start()
    }

    override fun onStop() {
        super.onStop()
        Diagnostico.dejarDeVigilar()
        limpieza = MainScope().launch {
            delay(60_000)
            if (!Respaldo.activo()) Limpieza.todo()
        }
    }

    override fun onResume() {
        super.onResume()
        reconectarTelegram()
        Automatico.asegurar(applicationContext)
        BorradoAuto.ejecutar(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Diagnostico.listo = false
        TelegramAuth.iniciar(applicationContext)
        setContent {
            AppTheme {
                Pantalla()
            }
        }
    }
}

@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
fun AppTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val modo = Apariencia.modo(context)
    val paleta = Apariencia.paleta(context)
    val oscuro = when (modo) { 1 -> false; 2, 3 -> true; else -> isSystemInDarkTheme() }
    val colores = if (paleta > 0) {
        esquemaPaleta(PALETAS[paleta].tono, oscuro)
    } else if (Build.VERSION.SDK_INT >= 31) {
        if (oscuro) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (oscuro) darkColorScheme() else lightColorScheme()
    }
    androidx.compose.material3.MaterialExpressiveTheme(
        colorScheme = if (oscuro && modo == 3) colores.negroPuro() else colores,
        motionScheme = MotionScheme.expressive(),
        content = content
    )
}

private fun subtitulo(e: TelegramAuth.Estado): String = when (e) {
    is TelegramAuth.Estado.Iniciando -> txt(R.string.s_connecting)
    is TelegramAuth.Estado.PedirTelefono -> txt(R.string.s_sign_in)
    is TelegramAuth.Estado.PedirCodigo -> txt(R.string.s_verification_code)
    is TelegramAuth.Estado.PedirPassword -> txt(R.string.s_two_step_verification)
    is TelegramAuth.Estado.Listo -> txt(R.string.s_connected)
    is TelegramAuth.Estado.NoSoportado -> txt(R.string.s_step_not_supported)
}

/** Cada pestaña queda siempre lista; al cambiar solo se desvanece la nueva por encima de la anterior. */
@Composable
private fun CapaPestana(activa: Boolean, atras: Float = 0f, crece: Boolean = false, lado: Int = 1, contenido: @Composable () -> Unit) {
    val t = animateFloatAsState(
        if (activa) 1f else 0f,
        if (crece) spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow) else tween(380, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "capa"
    )
    var origen by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Unspecified) }
    if (crece) LaunchedEffect(activa) { if (activa) origen = OrigenToque.tomar() }
    Box(
        Modifier.fillMaxSize()
            .zIndex(if (activa) 1f else 0f)
            .graphicsLayer {
                alpha = if (activa) t.value else if (t.value > 0f) 1f else 0f
                // La pantalla nueva entra deslizándose desde su lado y subiendo un poco
                if (!crece && activa) {
                    translationX = (1f - t.value) * lado * size.width * 0.25f
                    translationY = (1f - t.value) * size.height * 0.04f
                }
                // Gesto atrás con vista previa: la pantalla se encoge mientras arrastras
                if (activa && atras > 0f) {
                    val e = 1f - 0.08f * atras
                    scaleX = e
                    scaleY = e
                }
            }
            .then(if (crece) Modifier.crecimiento({ t.value }, { origen }) else Modifier)
            .fondoVivo()
            .pointerInput(Unit) {}
    ) {
        contenido()
    }
}

@Composable
fun Pantalla() {
    val ctx = LocalContext.current
    val estado by TelegramAuth.estado.collectAsState()
    val cargando by TelegramAuth.cargando.collectAsState()
    val error by TelegramAuth.error.collectAsState()
    // 0 = Galería (pantalla principal), 1 = Álbumes, 2 = Favoritos; Ajustes se abre desde la Galería
    var pestana by rememberSaveable { mutableIntStateOf(0) }
    var verAjustes by rememberSaveable { mutableStateOf(false) }
    var verIntro by rememberSaveable { mutableStateOf(!PerfilLocal.introHecha(ctx)) }
    // Atrás con vista previa: desde Ajustes vuelve a donde estabas; desde Álbumes o Favoritos
    // vuelve a la Galería; desde la Galería sale de la app
    var progresoAtras by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler(enabled = verAjustes || pestana != 0) { eventos ->
        try {
            eventos.collect { progresoAtras = it.progress }
            if (verAjustes) { verAjustes = false } else { pestana = if (pestana == 2) 1 else 0 }
        } catch (e: CancellationException) {
            // El gesto se canceló: la pantalla vuelve a su tamaño
        } finally {
            progresoAtras = 0f
        }
    }
    var busqueda by rememberSaveable { mutableStateOf(false) }
    var elementos by remember { mutableStateOf<List<ItemGaleria>?>(null) }
    val cuadricula = rememberLazyGridState()
    var favoritos by remember { mutableStateOf(Favoritos.leer(ctx)) }
    var albumes by remember { mutableStateOf(Carpetas.leer(ctx)) }
    // Carpeta privada: lo que está dentro se esconde de Galería, Álbumes, Favoritos y la búsqueda
    var privados by remember { mutableStateOf(Privada.leer(ctx)) }
    var verPrivada by remember { mutableStateOf(false) }
    var verCapturas by remember { mutableStateOf(false) }
    var ordenBurbujas by remember { mutableStateOf(OrdenBurbujas.leer(ctx)) }
    var portadas by remember { mutableStateOf(Portadas.leer(ctx)) }
    val guardarPrivados = { nuevo: Set<Long> ->
        privados = nuevo
        Privada.guardar(ctx, nuevo)
    }
    // Papelera: lo que está dentro se esconde de todas las pantallas hasta restaurarlo o hasta los 30 días
    remember(ctx) { Papelera.iniciar(ctx) }
    val papelera by Papelera.estado.collectAsState()
    val eliminados by Papelera.borrados.collectAsState()
    LaunchedEffect(eliminados) {
        if (eliminados.isNotEmpty()) {
            elementos = elementos?.filter { it.id !in eliminados }
            Papelera.quitar(ctx, eliminados)
        }
    }
    var verPapelera by remember { mutableStateOf(false) }
    var verAlmacen by remember { mutableStateOf(false) }
    var ajusteAbierto by rememberSaveable { mutableStateOf<String?>(null) }
    // Álbum al que se le están agregando fotos y videos con el botón + (null = cerrado)
    var agregarAAlbum by remember { mutableStateOf<String?>(null) }
    val visibles = remember(elementos, privados, papelera) {
        if (privados.isEmpty() && papelera.isEmpty()) elementos
        else elementos?.filter { it.id !in privados && it.id !in papelera }
    }
    val sinPapelera = remember(elementos, papelera) {
        if (papelera.isEmpty()) elementos else elementos?.filter { it.id !in papelera }
    }
    // Las pantallas normales solo ven la lista sin privados; al devolver una lista cambiada
    // (por ejemplo tras borrar) se vuelven a unir los privados para no perderlos
    val alCargarVisibles = { nuevos: List<ItemGaleria> ->
        val ocultos = privados + Papelera.estado.value.keys
        elementos = if (ocultos.isEmpty() || nuevos.any { it.id in ocultos }) nuevos
        else (nuevos + (elementos ?: emptyList()).filter { it.id in ocultos }).sortedByDescending { it.id }
    }
    // Lo mismo para la privada, que sí ve lo privado pero no lo que está en la papelera
    val alCargarPrivada = { nuevos: List<ItemGaleria> ->
        val enPapelera = Papelera.estado.value.keys
        elementos = if (enPapelera.isEmpty() || nuevos.any { it.id in enPapelera }) nuevos
        else (nuevos + (elementos ?: emptyList()).filter { it.id in enPapelera }).sortedByDescending { it.id }
    }
    // Al salir de la app (o bloquear el teléfono) la carpeta privada se cierra sola
    val actividad = remember(ctx) {
        var c = ctx
        while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
        c as? ComponentActivity
    }
    androidx.compose.runtime.DisposableEffect(actividad) {
        val vigilante = androidx.lifecycle.LifecycleEventObserver { _, evento ->
            if (evento == androidx.lifecycle.Lifecycle.Event.ON_STOP) verPrivada = false
        }
        actividad?.lifecycle?.addObserver(vigilante)
        onDispose { actividad?.lifecycle?.removeObserver(vigilante) }
    }
    val alFavorito = { x: ItemGaleria ->
        favoritos = if (x.id in favoritos) favoritos - x.id else favoritos + x.id
        Favoritos.guardar(ctx, favoritos)
    }
    val guardarAlbumes = { nuevo: Map<String, Set<Long>> ->
        albumes = nuevo
        Carpetas.guardar(ctx, nuevo)
    }
    val aplicarRestaurado = { datos: DatosGuardados ->
        val junto = RespaldoDatos.fusionar(favoritos, albumes, datos)
        favoritos = junto.favoritos
        Favoritos.guardar(ctx, junto.favoritos)
        guardarAlbumes(junto.albumes)
        if (datos.privada.isNotEmpty()) guardarPrivados(privados + datos.privada)
        val hashClave = datos.claveHash
        val salClave = datos.claveSal
        if (hashClave != null && salClave != null) Privada.restaurarClave(ctx, hashClave, salClave)
        if (datos.perfilNombre != null || datos.perfilFoto != null) {
            PerfilLocal.restaurar(ctx, datos.perfilNombre, datos.perfilFoto)
        }
        if (datos.papelera.isNotEmpty()) Papelera.restaurar(ctx, datos.papelera)
        if (datos.ajustes.isNotEmpty()) {
            AjustesApp.aplicar(ctx, datos.ajustes)
            ordenBurbujas = OrdenBurbujas.leer(ctx)
            portadas = Portadas.leer(ctx)
        }
    }

    // Nombre y foto propios (si los hay) y presentación de la primera vez
    LaunchedEffect(Unit) {
        PerfilLocal.cargar(ctx)
        AjustesApp.vigilar(ctx)
    }
    var verBienvenida by remember { mutableStateOf(false) }
    var verNovedades by remember { mutableStateOf(false) }

    val yaCargo = verIntro || when (estado) {
        is TelegramAuth.Estado.Listo -> elementos != null
        is TelegramAuth.Estado.Iniciando, is TelegramAuth.Estado.NoSoportado -> false
        else -> true
    }
    androidx.compose.runtime.SideEffect { Diagnostico.listo = yaCargo }

    // Teléfono nuevo: al iniciar sesión se buscan los favoritos y álbumes guardados en tu canal.
    // Hasta que eso termine bien, no se sube ninguna copia (para no pisar la que ya existe).
    var datosListos by remember { mutableStateOf(false) }
    LaunchedEffect(estado) {
        if (estado !is TelegramAuth.Estado.Listo) return@LaunchedEffect
        val prefs = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)
        if (prefs.getBoolean("datos_restaurados", false) || favoritos.isNotEmpty() || albumes.isNotEmpty() || privados.isNotEmpty()) {
            prefs.edit().putBoolean("datos_restaurados", true).apply()
            datosListos = true
            return@LaunchedEffect
        }
        when (val r = RespaldoDatos.restaurar(ctx)) {
            is RespaldoDatos.Resultado.Hallado -> {
                aplicarRestaurado(r.datos)
                prefs.edit().putBoolean("datos_restaurados", true).apply()
                datosListos = true
            }
            is RespaldoDatos.Resultado.NoHay -> {
                prefs.edit().putBoolean("datos_restaurados", true).apply()
                datosListos = true
            }
            is RespaldoDatos.Resultado.Fallo -> {}
        }
    }
    val docsVersion = Documentos.version.collectAsState().value
    val docsQuietos = Documentos.pendientes.collectAsState().value == 0
    // Cada cambio en favoritos o álbumes se guarda en tu canal a los 20 segundos
    LaunchedEffect(docsVersion, docsQuietos, favoritos, albumes, privados, Privada.version.intValue, PerfilLocal.version.intValue, papelera, AjustesApp.version.intValue, datosListos) {
        if (!datosListos) return@LaunchedEffect
        delay(20_000)
        RespaldoDatos.subir(ctx, favoritos, albumes)
    }

    // La presentación sale una sola vez, cuando ya se buscó la copia del canal (si había perfil guardado, no sale)
    LaunchedEffect(datosListos) {
        if (datosListos && !PerfilLocal.bienvenidaHecha(ctx)) verBienvenida = true
        else if (datosListos && Novedades.pendientes(ctx)) verNovedades = true
    }

    // Permisos: una vez, después de la presentación, si falta alguno
    var verPermisos by remember { mutableStateOf(false) }
    LaunchedEffect(datosListos, verBienvenida, verNovedades) {
        if (datosListos && !verBienvenida && !verNovedades && PerfilLocal.bienvenidaHecha(ctx) && Permisos.porPedir(ctx)) verPermisos = true
    }

    // Papelera: lo que lleva 30 días se borra solo de Telegram (se revisa al abrir la app)
    LaunchedEffect(estado) {
        if (estado !is TelegramAuth.Estado.Listo) return@LaunchedEffect
        val vencidos = Papelera.vencidos()
        if (vencidos.isEmpty()) return@LaunchedEffect
        val borrados = Papelera.borrarDeTelegram(ctx, vencidos)
        if (borrados.isNotEmpty()) {
            elementos = elementos?.filter { it.id !in borrados }
            Papelera.quitar(ctx, borrados)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        Box(Modifier.fillMaxSize().fondoVivo()) {
            if (estado is TelegramAuth.Estado.Listo) {
                CapaPestana(!verAjustes && pestana == 0, progresoAtras, lado = -1) {
                    Galeria(
                        modifier = Modifier.fillMaxSize(),
                        elementos = visibles,
                        alCargar = alCargarVisibles,
                        cuadricula = cuadricula,
                        busqueda = busqueda,
                        alCerrarBusqueda = { busqueda = false },
                        alAjustes = { busqueda = false; verAjustes = true },
                        favoritos = favoritos,
                        alFavorito = alFavorito,
                        albumes = albumes,
                        guardarAlbumes = guardarAlbumes,
                        alPrivada = { busqueda = false; verPrivada = true }
                    )
                }
                CapaPestana(!verAjustes && pestana == 1, progresoAtras) {
                    Albumes(
                        modifier = Modifier.fillMaxSize(),
                        activa = !verAjustes && pestana == 1,
                        alGaleria = { pestana = 0 },
                        elementos = visibles,
                        alCargar = alCargarVisibles,
                        favoritos = favoritos,
                        alFavorito = alFavorito,
                        albumes = albumes,
                        guardarAlbumes = guardarAlbumes,
                        alFavoritos = { busqueda = false; pestana = 2 },
                        alCapturas = { verCapturas = true },
                        ordenBurbujas = ordenBurbujas,
                        alOrdenarBurbujas = { nuevo ->
                            ordenBurbujas = nuevo
                            OrdenBurbujas.guardar(ctx, nuevo)
                        },
                        portadas = portadas,
                        alPortada = { n, id ->
                            portadas = if (id < 0) portadas - n else portadas + (n to id)
                            Portadas.guardar(ctx, portadas)
                        },
                        alPrivada = { verPrivada = true },
                        alAgregar = { agregarAAlbum = it },
                        alPapelera = { verPapelera = true },
                        alAlmacen = { verAlmacen = true },
                        alAjustes = { busqueda = false; verAjustes = true }
                    )
                }
                CapaPestana(!verAjustes && pestana == 2, progresoAtras, crece = true) {
                    PantallaFavoritos(
                        modifier = Modifier.fillMaxSize(),
                        elementos = visibles,
                        alCargar = alCargarVisibles,
                        favoritos = favoritos,
                        alFavorito = alFavorito,
                        albumes = albumes,
                        guardarAlbumes = guardarAlbumes,
                        alVolver = { pestana = 1 }
                    )
                }
                CapaPestana(verAjustes, progresoAtras, crece = true) {
                    Ajustes(
                        Modifier.fillMaxSize(),
                        alVolver = { verAjustes = false },
                        alAbrir = { ajusteAbierto = it }
                    )
                }
                // La burbuja se quita en Favoritos, Organizar, Papelera, Espacio y Privada
                if (pestana != 2 && !verCapturas && !verPapelera && !verAlmacen && !verPrivada) BarraInferior(
                    seleccion = if (verAjustes) -1 else if (pestana == 2) 1 else pestana,
                    mostrarBusqueda = pestana != 2 && !verAjustes,
                    busquedaActiva = busqueda,
                    alElegir = { busqueda = false; verAjustes = false; pestana = it },
                    // Desde Álbumes lleva a la galería con el buscador abierto
                    alBuscar = { if (pestana == 0) busqueda = !busqueda else { pestana = 0; busqueda = true } },
                    modifier = Modifier.align(Alignment.BottomCenter).zIndex(2f)
                )
                if (!verAjustes && pestana == 0) {
                    BurbujaBorrar(
                        Modifier.align(Alignment.BottomCenter)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(bottom = 74.dp).zIndex(2f)
                    )
                }
                Crece(verPrivada, Modifier.zIndex(3f)) {
                    PantallaPrivada(
                        modifier = Modifier,
                        elementos = sinPapelera,
                        alCargar = alCargarPrivada,
                        privados = privados,
                        alCambiarPrivados = guardarPrivados,
                        favoritos = favoritos,
                        alFavorito = alFavorito,
                        albumes = albumes,
                        guardarAlbumes = guardarAlbumes,
                        alCerrar = { verPrivada = false }
                    )
                }
                agregarAAlbum?.takeIf { it in albumes }?.let { n ->
                    Box(Modifier.fillMaxSize().zIndex(3f)) {
                        SelectorPrivada(
                            elementos = visibles,
                            privados = albumes[n] ?: emptySet(),
                            favoritos = favoritos,
                            titulo = txt(R.string.s_add_to_0, n),
                            subtitulo = txt(R.string.s_tap_the_photos_and_videos_yo),
                            boton = txt(R.string.s_add),
                            alAgregar = { ids ->
                                guardarAlbumes(albumes + (n to ((albumes[n] ?: emptySet()) + ids)))
                                agregarAAlbum = null
                                android.widget.Toast.makeText(
                                    ctx,
                                    if (ids.size == 1) txt(R.string.s_added_to_album) else txt(R.string.s_0_added_to_the_album, ids.size),
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            },
                            alCerrar = { agregarAAlbum = null }
                        )
                    }
                }
                Crece(verCapturas, Modifier.zIndex(3f)) {
                    PantallaCapturas(
                        modifier = Modifier,
                        elementos = visibles,
                        alCargar = alCargarVisibles,
                        favoritos = favoritos,
                        alFavorito = alFavorito,
                        albumes = albumes,
                        guardarAlbumes = guardarAlbumes,
                        alCerrar = { verCapturas = false }
                    )
                }
                Crece(ajusteAbierto == "perfil", Modifier.zIndex(5f)) { PantallaPerfil { ajusteAbierto = null } }
                Crece(ajusteAbierto == "copia", Modifier.zIndex(5f)) { PantallaCopia { ajusteAbierto = null } }
                Crece(ajusteAbierto == "apariencia", Modifier.zIndex(5f)) { PantallaApariencia { ajusteAbierto = null } }
                Crece(ajusteAbierto == "reproduccion", Modifier.zIndex(5f)) { PantallaReproduccion { ajusteAbierto = null } }
                Crece(ajusteAbierto == "acerca", Modifier.zIndex(5f)) {
                    PantallaAcerca(alCerrar = { ajusteAbierto = null }) {
                        // Antes de salir se sube la copia; si falla, no se cierra la sesión
                        RespaldoDatos.subir(ctx, favoritos, albumes, forzar = true) ?: TelegramAuth.cerrarSesion()
                    }
                }
                Crece(verBienvenida, Modifier.zIndex(10f)) { PantallaBienvenida(1) { verBienvenida = false } }
                Crece(verNovedades, Modifier.zIndex(10f)) {
                    PantallaNovedades { Novedades.marcar(ctx); verNovedades = false }
                }
                Crece(verPermisos, Modifier.zIndex(9f)) {
                    PantallaPermisos {
                        Permisos.marcarVisto(ctx)
                        Automatico.asegurar(ctx)
                        verPermisos = false
                    }
                }
                Crece(verAlmacen, Modifier.zIndex(4f)) {
                    PantallaAlmacenamiento(
                        elementos = elementos,
                        visibles = visibles,
                        alCargar = alCargarVisibles,
                        favoritos = favoritos,
                        alFavorito = alFavorito,
                        albumes = albumes,
                        guardarAlbumes = guardarAlbumes,
                        alCerrar = { verAlmacen = false }
                    )
                }
                Crece(verPapelera, Modifier.zIndex(4f)) {
                    // Al abrirla también se revisa si algo ya cumplió los 30 días
                    PantallaPapelera(
                        modifier = Modifier,
                        elementos = elementos,
                        papelera = papelera,
                        favoritos = favoritos,
                        alBorrarDefinitivo = { borrados ->
                            elementos = elementos?.filter { it.id !in borrados }
                            Papelera.quitar(ctx, borrados)
                        },
                        alCerrar = { verPapelera = false }
                    )
                }
            } else {
                PantallaAcceso(estado, cargando, error)
            }
            // Primera vez tras instalar: presentación antes de iniciar sesión
            Crece(verIntro, Modifier.zIndex(20f)) { PantallaBienvenida(0) { verIntro = false } }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Conectando() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        androidx.compose.material3.LoadingIndicator()
        Text(txt(R.string.s_connecting_to_telegram), style = MaterialTheme.typography.titleMedium)
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Formulario(
    titulo: String,
    ayuda: String,
    etiqueta: String,
    boton: String,
    teclado: KeyboardType,
    secreto: Boolean,
    cargando: Boolean,
    onEnviar: (String) -> Unit
) {
    var texto by remember { mutableStateOf("") }
    Text(titulo, style = MaterialTheme.typography.headlineMediumEmphasized)
    Text(ayuda, style = MaterialTheme.typography.bodyLarge)
    OutlinedTextField(
        value = texto,
        onValueChange = { texto = it },
        label = { Text(etiqueta) },
        singleLine = true,
        shape = androidx.compose.foundation.shape.CircleShape,
        keyboardOptions = KeyboardOptions(keyboardType = teclado),
        visualTransformation = if (secreto) PasswordVisualTransformation() else VisualTransformation.None,
        modifier = Modifier.fillMaxWidth()
    )
    Button(
        onClick = { onEnviar(texto) },
        enabled = texto.isNotBlank() && !cargando,
        shapes = androidx.compose.material3.ButtonDefaults.shapes(),
        modifier = Modifier
            .fillMaxWidth()
            .height(androidx.compose.material3.ButtonDefaults.MediumContainerHeight)
    ) {
        if (cargando) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
        } else {
            Text(boton)
        }
    }
}
