# Gallery TDLib (antes galeria-telegram)
Repo GitHub: gallery-tdlib. Kotlin + Jetpack Compose, ~12.4k líneas, arm64-v8a.
Usa tdl-coroutines (TDLib), ML Kit, Media3, WorkManager.

## Hecho
- 15-dic: Almacenamiento (burbuja en Álbumes) ahora tiene liberar, limpiar y carpetas; ya no está en Ajustes. La carpeta privada (ids + hash de la clave) se respalda en el mismo JSON de favoritos y álbumes, se sube sola a los 20 s del cambio y borra la copia anterior.
- 15-dic: burbuja Almacenamiento en Álbumes (ventana con anillo, VentanaAlmacenamiento.kt); Ajustes por secciones y un panel abierto a la vez; carpeta privada abre el teclado sola. Sin probar en celular.
- 15-dic (noche, sin probar): Almacenamiento ahora es pantalla propia (PantallaAlmacenamiento en VentanaAlmacenamiento.kt): anillo del teléfono + fotos/videos del canal (conteo, peso, barra) + lo que más pesa + limpiar/liberar/carpetas. Expansion.kt: Crece (pantalla que crece desde la burbuja tocada, usada en Privada, Capturas, Papelera, Almacenamiento; Favoritos y Ajustes con CapaPestana crece=true) y aparece() (entrada escalonada). Ajustes sin Papelera ni "Favoritos, álbumes y privada" (la restauración es automática al iniciar sesión; PanelDatos.kt queda sin uso).
- 16-dic (sin probar): álbum crece desde su tarjeta (Albumes.kt, Crece + registraToque). Ajustes: filas que abren pantalla propia (PantallasAjustes.kt: PantallaAjuste con cabecera, SeccionAjuste con entrada escalonada; Copia, Apariencia, Reproducción). Apariencia.kt: tema (Sistema/Claro/Oscuro/Negro) y paleta propia (8 paletas suaves por tono, Orion=255; Sistema=Material You); AppTheme las usa.
- 16-dic (sin probar): DialogoApp.kt reemplaza todos los AlertDialog (entrada con rebote, esquinas redondas). TarjetaPerfil.kt: tarjeta de identidad metálica (entra girando, flota, brillo, se inclina con el dedo) y PantallaPerfil; se abre tocando la tarjeta de perfil en Ajustes. SelectorFondo ahora con muestras visuales (VistaFondo). Carrusel: fotos del día elegidas por hash(id, día), estables y cambian a medianoche (Cuadricula.kt).
- 16-dic: arreglado fallo de compilación (faltaba import animateFloat en FondoVivo.kt y TarjetaPerfil.kt).
- 16-dic (sin probar): tarjeta de identidad dentro de Ajustes (TarjetaPerfilAjustes, toca → PantallaPerfil); filas de ajustes sin flecha. "USR #" = id de usuario de Telegram.
- 16-dic (sin probar): perfil propio. PerfilPersonal.kt: PerfilLocal (nombre + foto 320px en filesDir/perfil.jpg; viaja en el JSON de RespaldoDatos como perfil_nombre/perfil_foto base64), EditorPerfil, PantallaBienvenida (3 hojas con pager, sale una vez tras restaurar; si la copia trae perfil no sale). PantallaPerfil: botón "Editar perfil" (DialogoApp). Perfil.kt: base de Telegram + pNombre/pFoto → combinar(). Tarjeta en Ajustes sin recorte ni texto de espacio (el espacio sale solo en PantallaPerfil).
- 16-dic (sin probar): el respaldo del canal (RespaldoDatos) ahora incluye papelera (id→momento) y ajustes de la app (AjustesApp.kt: tema, paleta, fondo, orden burbujas, portadas, carpetas ignoradas, solo_wifi, reproducción). NO incluye subida automática (depende de permisos del teléfono). AjustesApp.vigilar() sube un contador al cambiar un ajuste y dispara la subida a los 20 s.
- 16-dic (sin probar): presentación en 2 modos (PantallaBienvenida(0) antes de iniciar sesión, solo la primera vez tras instalar; (1) perfil tras restaurar). Acceso.kt reemplaza PantallaAcceso: país con selector (libphonenumber, bandera, búsqueda), "+" y código aparte, número con formato, pasos animados, código en casillas con envío automático y detección (portapapeles reciente + SMS User Consent de Google, dep. play-services-auth-api-phone), contraseña con pista. TelegramAuth: infoCodigo y pista. Sin reenviar código ni cambiar número.
- 16-dic (sin probar): nombre "Gallery" (manifest, login, notificación; las carpetas Pictures/TeleGalería y el JSON TeleGaleria_datos.json no se tocan para no romper lo ya descargado/respaldado). Versión 1.1.0 (code 4). build.yml sube Gallery-<versión>.apk. Ajustes: círculo arriba a la derecha → Acerca.kt (versión, enlace GitHub kuuzeeai/gallery-tdlib, cerrar sesión: sube copia forzada, logOut, borra prefs y reinicia el proceso). Sin fila de canal de Telegram.
- 16-dic (sin probar): icono de la app elegible. 5 activity-alias en el manifest (IconoBlanco predeterminado, Negro, Azul, Rosa, Noche); cada uno usa mipmap-anydpi/ic_launcher_<n>.xml con drawable-nodpi/ic_icono_<n>.jpg (768 px) y ic_vista_<n>.jpg para el selector. IconoApp.kt (fijar/actual) y SelectorIcono en Apariencia ("Icono de la app"). Versión 1.2.0 (code 5). Capturas difuminadas en docs/capturas y en el README; descripción y temas del repo puestos.
- Medición temporal hecha y retirada.
- Revisión inicial para migrar partes a Rust (sin cambios de código aún).

## Candidatos a Rust (núcleo nativo vía JNI/UniFFI, UI sigue en Kotlin)
1. Miniaturas.kt: decodificar/redimensionar + caché
2. Privada.kt / Subidor.kt: cifrado y hash
3. EditorRender.kt: procesado de imagen

## Medición (15-dic, n=40)
- red/TDLib=61ms, decodificación=24ms por miniatura. La decodificación es ~28 %; BitmapFactory ya es nativo, así que Rust ganaría poco. Conclusión: no migrar miniaturas por ahora.

## Falta
- Probar en celular: ventana Almacenamiento, teclado en privada, restauración en teléfono nuevo.
- Probar el cambio de icono en el celular (puede tardar o cerrar la app según el launcher).
- Probar animaciones de entrada y la pantalla Almacenamiento (fotos/videos).
- Publicar nueva release con los cambios del 15-dic.
- Medir primero dónde está el cuello de botella real.
- Añadir cargo-ndk al build (GitHub Actions).

## Cómo probar
- Compilar en GitHub Actions; instalar app-debug.apk.
