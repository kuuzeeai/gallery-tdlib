package com.kuzeai.galeriatelegram

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import org.json.JSONArray
import org.json.JSONObject

/**
 * Configuración de la app que viaja en la copia del canal «Mi Galería»: apariencia, fondo, orden de
 * las burbujas, portadas, reproducción y carpetas ignoradas. No incluye lo que depende del
 * teléfono (permisos, subida automática, sesión).
 */
object AjustesApp {
    /** Sube cada vez que cambia un ajuste guardado, para disparar la copia al canal. */
    val version = mutableIntStateOf(0)

    // b = booleano, i = entero, s = texto, S = lista de textos
    private val TIPOS = linkedMapOf(
        "tema_modo" to 'i',
        "paleta" to 'i',
        "modo_fondo" to 'i',
        "orden_burbujas" to 's',
        "portadas_albumes" to 's',
        "carpetas_ignoradas" to 'S',
        "solo_wifi" to 'b',
        "controles_tactiles" to 'b',
        "modo_reels" to 'b',
        "reproduccion_automatica" to 'b',
        "reanudar_videos" to 'b',
        "reels_aleatorio" to 'b'
    )

    private var oyente: SharedPreferences.OnSharedPreferenceChangeListener? = null

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("galeria", Context.MODE_PRIVATE)

    /** Avisa (version) cuando cambia cualquiera de estos ajustes. */
    fun vigilar(ctx: Context) {
        if (oyente != null) return
        val o = SharedPreferences.OnSharedPreferenceChangeListener { _, clave ->
            if (clave in TIPOS) version.intValue++
        }
        oyente = o
        prefs(ctx).registerOnSharedPreferenceChangeListener(o)
    }

    /** Solo los ajustes que el usuario ya cambió alguna vez. */
    fun leer(ctx: Context): Map<String, Any> {
        val p = prefs(ctx)
        val m = LinkedHashMap<String, Any>()
        for ((k, t) in TIPOS) {
            if (!p.contains(k)) continue
            try {
                when (t) {
                    'b' -> m[k] = p.getBoolean(k, false)
                    'i' -> m[k] = p.getInt(k, 0)
                    's' -> m[k] = p.getString(k, "") ?: ""
                    else -> m[k] = (p.getStringSet(k, emptySet()) ?: emptySet()).sorted()
                }
            } catch (e: ClassCastException) {
                // valor con otro tipo: se ignora
            }
        }
        return m
    }

    fun aJson(m: Map<String, Any>): JSONObject {
        val o = JSONObject()
        for ((k, v) in m) {
            if (v is List<*>) o.put(k, JSONArray(v)) else o.put(k, v)
        }
        return o
    }

    fun deJson(o: JSONObject?): Map<String, Any> {
        if (o == null) return emptyMap()
        val m = LinkedHashMap<String, Any>()
        for ((k, t) in TIPOS) {
            if (!o.has(k)) continue
            try {
                when (t) {
                    'b' -> m[k] = o.getBoolean(k)
                    'i' -> m[k] = o.getInt(k)
                    's' -> m[k] = o.getString(k)
                    else -> {
                        val a = o.getJSONArray(k)
                        m[k] = List(a.length()) { a.getString(it) }
                    }
                }
            } catch (e: Exception) {
                // ajuste dañado: se ignora
            }
        }
        return m
    }

    /** Aplica lo restaurado; tema, paleta y fondo se actualizan al instante. */
    @Suppress("UNCHECKED_CAST")
    fun aplicar(ctx: Context, m: Map<String, Any>) {
        val e = prefs(ctx).edit()
        for ((k, v) in m) {
            when (k) {
                "tema_modo" -> Apariencia.fijarModo(ctx, v as Int)
                "paleta" -> Apariencia.fijarPaleta(ctx, v as Int)
                "modo_fondo" -> Fondo.fijar(ctx, v as Int)
                else -> when (TIPOS[k]) {
                    'b' -> e.putBoolean(k, v as Boolean)
                    'i' -> e.putInt(k, v as Int)
                    's' -> e.putString(k, v as String)
                    'S' -> e.putStringSet(k, (v as List<String>).toSet())
                }
            }
        }
        e.apply()
    }
}
