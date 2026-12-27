package com.kuzeai.galeriatelegram

import android.content.Context
import android.os.Build
import dev.g000sha256.tdl.*
import dev.g000sha256.tdl.dto.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

object TelegramAuth {

    sealed interface Estado {
        data object Iniciando : Estado
        data object PedirTelefono : Estado
        data object PedirCodigo : Estado
        data object PedirPassword : Estado
        data object Listo : Estado
        data class NoSoportado(val nombre: String) : Estado
    }

    /** Cómo se envió el código: [medio] = "telegram", "sms", "llamada" u "otro". */
    class InfoCodigo(val telefono: String, val longitud: Int, val medio: String)

    val infoCodigo = MutableStateFlow<InfoCodigo?>(null)
    val pista = MutableStateFlow("")

    val estado = MutableStateFlow<Estado>(Estado.Iniciando)
    val cargando = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var client: TdlClient? = null
    val cliente: TdlClient? get() = client

    // Sincronizado: pantalla, servicio y tareas lo llaman a la vez; dos clientes chocan en td.binlog y la app no carga
    @Synchronized
    fun iniciar(context: Context) {
        if (client != null) return
        val appContext = context.applicationContext
        val nuevo = TdlClient.create()
        client = nuevo
        scope.launch(start = CoroutineStart.UNDISPATCHED) { nuevo.messageSendSucceededUpdates.collect { Subidor.resultados[it.oldMessageId] = "" } }
        scope.launch(start = CoroutineStart.UNDISPATCHED) { nuevo.messageSendFailedUpdates.collect { Subidor.resultados[it.oldMessageId] = txt(R.string.s_error_0_13, it.error.code, it.error.message) } }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            nuevo.authorizationStateUpdates.collect { update ->
                scope.launch { manejar(appContext, nuevo, update.authorizationState) }
            }
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            nuevo.connectionStateUpdates.collect { Diagnostico.anotar(appContext, "conexión: " + it.state.javaClass.simpleName) }
        }
        scope.launch { nuevo.getAuthorizationState() }
    }

    private suspend fun manejar(ctx: Context, c: TdlClient, s: AuthorizationState) {
        Diagnostico.anotar(ctx, "sesión: " + s.javaClass.simpleName)
        when (s) {
            is AuthorizationStateWaitTdlibParameters -> {
                if (BuildConfig.TG_API_ID == 0 || BuildConfig.TG_API_HASH.isBlank()) {
                    error.value = txt(R.string.s_telegram_keys_are_missing_in)
                    return
                }
                val carpetaDatos = ctx.filesDir.resolve("tdlib").also { it.mkdirs() }.absolutePath
                val carpetaArchivos = ctx.cacheDir.resolve("tdlib_files").also { it.deleteRecursively(); it.mkdirs() }.absolutePath
                val r = c.setTdlibParameters(
                    useTestDc = false,
                    databaseDirectory = carpetaDatos,
                    filesDirectory = carpetaArchivos,
                    databaseEncryptionKey = ByteArray(0),
                    useFileDatabase = false,
                    useChatInfoDatabase = true,
                    useMessageDatabase = true,
                    useSecretChats = false,
                    apiId = BuildConfig.TG_API_ID,
                    apiHash = BuildConfig.TG_API_HASH,
                    systemLanguageCode = "es",
                    deviceModel = Build.MODEL,
                    systemVersion = Build.VERSION.RELEASE,
                    applicationVersion = BuildConfig.VERSION_NAME,
                )
                if (r is TdlResult.Failure) error.value = txt(R.string.s_error_0_1, r.code, r.message)
                Diagnostico.anotar(ctx, "parámetros: " + if (r is TdlResult.Failure) "${r.code} ${r.message}" else "ok")
            }
            is AuthorizationStateWaitPhoneNumber -> {
                cargando.value = false
                estado.value = Estado.PedirTelefono
            }
            is AuthorizationStateWaitCode -> {
                val info = s.codeInfo
                val (largo, medio) = when (val tipo = info.type) {
                    is AuthenticationCodeTypeTelegramMessage -> tipo.length to "telegram"
                    is AuthenticationCodeTypeSms -> tipo.length to "sms"
                    is AuthenticationCodeTypeCall -> tipo.length to "llamada"
                    else -> 5 to "otro"
                }
                infoCodigo.value = InfoCodigo(info.phoneNumber, largo, medio)
                cargando.value = false
                estado.value = Estado.PedirCodigo
            }
            is AuthorizationStateWaitPassword -> {
                pista.value = s.passwordHint.orEmpty()
                cargando.value = false
                estado.value = Estado.PedirPassword
            }
            is AuthorizationStateReady -> {
                cargando.value = false
                estado.value = Estado.Listo
            }
            is AuthorizationStateLoggingOut, is AuthorizationStateClosing -> {}
            is AuthorizationStateClosed -> {
                if (cerrando) {
                    cerrando = false
                    reiniciarLimpio(ctx)
                } else {
                    estado.value = Estado.NoSoportado("Closed")
                }
            }
            else -> estado.value = Estado.NoSoportado(s::class.simpleName ?: "desconocido")
        }
    }

    @Volatile private var cerrando = false

    /** Cierra la sesión de Telegram; al terminar se borran los datos del teléfono y la app arranca de nuevo. */
    suspend fun cerrarSesion(): String? {
        val c = client ?: return txt(R.string.s_telegram_is_not_ready)
        cerrando = true
        val r = c.logOut()
        if (r is TdlResult.Failure) {
            cerrando = false
            return txt(R.string.s_error_0_1, r.code, r.message)
        }
        return null
    }

    private fun reiniciarLimpio(ctx: Context) {
        runCatching { Automatico.activar(ctx, false) }
        ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE).edit().clear().commit()
        runCatching { java.io.File(ctx.filesDir, "perfil.jpg").delete() }
        runCatching { ctx.cacheDir.resolve("datos").deleteRecursively() }
        val intento = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
            ?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
        if (intento != null) ctx.startActivity(intento)
        Runtime.getRuntime().exit(0)
    }

    fun enviarTelefono(numero: String) =
        ejecutar { it.setAuthenticationPhoneNumber(phoneNumber = numero.trim()) }

    fun enviarCodigo(codigo: String) =
        ejecutar { it.checkAuthenticationCode(code = codigo.trim()) }

    fun enviarPassword(clave: String) =
        ejecutar { it.checkAuthenticationPassword(password = clave) }

    private fun ejecutar(llamada: suspend (TdlClient) -> TdlResult<*>) {
        val c = client ?: return
        scope.launch {
            error.value = null
            cargando.value = true
            val r = llamada(c)
            if (r is TdlResult.Failure) error.value = txt(R.string.s_error_0_1, r.code, r.message)
            cargando.value = false
        }
    }
}
