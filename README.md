<div align="center">

![ClipVault — banner animado](docs/assets/banner.gif)

<h1><font color="#FE2C55">ClipVault</font></h1>

<p><font color="#25F4EE"><strong>Videos, imágenes y audio en un solo lugar · 100 % en tu dispositivo</strong></font></p>

![Kotlin](https://img.shields.io/badge/Kotlin-JetBrains-7F52FF?logo=kotlin&logoColor=white&style=flat-square)
![Jetpack Compose](https://img.shields.io/badge/Compose-Material%203-4285F4?logo=android&logoColor=white&style=flat-square)
![Android](https://img.shields.io/badge/Android-24%2B-3DDC84?logo=android&logoColor=white&style=flat-square)
![Versión](https://img.shields.io/badge/Version-2.3-FE2C55?style=flat-square)
![Licencia](https://img.shields.io/badge/License-MIT-25F4EE?style=flat-square)
![Analytics](https://img.shields.io/badge/Analytics-None-2E7D32?style=flat-square)
[![Android CI](https://github.com/ricker72/ClipVault/actions/workflows/android-ci.yml/badge.svg)](https://github.com/ricker72/ClipVault/actions/workflows/android-ci.yml)
![Tráfico](https://img.shields.io/badge/Traffic-HTTPS%20only-1E88E5?style=flat-square)
![Plataformas](https://img.shields.io/badge/Platforms-3-7B2FF7?style=flat-square)
![Idiomas](https://img.shields.io/badge/Idiomas-4-25F4EE?style=flat-square)
![Audio](https://img.shields.io/badge/Vista%20previa-con%20audio-7B2FF7?style=flat-square)
![Calidad](https://img.shields.io/badge/Calidad-HD%20primero-FE2C55?style=flat-square)
![Sin fines de lucro](https://img.shields.io/badge/Comunidad-Sin%20fines%20de%20lucro-2E7D32?style=flat-square)

**Paquete:** `io.github.ricker72.clipvault` · **SDK mínimo:** 24 · **SDK objetivo:** 35 · **Versión:** 2.3 (`versionCode` 5)

</div>

---

## ✨ Qué hace

> <font color="#FE2C55">**ClipVault**</font> resuelve un enlace que pegas y te deja elegir qué archivo quieres guardar. No pide cuenta, no muestra publicidad y no guarda historial de enlaces.

- 🎬 **Intro animada** con degradado, partículas, logo y título animados, con botón **Omitir**.
- 🧭 **Tres pestañas:** **Inicio** (plataforma, enlace y vista previa), **Descargas** (en curso y recientes) y **Ajustes**.
- 🌍 **Interfaz en tu idioma:** Español, English, Português y Русский. Detecta el idioma del dispositivo y permite elegirlo a mano en **Ajustes › Idioma**.
- 🔗 **Pegado automático** del enlace desde el portapapeles y validación antes de resolverlo.
- 🖼️ **Vista previa real:** clip en bucle para MP4, imagen concreta para carruseles y carátula del video original para MP3.
- ⬇️ **Formatos por plataforma:** MP4, imágenes HD y audio, con selector de calidad en YouTube y TikTok.
- 🎚️ **YouTube HD local:** cuando el vídeo lo ofrece, puedes elegir 1080p, 720p o 480p; la app descarga vídeo y audio por separado y los une en el dispositivo.
- 🔁 **Método propio de respaldo:** si el servicio principal de TikTok o Facebook falla, la app puede leer la página pública del contenido y extraer el MP4, las imágenes o el audio que la plataforma expone. Solo se ejecuta después de que lo autorices.
- 📊 **Seguimiento en vivo:** progreso, tamaño, estado —incluido **en pausa** y «Uniendo audio y vídeo…»— y acciones de abrir o cancelar.
- 🗂️ **Historial local de descargas:** hasta 100 registros con miniatura, etiqueta y último estado. No se guardan los enlaces ni las URLs de los medios.
- 🎨 **Apariencia:** tema Sistema, Claro u Oscuro, con opción de **negro puro (AMOLED)**.
- 📂 **Salida ordenada:** todo queda en `Descargas/clipvault/` de tu dispositivo.
- 📱 **Edge-to-Edge:** respeta `WindowInsets.safeDrawing` para status bar y navigation bar.
- ✅ **Calidad verificada:** pruebas JVM e instrumentadas, lint sin errores y APK de release instalable en cada ejecución de CI.

## 🆕 Novedades en 2.3

- 🌍 **Multilenguaje completo.** Menús, toasts, notificaciones HD, errores, historial, vista previa, intro y diálogo de autorización traducidos a Español, English, Português y Русский (con plurales correctos por idioma). Sin dependencias nuevas: recursos en `values`, `values-es`, `values-es-rUS`, `values-pt` y `values-ru`, más `localeConfig` para Android 13+.
- 🧰 **Errores localizados.** Los fallos de red se muestran mediante `LocalizedException`, sin exponer detalles técnicos al usuario.
- 🏷️ **Etiquetas de descarga estructuradas** (`VideoQuality`, `Images`, `Audio`, `Legacy`) para que los registros antiguos del historial también se muestren traducidos.
- 🛠️ **Corrección del manifest para descargas HD.** `HdDownloadService` ahora está declarado con `foregroundServiceType="dataSync"`. Sin esa declaración, `startForegroundService` no encontraba el componente y las descargas HD (1080p/720p/480p) nunca arrancaban.
- 🔐 **Permisos declarados correctamente.** Se añaden `FOREGROUND_SERVICE` y `FOREGROUND_SERVICE_DATA_SYNC` (obligatorios en API 34+ para `startForeground` con tipo `dataSync`) y `WRITE_EXTERNAL_STORAGE` con `maxSdkVersion="28"`, que la app ya solicitaba en Android 7–9 pero el sistema denegaba por no estar declarado.
- 🔢 `versionName` 2.3 · `versionCode` 5.

## 🎬 Flujo de uso

```text
Intro animada  →  Inicio: plataforma + pegar enlace  →  Vista previa
       →  Elegir formato y calidad  →  Descarga y seguimiento  →  Pestaña Descargas
```

<details>
<summary><font color="#25F4EE">🔎 Ver detalle del flujo</font></summary>

1. La intro se muestra al abrir la app y se puede omitir.
2. En **Inicio**, el selector elige la plataforma; el color del tema cambia con ella.
3. La app valida el enlace: exige HTTPS, rechaza credenciales embebidas y comprueba el dominio.
4. Se resuelve el contenido y se muestra una vista previa acorde al formato elegido.
5. `DownloadManager` encola los archivos normales; las calidades HD de YouTube las gestiona `HdDownloadService`, un servicio en primer plano que descarga, une y publica el resultado.
6. La pantalla de progreso consulta el estado hasta completarlo, pausarlo o cancelarlo; después, la descarga queda en **Descargas** con su estado final.
7. Si el método principal de TikTok o Facebook falla, la app pide autorización antes de usar el método propio; puedes recordar la decisión o cambiarla en **Ajustes › Descargas**.
8. El idioma se aplica al abrir la app según el dispositivo; si lo cambias en **Ajustes › Idioma**, la interfaz se recrea al instante con la preferencia guardada.

</details>

## ✅ Estado de la versión 2.3

| Verificación | Resultado |
|---|---|
| Android CI (unit tests · lint · APK release) | **En verde** en la rama `fix/manifest-foreground-service` |
| Última verificación completa documentada (2.2) | **170 pruebas JVM · 74 instrumentadas · 0 fallos** |
| Lint de Android | **0 errores** (avisos preexistentes de iconos) |
| APK de release | `clipvault.apk` generado, firmado e instalable |
| Método propio | TikTok (MP4/imágenes/audio) y Facebook (HD/SD/portada) |
| Descargas HD | Servicio declarado en el manifest; arrancan en API 24–35 |
| Idiomas | es · en-GB · pt · ru · Idioma del sistema |

> Las cifras de pruebas corresponden a la última verificación manual completa (2.2). En 2.3 se añadieron pruebas de ajustes, idioma e historial; el recuento exacto se actualizará con la siguiente verificación en dispositivo.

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

## 🌍 Idiomas

| Idioma | Etiqueta | Recursos |
|---|---|---|
| 🌐 Idioma del sistema | — | Sigue el idioma del dispositivo; si no está soportado, usa el inglés por defecto |
| 🇪🇸 Español (castellano) | `es` | `values-es` (y `values-es-rUS` para variantes latinoamericanas) |
| 🇬🇧 English | `en-GB` | `values` (idioma base) |
| 🇵🇹 Português | `pt` | `values-pt` |
| 🇷🇺 Русский | `ru` | `values-ru`, con plurales one/few/many/other |

- La preferencia se guarda por nombre (`AppLanguage`) para que una futura variante regional no rompa ajustes ya escritos.
- `MainActivity.attachBaseContext` aplica el idioma antes del primer frame; cambiarlo en Ajustes recrea la Activity.
- `res/xml/locales_config.xml` expone los idiomas al selector por app de Android 13+.

## ⚙️ Ajustes

| Sección | Opciones |
|---|---|
| Idioma | Idioma del sistema · Español · English · Português · Русский, con bandera y nombre nativo |
| Apariencia | Sistema · Claro · Oscuro · Negro puro (AMOLED, solo con tema oscuro) |
| Descargas | Preguntar siempre · Permitir automáticamente · No usar el método propio |
| Privacidad | Política de privacidad dentro de la app |
| Acerca de | Versión instalada y descripción |

## 🏗️ Arquitectura del código

Construida con **Kotlin**, **Jetpack Compose**, **Material 3** y **Coil**. Sin frameworks de navegación pesados: la navegación es un `when` sobre un sealed `Screen` y un `AppTab` para las pestañas.

<details>
<summary><font color="#7B2FF7">📁 Ver mapa de capas</font></summary>

```text
app/src/main/java/io/github/ricker72/clipvault/
├── MainActivity.kt                 # Edge-to-Edge, idioma, permisos y navegación
├── data/
│   ├── AllowedHosts.kt             # Lista blanca: HTTPS, host y credenciales
│   ├── SafeHttp.kt                 # Conexiones, POST y descargas 200/206 validadas
│   ├── SafeDownload.kt             # Descarga a archivo con progreso y cancelación
│   ├── ServiceUrls.kt              # Hosts y rutas ofuscados
│   ├── JsonSupport.kt              # Parseo JSON mínimo sin dependencias
│   ├── SignedRequestValidation.kt  # Cabeceras saneadas y errores de verificación
│   ├── HttpOperation.kt            # Nombre localizado de cada operación HTTP
│   ├── LocalizedException.kt       # Errores con recurso de texto, sin detalles técnicos
│   ├── VerificationRequiredException.kt
│   ├── UserAgents.kt
│   ├── TrustedCookieJar.kt         # Cookies de sesión en memoria, sin Domain
│   ├── TrustedPageClient.kt        # GET de páginas públicas con lista blanca
│   ├── Platform.kt                 # Dominios, enlaces e id de vídeo
│   ├── PlatformResolvers.kt        # Registro y cadena método principal → propio
│   ├── SsstikRepository.kt         # Método principal de TikTok
│   ├── FacebookResolver.kt         # Método principal de Facebook
│   ├── TikTokNativeResolver.kt     # Método propio de TikTok (página pública)
│   ├── FacebookNativeResolver.kt   # Método propio de Facebook (página pública)
│   ├── YouTubeInnertubeClient.kt   # POST directo al reproductor de YouTube
│   ├── YouTubeResolver.kt          # Calidades HD, validación y fallback progresivo
│   ├── DownloadLauncher.kt         # Encolado en DownloadManager
│   ├── DownloadPaths.kt            # Ruta Descargas/clipvault/
│   ├── DownloadMedia.kt / VideoQuality.kt
│   ├── DownloadPreview.kt          # Carátula por formato
│   ├── DownloadLabel.kt            # Etiquetas estructuradas (calidad, imágenes, audio)
│   ├── DownloadSource.kt / DownloadStatus.kt
│   ├── DownloadRecord.kt           # Registro persistente de una descarga
│   ├── DownloadRecordCodec.kt      # JSON defensivo; sin URLs de medios
│   ├── DownloadHistoryStore.kt     # Historial en SharedPreferences
│   ├── DownloadRegistry.kt         # Fuente de verdad del historial en memoria
│   ├── HdDownloadRepository.kt     # Estado del trabajo HD
│   ├── AppLanguage.kt              # Idiomas soportados y detección
│   ├── LocaleContext.kt            # Contexto con el idioma elegido
│   ├── AppSettings.kt              # Tema, AMOLED, método propio e idioma
│   ├── SettingsStore.kt            # Preferencias en SharedPreferences
│   └── SettingsRepository.kt       # Estado reactivo de los ajustes
├── media/
│   ├── DashMuxer.kt                # Une vídeo+audio en MP4 sin recodificar
│   └── MediaPublisher.kt           # Publica en Descargas/clipvault/
├── service/
│   └── HdDownloadService.kt        # Servicio en primer plano (dataSync) para HD
└── ui/
    ├── ClipVaultIntroOverlay.kt    # Intro animada con botón Omitir
    ├── HomeScreen.kt               # Plataforma, enlace, vista previa y formatos
    ├── DownloadScreen.kt           # Progreso, muxing y acciones
    ├── FallbackConsentDialog.kt    # Autorización antes del método propio
    ├── PrivacyDialog.kt
    ├── LocalizedText.kt            # Helpers de texto localizado en Compose
    ├── AppLogo.kt / IconPack.kt
    ├── components/                 # Barra inferior, tarjetas, selector, vista previa
    ├── downloads/                  # Pestaña Descargas: lista, tarjetas y acciones
    ├── settings/                   # Pestaña Ajustes
    └── theme/                      # Color, contraste, tipografía, formas y motion

app/src/main/res/
├── values/                # Textos base (English)
├── values-es/ values-es-rUS/ values-pt/ values-ru/
└── xml/                   # locales_config, network_security_config, file_paths

app/src/test/          # Pruebas JVM (JUnit + MockWebServer)
app/src/androidTest/   # Navegación Compose, ajustes e historial; sin cargar sitios externos
tools/                 # Generadores del icono y de estos assets animados
docs/assets/           # banner.gif y privacy.gif
```

</details>

### Decisiones de diseño

- **Una sola fuente de verdad para URLs:** `AllowedHosts` valida esquema, credenciales y host antes de cada salto de red.
- **POST sin reenvío:** el cuerpo de la petición no se propaga a una redirección.
- **YouTube sin vista web:** Kotlin consulta directamente el reproductor con el perfil público de Android; no hay cookies, claves de API ni tokens.
- **HD local, sin servidor:** las calidades adaptativas se descargan con validación host por host, se unen con `MediaMuxer` y se publican en `Descargas/clipvault/`.
- **Servicio en primer plano explícito:** las descargas HD viven en `HdDownloadService`, declarado en el manifest con tipo `dataSync` y con notificación de progreso propia.
- **Método propio solo con permiso:** el respaldo de TikTok y Facebook nunca se ejecuta en silencio. La política `ASK` muestra un diálogo; `ALLOW` y `DENY` se guardan en Ajustes.
- **Contenido público:** el método propio lee la página pública y descarta cualquier URL fuera de la lista blanca de la plataforma. No usa cuentas, cookies de sesión persistentes ni intenta resolver captchas.
- **Verificación respetada:** si el servicio pide captcha o challenge, la app falla con un mensaje limpio en lugar de intentar evadirlo.
- **Historial sin enlaces:** el historial guarda identidad, plataforma, etiqueta, miniatura y último estado. Las URLs de vídeo o audio no se persisten y cualquier entrada corrupta se descarta sin romper la pantalla.
- **Textos por recurso, no por código:** toda la interfaz y los errores salen de `strings.xml`; el idioma se resuelve una vez en `attachBaseContext`.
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
| Historial local sin URLs de medios · máximo 100 registros | <font color="#2E7D32">**Activo**</font> |
| Sin logs con enlaces · backup desactivado | <font color="#2E7D32">**Activo**</font> |

<details>
<summary><font color="#2E7D32">🛡️ Ver controles aplicados</font></summary>

- `network_security_config.xml` + `usesCleartextTraffic="false"`.
- `allowBackup="false"` y `fullBackupContent="false"`.
- Permisos declarados en el manifest: `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS` (se pide bajo demanda), `FOREGROUND_SERVICE` y `FOREGROUND_SERVICE_DATA_SYNC` (solo para el servicio de descargas HD) y `WRITE_EXTERNAL_STORAGE` limitado a `maxSdkVersion="28"`.
- `HdDownloadService` se declara con `foregroundServiceType="dataSync"` y no está exportado.
- YouTube se resuelve con `POST` HTTPS directo desde Kotlin; la petición sólo lleva el contexto del cliente y el id validado del vídeo.
- Las descargas HD usan GET validados contra la lista blanca, aceptan `200/206`, y no siguen redirecciones a hosts no permitidos.
- Si YouTube devuelve `LOGIN_REQUIRED` u otra verificación, se muestra un error claro; la app no intenta sortearla.
- Las cookies de sesión del método propio viven en memoria, nunca aceptan `Domain` y se descartan al terminar la operación.
- Los hosts del código y de las pruebas están ofuscados: **0 hosts en claro** en `app/src` y en el APK.

</details>

La política completa está en [PRIVACY_POLICY.md](PRIVACY_POLICY.md) y también dentro de la app, en el icono de privacidad de la cabecera y en **Ajustes › Privacidad**.

## ⚠️ Limitaciones conocidas

- **Disponibilidad por vídeo:** no todos los vídeos exponen 1080p/720p/480p o pistas MP4/AVC compatibles.
- **Método propio:** funciona con contenido público que la plataforma exponga en su página; no accede a contenido privado, con inicio de sesión o protegido por verificación.
- **Formatos/cifrado:** se rechazan formatos no compatibles con MP4/Muxer y URLs que no se puedan validar con seguridad.
- **Rendimiento:** la descarga HD puede tardar más que 360p porque baja dos pistas y las une localmente; el caudal depende del CDN y de la red del dispositivo.
- **Una descarga HD a la vez:** el servicio en primer plano procesa un trabajo HD cada vez; si ya hay uno en curso, la app lo indica.
- **Almacenamiento:** en Android 7–9 se usa permiso de almacenamiento legado para escribir en `Descargas/clipvault/`.
- **Idiomas:** las traducciones cubren toda la interfaz, pero las variantes regionales (por ejemplo `pt-BR`) usan el idioma base. Las correcciones son bienvenidas en `app/src/main/res/values-*/strings.xml`.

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

> Para comprobar que las descargas HD arrancan tras la corrección del manifest, elige 1080p/720p/480p en un vídeo de YouTube y verifica que aparece la notificación del canal «Descargas HD».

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
