# Gallery TDLib

Galería de fotos y videos para Android que guarda tu respaldo en **Telegram**, usando [TDLib](https://github.com/tdlib/td) (la biblioteca oficial de Telegram para crear clientes).

Tus archivos van a un canal tuyo de Telegram: sin servidor propio, sin suscripción, y los ves desde cualquier dispositivo donde tengas Telegram.

> Proyecto personal y no oficial. No está afiliado ni respaldado por Telegram.

## Qué hace

- **Respaldo en Telegram:** sube fotos y videos a un canal tuyo, de forma manual o automática en segundo plano.
- **Galería completa:** cuadrícula con miniaturas, álbumes, favoritos, capturas de pantalla y papelera.
- **Visor:** gestos para fotos y video, reproducción y streaming de lo que está en Telegram.
- **Editor:** edita fotos y recorta o procesa video (Media3).
- **Etiquetado por IA:** reconoce el contenido de las fotos en el dispositivo (ML Kit) para buscarlas.
- **Carpeta privada** y carpetas ignoradas.
- **Liberar espacio y limpieza:** borra del teléfono lo que ya está respaldado.
- **Material 3** con temas, animaciones y fondo vivo.
- **Icono a elegir:** cinco iconos para la app (Ajustes → Apariencia).

## Capturas

<p align="center">
  <img src="docs/capturas/1-galeria.jpg" width="19%" alt="Galería">
  <img src="docs/capturas/2-linea-de-tiempo.jpg" width="19%" alt="Línea de tiempo">
  <img src="docs/capturas/3-albumes.jpg" width="19%" alt="Álbumes">
  <img src="docs/capturas/4-album.jpg" width="19%" alt="Álbum">
  <img src="docs/capturas/5-ajustes.jpg" width="19%" alt="Ajustes">
</p>

_Las miniaturas están difuminadas por privacidad._

## Tecnología

| | |
|---|---|
| Lenguaje / UI | Kotlin, Jetpack Compose, Material 3 |
| Telegram | TDLib vía [tdl-coroutines](https://github.com/g000sha256/tdl-coroutines) |
| Medios | Media3 (ExoPlayer, Transformer) |
| IA en el dispositivo | ML Kit Image Labeling |
| Segundo plano | WorkManager y servicios |
| Android | 8.0+ (minSdk 26), arm64-v8a |

## Compilar

La compilación pesada se hace en GitHub Actions (`.github/workflows/build.yml`).
Corre el workflow y baja `app-debug.apk` de los artefactos.

## Uso

1. Instala el APK e inicia sesión con tu número de Telegram.
2. La app crea o reutiliza un canal para el respaldo.
3. Elige qué subir o activa el respaldo automático.

## Estado

En desarrollo. Mira [NOTAS.md](NOTAS.md) para lo hecho y lo pendiente.
