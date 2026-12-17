package com.kuzeai.galeriatelegram

import android.content.Context
import android.net.wifi.WifiManager
import android.widget.Toast
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL

internal data class TvDlna(val nombre: String, val control: URL)

/** TVs DLNA/UPnP (Samsung, LG...). HTTP por socket: la red local no usa HTTPS. */
internal object Dlna {
    var actual by mutableStateOf<TvDlna?>(null)
        private set
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private const val SERVICIO = "urn:schemas-upnp-org:service:AVTransport:1"

    suspend fun buscar(ctx: Context): List<TvDlna> = withContext(Dispatchers.IO) {
        val lugares = LinkedHashSet<String>()
        var candado: WifiManager.MulticastLock? = null
        try {
            val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            candado = wm.createMulticastLock("galeria:dlna").apply { acquire() }
            DatagramSocket().use { s ->
                s.soTimeout = 500
                val m = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: $SERVICIO\r\n\r\n".toByteArray()
                repeat(2) { s.send(DatagramPacket(m, m.size, InetAddress.getByName("239.255.255.250"), 1900)) }
                val fin = System.currentTimeMillis() + 3500
                val buf = ByteArray(2048)
                while (System.currentTimeMillis() < fin) {
                    try {
                        val p = DatagramPacket(buf, buf.size)
                        s.receive(p)
                        Regex("(?im)^location:\\s*(\\S+)").find(String(buf, 0, p.length))?.let { lugares.add(it.groupValues[1]) }
                    } catch (_: java.net.SocketTimeoutException) { }
                }
            }
        } catch (e: Exception) {
            Tv.log("dlna buscar: $e")
        } finally {
            try { candado?.release() } catch (_: Exception) { }
        }
        lugares.mapNotNull { describir(it) }.distinctBy { it.control.toString() }
    }

    private fun describir(lugar: String): TvDlna? = try {
        val url = URL(lugar)
        val (codigo, xml) = http(url, "GET", emptyMap(), "")
        val serv = Regex("(?s)<service>.*?</service>").findAll(xml).firstOrNull { "service:AVTransport:" in it.value }?.value
        val ruta = serv?.let { etiqueta(it, "controlURL") }
        if (codigo != 200 || ruta == null) null
        else TvDlna(etiqueta(xml, "friendlyName") ?: url.host, URL(etiqueta(xml, "URLBase")?.let { URL(it) } ?: url, ruta))
    } catch (e: Exception) { Tv.log("dlna describir $lugar: $e"); null }

    private fun etiqueta(xml: String, t: String): String? =
        Regex("(?s)<$t>(.*?)</$t>").find(xml)?.groupValues?.get(1)?.trim()?.replace("&amp;", "&")

    private fun http(u: URL, metodo: String, cab: Map<String, String>, cuerpo: String): Pair<Int, String> {
        Socket().use { s ->
            s.connect(InetSocketAddress(u.host, if (u.port > 0) u.port else 80), 5000)
            s.soTimeout = 8000
            val datos = cuerpo.toByteArray()
            val h = StringBuilder("$metodo ${u.file.ifEmpty { "/" }} HTTP/1.0\r\nHost: ${u.authority}\r\nConnection: close\r\nContent-Length: ${datos.size}\r\n")
            cab.forEach { (k, v) -> h.append("$k: $v\r\n") }
            h.append("\r\n")
            s.getOutputStream().apply { write(h.toString().toByteArray()); write(datos); flush() }
            val entrada = s.getInputStream()
            val todo = java.io.ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (true) {
                val txt = todo.toString("ISO-8859-1")
                val corte = txt.indexOf("\r\n\r\n")
                if (corte >= 0) {
                    val largo = Regex("(?im)^content-length:\\s*(\\d+)").find(txt.substring(0, corte))?.groupValues?.get(1)?.toInt()
                    if (largo != null && todo.size() >= corte + 4 + largo) break
                }
                val n = entrada.read(buf)
                if (n < 0) break
                todo.write(buf, 0, n)
            }
            val txt = todo.toString("UTF-8")
            val codigo = txt.substringBefore("\r\n").split(" ").getOrNull(1)?.toIntOrNull() ?: 0
            return codigo to txt.substringAfter("\r\n\r\n", "")
        }
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun accion(tv: TvDlna, nombre: String, args: String): String {
        val cuerpo = "<?xml version=\"1.0\" encoding=\"utf-8\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body><u:$nombre xmlns:u=\"$SERVICIO\"><InstanceID>0</InstanceID>$args</u:$nombre></s:Body></s:Envelope>"
        val (codigo, resp) = http(tv.control, "POST", mapOf("Content-Type" to "text/xml; charset=\"utf-8\"", "SOAPACTION" to "\"$SERVICIO#$nombre\""), cuerpo)
        Tv.log("dlna $nombre -> $codigo ${etiqueta(resp, "errorCode") ?: ""}")
        if (codigo != 200) throw java.io.IOException("$nombre: ${etiqueta(resp, "errorCode") ?: codigo}")
        return resp
    }

    private fun saltarA(tv: TvDlna, seg: Long) {
        val t = "%02d:%02d:%02d".format(java.util.Locale.US, seg / 3600, seg / 60 % 60, seg % 60)
        accion(tv, "Seek", "<Unit>REL_TIME</Unit><Target>$t</Target>")
    }

    private fun estado(tv: TvDlna) = etiqueta(accion(tv, "GetTransportInfo", ""), "CurrentTransportState")

    fun enviar(ctx: Context, tv: TvDlna, item: ItemGaleria, posMs: Long) {
        val app = ctx.applicationContext
        Tv.pendiente = null
        if (Tv.sesion(app) != null) Tv.dejar(app)
        actual = tv
        Tv.mantener(app)
        Toast.makeText(app, "Enviando a la TV…", Toast.LENGTH_SHORT).show()
        alcance.launch {
            try {
                Tv.log("dlna enviar a '${tv.nombre}' ${tv.control}")
                val c = TelegramAuth.cliente ?: error("sin Telegram")
                val url = Streaming.urlTv(c, item) ?: error("no se pudo preparar el video (¿Wi-Fi?)")
                Tv.log("dlna url=$url")
                try { accion(tv, "Stop", "") } catch (_: Exception) { }
                val didl = "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\"><item id=\"0\" parentID=\"-1\" restricted=\"1\"><dc:title>${esc(item.nombre)}</dc:title><upnp:class>object.item.videoItem</upnp:class><res protocolInfo=\"http-get:*:video/mp4:DLNA.ORG_OP=01\">${esc(url)}</res></item></DIDL-Lite>"
                accion(tv, "SetAVTransportURI", "<CurrentURI>${esc(url)}</CurrentURI><CurrentURIMetaData>${esc(didl)}</CurrentURIMetaData>")
                accion(tv, "Play", "<Speed>1</Speed>")
                if (posMs > 2000) {
                    for (i in 1..15) {
                        delay(1000)
                        if (try { estado(tv) } catch (_: Exception) { null } == "PLAYING") {
                            try { saltarA(tv, posMs / 1000) } catch (e: Exception) { Tv.log("dlna seek inicial: $e") }
                            break
                        }
                    }
                }
            } catch (e: Exception) {
                Tv.log("dlna ABORTADO: $e")
                withContext(Dispatchers.Main) {
                    actual = null
                    Tv.soltar()
                    Toast.makeText(app, "La TV no pudo reproducirlo: ${e.message} (ver diagnóstico)", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun mando(que: String) {
        val tv = actual ?: return
        if (que == "detener") { actual = null; Tv.soltar() }
        alcance.launch {
            try {
                when (que) {
                    "detener" -> accion(tv, "Stop", "")
                    "pausa" -> if (estado(tv) == "PLAYING") accion(tv, "Pause", "") else accion(tv, "Play", "<Speed>1</Speed>")
                    else -> {
                        val t = etiqueta(accion(tv, "GetPositionInfo", ""), "RelTime") ?: return@launch
                        val seg = t.substringBefore('.').split(":").fold(0L) { a, x -> a * 60 + x.toLong() }
                        saltarA(tv, (seg + if (que == "atras") -15 else 15).coerceAtLeast(0))
                    }
                }
            } catch (e: Exception) { Tv.log("dlna $que: $e") }
        }
    }
}

@Composable
internal fun SeccionDlna(item: ItemGaleria, video: ControlVideo?, alCerrar: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var tvs by remember { mutableStateOf<List<TvDlna>?>(null) }
    LaunchedEffect(Unit) { tvs = Dlna.buscar(ctx) }
    if (Dlna.actual != null) {
        Text("En ${Dlna.actual?.nombre}")
        Row {
            TextButton(onClick = { Dlna.mando("atras") }) { Text("−15 s") }
            TextButton(onClick = { Dlna.mando("pausa") }) { Text("Pausa / Play") }
            TextButton(onClick = { Dlna.mando("adelante") }) { Text("+15 s") }
        }
        TextButton(onClick = { Dlna.mando("detener") }) { Text("Detener") }
    }
    Text("Otras TVs (DLNA)")
    val l = tvs
    when {
        l == null -> Text("Buscando…")
        l.isEmpty() -> Text("No se encontraron")
        else -> l.forEach { tv ->
            TextButton(onClick = {
                val pos = (video?.currentPosition ?: 0).toLong()
                try { video?.pause() } catch (_: Exception) { }
                Dlna.enviar(ctx, tv, item, pos)
                alCerrar()
            }) { Text(tv.nombre) }
        }
    }
}
