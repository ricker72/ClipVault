<div align="center">

![ClipVault — banner animado](docs/assets/banner.gif)

<h1><font color="#FE2C55">ClipVault</font></h1>

<p><font color="#25F4EE"><strong>Videos, imágenes y audio en un solo lugar · 100 % en tu dispositivo</strong></font></p>

![Kotlin](https://img.shields.io/badge/Kotlin-JetBrains-7F52FF?logo=kotlin&logoColor=white&style=flat-square)
![Jetpack Compose](https://img.shields.io/badge/Compose-Material%203-4285F4?logo=android&logoColor=white&style=flat-square)
![Android](https://img.shields.io/badge/Android-24%2B-3DDC84?logo=android&logoColor=white&style=flat-square)
![Versión](https://img.shields.io/badge/Version-2.2-FE2C55?style=flat-square)
![Licencia](https://img.shields.io/badge/License-MIT-25F4EE?style=flat-square)
![Analytics](https://img.shields.io/badge/Analytics-None-2E7D32?style=flat-square)
[![Android CI](https://github.com/ricker72/ClipVault/actions/workflows/android-ci.yml/badge.svg)](https://github.com/ricker72/ClipVault/actions/workflows/android-ci.yml)
![Tráfico](https://img.shields.io/badge/Traffic-HTTPS%20only-1E88E5?style=flat-square)
![Plataformas](https://img.shields.io/badge/Platforms-3-7B2FF7?style=flat-square)
![Audio](https://img.shields.io/badge/Vista%20previa-con%20audio-7B2FF7?style=flat-square)
![Calidad](https://img.shields.io/badge/Calidad-HD%20primero-FE2C55?style=flat-square)
![Sin fines de lucro](https://img.shields.io/badge/Comunidad-Sin%20fines%20de%20lucro-2E7D32?style=flat-square)

**Paquete:** `io.github.ricker72.clipvault` · **SDK mínimo:** 24 · **SDK objetivo:** 35

</div>

---

## ✨ Qué hace

> <font color="#FE2C55">**ClipVault**</font> resuelve un enlace que pegas y te deja elegir qué archivo quieres guardar. No pide cuenta, no muestra publicidad y no guarda historial de enlaces.

- 🎬 **Intro animada** con degradado, partículas, logo y título animados, con botón **Omitir**.
- 🧭 **Selector de plataforma** con identidad visual propia para cada una.
- 🔗 **Pegado automático** del enlace desde el portapapeles y validación antes de resolverlo.
- 🖼️ **Vista previa real:** clip en bucle para MP4, imagen concreta para carruseles y carátula del video original para MP3.
- ⬇️ **Formatos por plataforma:** MP4, imágenes HD y audio, con selector de calidad en YouTube y TikTok.
- 🎚️ **YouTube HD local:** cuando el vídeo lo ofrece, puedes elegir 1080p, 720p o 480p; la app descarga vídeo y audio por separado y los une en el dispositivo.
- 🔁 **Método propio de respaldo:** si el servicio principal de TikTok o Facebook falla, la app puede leer la página pública del contenido y extraer el MP4, las imágenes o el audio que la plataforma expone. Solo se ejecuta después de que lo autorices.
- 📊 **Seguimiento en vivo:** progreso, tamaño, estado —incluido **en pausa** y «Uniendo audio y vídeo…»— y acciones de abrir o cancelar.
- 📂 **Salida ordenada:** todo queda en `Descargas/clipvault/` de tu dispositivo.
- 📱 **Edge-to-Edge:** respeta `WindowInsets.safeDrawing` para status bar y navigation bar.
- 🎨 **Iconografía `Rounded`** en toda la interfaz e icono de lanzador vectorial centrado en el área segura.
- ✅ **Calidad verificada:** 170 pruebas JVM, 74 pruebas instrumentadas en dispositivo, lint sin errores y APK de release instalable.

## 🎬 Flujo de uso

```text
Intro animada  →  Selector de plataforma  →  Pegar enlace
       →  Vista previa  →  Elegir formato  →  Descarga y seguimiento
```

<details>
<summary><font color="#25F4EE">🔎 Ver detalle del flujo</font></summary>

1. La intro se muestra al abrir la app y se puede omitir.
2. El selector elige la plataforma; el color del tema cambia con ella.
3. La app valida el enlace: exige HTTPS, rechaza credenciales embebidas y comprueba el dominio.
4. Se resuelve el contenido y se muestra una vista previa acorde al formato elegido.
5. `DownloadManager` encola el archivo y la pantalla consulta su progreso hasta completarlo, pausarlo o cancelarlo.
6. Si el método principal de TikTok o Facebook falla, la app pide autorización antes de usar el método propio; puedes recordar la decisión o cambiarla en **Ajustes › Descargas**.

</details>

## ✅ Estado de la versión 2.2

| Verificación | Resultado |
|---|---|
| Pruebas JVM | **170 tests · 0 fallos** |
| Pruebas instrumentadas | **74 tests en dispositivo · 0 fallos** |
| Lint de Android | **0 errores** (42 avisos preexistentes de iconos) |
| APK de release | `clipvault.apk` generado, firmado e instalable |
| Método propio | TikTok (MP4/imágenes/audio) y Facebook (HD/SD/portada) |

## 🧩 Plataformas soportadas

| Plataforma | Identidad | Formatos disponibles |
|---|---|---|
| 📱 TikTok | <font color="#FE2C55">● Rosa</font> | MP4 · Imágenes HD · MP3 · Vista previa con audio |
| 📺 YouTube | <font color="#FF0000">● Rojo</font> | MP4 360p/480p/720p/1080p* · Audio M4A (etiquetado MP3) |
| 👍 Facebook | <font color="#1877F2">● Azul</font> | MP4 · HD · Calidades mejor primero |

\* Las calidades HD dependen de lo que el vídeo ofrezca públicamente. Si una calidad no está disponible o no puede validarse con seguridad, no se muestra.

> En TikTok y Facebook, el método principal se intenta primero. Si falla, la app te pregunta si quieres probar el **método propio**; puedes recordar la decisión o cambiarla en **Ajustes › Descargas**. El método propio solo lee contenido público y no inicia sesión ni evita verificaciones.

> El flujo de descarga es compartido: cambia la resolución y el tema, no la forma de usar la app.

> En YouTube, las calidades HD se descargan como **vídeo MP4/AVC + audio MP4/AAC** y se unen localmente con `MediaMuxer`/`MediaExtractor`, sin recodificar. El archivo de audio suelto se guarda como `.m4a`; la interfaz lo etiqueta como «MP3» por familiaridad.

## 🏗️ Arquitectura del código

Construida con **Kotlin**, **Jetpack Compose**, **Material 3** y **Coil**. Sin frameworks de navegación pesados: la navegación es un `when` sobre un sealed `Screen`.

<details>
<summary><font color="#7B2FF7">📁 Ver mapa de capas</font></summary>

```text
app/src/main/java/io/github/ricker72/clipvault/
├── MainActivity.kt                 # Edge-to-Edge, permisos y navegación
├── data/
│   ├── AllowedHosts.kt             # Lista blanca: HTTPS, host y credenciales
│   ├── SafeHttp.kt                 # Conexiones, POST y descargas 200/206 validadas
│   ├── SafeDownload.kt             # Descarga a archivo con progreso y cancelación
│   ├── ServiceUrls.kt              # Hosts y rutas ofuscados
│   ├── JsonSupport.kt              # Parseo JSON mínimo sin dependencias
│   ├── SignedRequestValidation.kt  # Cabeceras saneadas y errores de verificación
│   ├── Platform.kt                 # Dominios, enlaces e id de vídeo
│   ├── PlatformResolvers.kt        # Registro y cadena método principal → propio
│   ├── FacebookResolver.kt         # Método principal de Facebook
│   ├── TikTokNativeResolver.kt     # Método propio de TikTok (página pública)
│   ├── FacebookNativeResolver.kt   # Método propio de Facebook (página pública)
│   ├── TrustedPageClient.kt        # GET de páginas públicas con lista blanca
│   ├── YouTubeInnertubeClient.kt   # POST directo al reproductor de YouTube
│   ├── YouTubeResolver.kt          # Calidades HD, validación y fallback progresivo
│   ├── DownloadLauncher.kt         # Encolado en DownloadManager
│   ├── DownloadPaths.kt            # Ruta Descargas/clipvault/
│   ├── DownloadMedia.kt / VideoQuality.kt
│   ├── DownloadPreview.kt          # Carátula por formato
│   ├── DownloadSource.kt / DownloadStatus.kt
│   └── HdDownloadRepository.kt     # Estado del trabajo HD
├── media/
│   ├── DashMuxer.kt                # Une vídeo+audio en MP4 sin recodificar
│   └── MediaPublisher.kt           # Publica en Descargas/clipvault/
├── service/
│   └── HdDownloadService.kt        # Servicio en primer plano para descargas HD
└── ui/
    ├── IntroScreen.kt
    ├── PlatformSelectorScreen.kt
    ├── DownloadHubScreen.kt        # Enlace, vista previa, calidades y formatos
    ├── DownloadScreen.kt           # Progreso, muxing y acciones
    ├── FallbackConsentDialog.kt    # Autorización antes del método propio
    ├── PrivacyDialog.kt
    ├── AppLogo.kt
    └── theme/                      # Color.kt y Theme.kt

app/src/test/          # Pruebas JVM (JUnit + MockWebServer)
app/src/androidTest/   # Navegación Compose, sin cargar sitios externos
tools/                 # Generadores del icono y de estos assets animados
docs/assets/           # banner.gif y privacy.gif
```

</details>

### Decisiones de diseño

- **Una sola fuente de verdad para URLs:** `AllowedHosts` valida esquema, credenciales y host antes de cada salto de red.
- **POST sin reenvío:** el cuerpo de la petición no se propaga a una redirección.
- **YouTube sin vista web:** Kotlin consulta directamente el reproductor con el perfil público de Android; no hay cookies, claves de API ni tokens.
- **HD local, sin servidor:** las calidades adaptativas se descargan con validación host por host, se unen con `MediaMuxer` y se publican en `Descargas/clipvault/`.
- **Método propio solo con permiso:** el respaldo de TikTok y Facebook nunca se ejecuta en silencio. La política `ASK` muestra un diálogo; `ALLOW` y `DENY` se guardan en Ajustes.
- **Contenido público:** el método propio lee la página pública y descarta cualquier URL fuera de la lista blanca de la plataforma. No usa cuentas, cookies de sesión ni intenta resolver captchas.
- **Verificación respetada:** si el servicio pide captcha o challenge, la app falla con un mensaje limpio en lugar de intentar evadirlo.
- **Estados explícitos:** la UI distingue descarga, pausa, error y post-proceso de muxing.
- **Notificaciones bajo demanda:** se piden solo cuando inicias una descarga, no al abrir la app.

## 🔐 Seguridad y privacidad

| Control | Estado |
|---|---|
| Sin cuenta, analytics, publicidad ni rastreadores | <font color="#2E7D32">**Activo**</font> |
| HTTPS obligatorio · texto claro bloqueado | <font color="#2E7D32">**Activo**</font> |
| Hosts permitidos y credenciales rechazadas | <font color="#2E7D32">**Activo**</font> |
| Redirecciones validadas · POST sin body en redirect | <font color="#2E7D32">**Activo**</font> |
| Descargas HD validadas por host (200/206) y mux local | <font color="#2E7D32">**Activo**</font> |
| YouTube sin vista web, cookies ni tokens · verificación no evadida | <font color="#2E7D32">**Activo**</font> |
| Método propio solo tras autorización · solo contenido público | <font color="#2E7D32">**Activo**</font> |
| Sin logs con enlaces · backup desactivado | <font color="#2E7D32">**Activo**</font> |

<details>
<summary><font color="#2E7D32">🛡️ Ver controles aplicados</font></summary>

- `network_security_config.xml` + `usesCleartextTraffic="false"`.
- `allowBackup="false"` y `fullBackupContent="false"`.
- Permisos: `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS` (bajo demanda), `FOREGROUND_SERVICE`/`FOREGROUND_SERVICE_DATA_SYNC` para descargas HD, y `WRITE_EXTERNAL_STORAGE` solo hasta API 28.
- YouTube se resuelve con `POST` HTTPS directo desde Kotlin; la petición sólo lleva el contexto del cliente y el id validado del vídeo.
- Las descargas HD usan GET validados contra la lista blanca, aceptan `200/206`, y no siguen redirecciones a hosts no permitidos.
- Si YouTube devuelve `LOGIN_REQUIRED` u otra verificación, se muestra un error claro; la app no intenta sortearla.
- Los hosts del código y de las pruebas están ofuscados: **0 hosts en claro** en `app/src` y en el APK.

</details>

La política completa está en [PRIVACY_POLICY.md](PRIVACY_POLICY.md) y también dentro de la app, en el icono de privacidad de la cabecera.

## ⚠️ Limitaciones conocidas

- **Disponibilidad por vídeo:** no todos los vídeos exponen 1080p/720p/480p o pistas MP4/AVC compatibles.
- **Método propio:** funciona con contenido público que la plataforma exponga en su página; no accede a contenido privado, con inicio de sesión o protegido por verificación.
- **Formatos/cifrado:** se rechazan formatos no compatibles con MP4/Muxer y URLs que no se puedan validar con seguridad.
- **Rendimiento:** la descarga HD puede tardar más que 360p porque baja dos pistas y las une localmente; el caudal depende del CDN y de la red del dispositivo.
- **Almacenamiento:** en Android 7–9 se usa permiso de almacenamiento legado para escribir en `Descargas/clipvault/`.

## 🛠️ Compilación

**Requisitos:** Android Studio Ladybug (2024.2.1) o superior · JDK 17+ · Android SDK 35.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
.\gradlew.bat clean :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest assembleRelease --no-daemon --console=plain
```

APK resultante:

```text
app\build\outputs\apk\release\clipvault.apk
```

```powershell
adb install -r app\build\outputs\apk\release\clipvault.apk
```

> La variante release se firma con el `debug.keystore` local, así que este comando actualiza una instalación previa sin desinstalarla. Requiere depuración USB activa y el dispositivo autorizado en `adb devices`.

## 🔁 Integración continua

- **Android CI** (`push`/`pull request` a `main` y ejecución manual): unit tests, lint, compilación de pruebas instrumentadas y APK de release. El APK se publica como artefacto `clipvault-apk`.
- **Android instrumented tests** (ejecución manual): ejecuta `connectedDebugAndroidTest` en un emulador API 35 y publica los resultados como artefacto.

Los workflows están en `.github/workflows/`. Puedes reproducir la validación principal en local con el comando de compilación anterior.

<details>
<summary><font color="#FE2C55">✍️ Detalles de la firma</font></summary>

La variante release se firma con el `debug.keystore` local para que el APK sea instalable de inmediato. Por eso **no es válido para Google Play**: para publicar, genera tu propio keystore y actualiza `signingConfigs` en `app/build.gradle.kts`.

El nombre del artefacto se fija en Gradle como `clipvault.apk`; no se genera `app-release.apk`.

</details>

## 🎨 Paleta de color

| Uso | Muestra | Hex |
|---|---|---|
| Principal | <font color="#FE2C55">████████</font> | `#FE2C55` |
| Acento frío | <font color="#25F4EE">████████</font> | `#25F4EE` |
| Intro y formatos | <font color="#7B2FF7">████████</font> | `#7B2FF7` |
| Fondo | <font color="#000000">████████</font> | `#000000` |
| Superficies | <font color="#121212">████████</font> | `#121212` |

> Las muestras usan `<font color>`; si un cliente Markdown las sanea, los mismos colores están horneados en el banner animado y en los badges.

## 👤 Creador

> **Creado y mantenido por** <font color="#FE2C55">Reymundo @Ricker</font><br>
> **GitHub:** [github.com/ricker72](https://github.com/ricker72)<br>
> **Licencia:** [MIT](LICENSE)

## 📄 Licencia

Distribuido bajo licencia [MIT](LICENSE). Úsalo de forma responsable y respeta los derechos de autor del contenido que descargues.

---

<p align="center"><font color="#7B2FF7">Proyecto creado por @Ricker para la comunidad y sin motivos de lucro.</font></p>
```
