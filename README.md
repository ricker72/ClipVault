# Tiktok Downloader

App Android para descargar videos, imágenes y audio de TikTok sin marca de agua, inspirada en el flujo de un servicio de conversión público. Construida con **Kotlin + Jetpack Compose**.

## Características

- Intro animada con gradiente, partículas, logo y nombre de la app animados (botón **Omitir**).
- Pegar un enlace de TikTok desde el portapapeles y resolverlo automáticamente.
- Vista previa antes de descargar: fragmento en bucle para MP4, imagen concreta para carruseles y preview del video original para MP3.
- Descarga en tres formatos: **MP4**, **Imágenes HD** y **MP3**.
- Pantalla de descarga con progreso en tiempo real, tamaño, estado y acciones de abrir/cancelar.
- Descargas guardadas en `Descargas/ssdownloader/`.
- Diseño Edge-to-Edge con padding de insets seguros (status bar y navigation bar).
- Iconografía `Rounded` en toda la interfaz e icono de lanzador vectorial centrado dentro de la zona segura de Android.
- Solo se compila/distribuye la variante **release**.

## Requisitos

- Android Studio Ladybug (2024.2.1) o superior
- JDK 17+
- Android SDK 35
- `minSdk = 24`

## Compilar

Se genera únicamente el APK de release, firmado con el `debug.keystore` local para que sea instalable:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
.\gradlew.bat clean :app:testDebugUnitTest :app:lintDebug assembleRelease --no-daemon
```

APK resultante:

```text
app\build\outputs\apk\release\ssdownloader.apk
```

Instalar:

```powershell
adb install app\build\outputs\apk\release\ssdownloader.apk
```

> La firma usa el keystore de depuración de Android, por lo que **no es válida para Google Play**. Para publicar, genera un keystore propio y actualiza `signingConfigs` en `app/build.gradle.kts`.

## Permisos

- `INTERNET` y `ACCESS_NETWORK_STATE`: resolución y descarga.
- `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_AUDIO`, `READ_EXTERNAL_STORAGE` (≤ 32) y `WRITE_EXTERNAL_STORAGE` (≤ 28): acceso a galería.
- `POST_NOTIFICATIONS`: se solicita en runtime desde API 33 para las notificaciones de `DownloadManager`.
- `RECORD_AUDIO`: declarado, pero la app no graba audio; se eliminó su uso en la petición runtime.

## Estructura del proyecto

```text
SSSTikApp/
├── app/
│   ├── src/main/
│   │   ├── java/com/tiktokdownloader/app/
│   │   │   ├── MainActivity.kt            # Edge-to-Edge, permisos y navegación
│   │   │   ├── data/
│   │   │   │   ├── DownloadMedia.kt       # Modelo de medios resueltos
│   │   │   │   ├── DownloadLauncher.kt    # Encolado en DownloadManager
│   │   │   │   ├── DownloadPaths.kt       # Ruta Descargas/ssdownloader/
│   │   │   │   ├── DownloadPreview.kt     # Carátula por formato
│   │   │   │   ├── ServiceUrls.kt         # URL del servicio ofuscada en Base64
│   │   │   │   └── SsstikRepository.kt    # Resolución y parseo del HTML
│   │   │   └── ui/
│   │   │       ├── AppLogo.kt
│   │   │       ├── IntroScreen.kt
│   │   │       ├── HomeScreen.kt
│   │   │       ├── DownloadScreen.kt
│   │   │       └── theme/
│   │   └── res/                           # Iconos, colores y tema
│   └── build.gradle.kts
├── tools/
│   └── generate_launcher_icons.py         # Generador del icono (requiere Pillow)
├── .gitignore
├── LICENSE
├── settings.gradle.kts
└── gradle.properties
```

## Icono de lanzador

Los PNG legacy, el foreground adaptativo y los XML vectoriales se generan desde una única definición geométrica:

```powershell
python tools/generate_launcher_icons.py
python tools/generate_launcher_icons.py --check
```

El chequeo verifica que todo el arte queda dentro del radio seguro del 66 % del lienzo y que el icono cuadrado es totalmente opaco. No es necesario ejecutarlo para compilar la app.

## Notas importantes

- El endpoint `/abc` del servicio es privado: si cambia su HTML o añade anti-bot, habrá que ajustar el parser.
- Solo funcionan enlaces públicos de TikTok.
- El nombre y el paquete incluyen “Tiktok”; revisa consideraciones de marca antes de publicar.
- Usa la app de forma responsable y respeta los derechos de autor.

## Colores usados

| Color        | Hex       | Uso                     |
|--------------|-----------|-------------------------|
| TikTok Pink  | `#FE2C55` | Botón principal e icono |
| TikTok Cyan  | `#25F4EE` | Acentos y gradientes    |
| TikTok Purple| `#7B2FF7` | Intro y formatos        |
| Black        | `#000000` | Fondo                   |
| Dark         | `#121212` | Superficies             |

## Licencia

MIT. Consulta [LICENSE](LICENSE).
