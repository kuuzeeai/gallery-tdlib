# Gallery TDLib (antes galeria-telegram)
Repo GitHub: gallery-tdlib. Kotlin + Jetpack Compose, ~12.4k líneas, arm64-v8a.
Usa tdl-coroutines (TDLib), ML Kit, Media3, WorkManager.

## Hecho
- 15-dic: Almacenamiento (burbuja en Álbumes) ahora tiene liberar, limpiar y carpetas; ya no está en Ajustes. La carpeta privada (ids + hash de la clave) se respalda en el mismo JSON de favoritos y álbumes, se sube sola a los 20 s del cambio y borra la copia anterior.
- 15-dic: burbuja Almacenamiento en Álbumes (ventana con anillo, VentanaAlmacenamiento.kt); Ajustes por secciones y un panel abierto a la vez; carpeta privada abre el teclado sola. Sin probar en celular.
- Medición temporal hecha y retirada.
- Revisión inicial para migrar partes a Rust (sin cambios de código aún).

## Candidatos a Rust (núcleo nativo vía JNI/UniFFI, UI sigue en Kotlin)
1. Miniaturas.kt: decodificar/redimensionar + caché
2. Privada.kt / Subidor.kt: cifrado y hash
3. EditorRender.kt: procesado de imagen

## Medición (15-dic, n=40)
- red/TDLib=61ms, decodificación=24ms por miniatura. La decodificación es ~28 %; BitmapFactory ya es nativo, así que Rust ganaría poco. Conclusión: no migrar miniaturas por ahora.

## Falta
- Medir primero dónde está el cuello de botella real.
- Añadir cargo-ndk al build (GitHub Actions).

## Cómo probar
- Compilar en GitHub Actions; instalar app-debug.apk.
