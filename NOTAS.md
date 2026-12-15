# galeria-telegram
Repo GitHub: galeria-telegram. Kotlin + Jetpack Compose, ~12.4k líneas, arm64-v8a.
Usa tdl-coroutines (TDLib), ML Kit, Media3, WorkManager.

## Hecho
- Añadida medición temporal en Miniaturas.kt/MainActivity.kt.
- Revisión inicial para migrar partes a Rust (sin cambios de código aún).

## Candidatos a Rust (núcleo nativo vía JNI/UniFFI, UI sigue en Kotlin)
1. Miniaturas.kt: decodificar/redimensionar + caché
2. Privada.kt / Subidor.kt: cifrado y hash
3. EditorRender.kt: procesado de imagen

## Falta
- Medición temporal en curso (Medida.kt + Toast cada 40 miniaturas: red/TDLib vs decodificación). Anotar resultado y quitar Medida.kt.
- Medir primero dónde está el cuello de botella real.
- Añadir cargo-ndk al build (GitHub Actions).

## Cómo probar
- Compilar en GitHub Actions; instalar app-debug.apk.
