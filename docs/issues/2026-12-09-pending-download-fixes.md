# Tarea pendiente: estabilizar flujo de descargas (share + descarga directa)

Fecha: 2026-12-09
Rama con fixes 1/2: `fix/share-private-download`
Dispositivo de prueba: `V49HZHRWQG6LFUKF` (Android 13, 2207117BPG)

## Estado actual

Resuelto en esta rama:
- [x] **1. Share Sheet cerraba/cancelaba antes de encolar**: `QuickDownloadSheet` ya no hace `onDismiss()` al pulsar descargar; usa guardia `requestInFlight`. `ShareReceiverActivity` observa `uiState` de forma reactiva y solo cierra en `Enqueued/Error`.
- [x] **2. Descarga privada (vault) fallaba en CDNs reales**: `PrivateDownloadCoordinator.downloadHttps` usa `openTrustedDownload` (HTTPS + hosts permitidos + redirects validados + `mediaRequestHeaders`/cookies TikTok + límite `MAX_DOWNLOAD_BYTES` + stream limitado al cifrado). `QuickEnqueueUseCase` propaga `AllowedHosts.forPlatform(...)`.

Validación local realizada:
- `:app:compileDebugKotlin` PASS
- `:app:testDebugUnitTest` PASS

## Pendiente

### 3) Descarga directa (yt-dlp en pestaña Descargas) — integración rota
Archivos:
- `app/src/main/java/io/github/ricker72/clipvault/ui/downloads/ClipVaultDownloadViewModel.kt`
- `app/src/main/java/io/github/ricker72/clipvault/ui/downloads/ClipVaultDownloadSection.kt`
- `app/src/main/java/io/github/ricker72/clipvault/ui/downloads/DownloadsScreen.kt`
- `app/src/main/java/io/github/ricker72/clipvault/ui/downloads/DownloadActions.kt`
- `app/src/main/java/io/github/ricker72/clipvault/App.kt` (init yt-dlp)

Problemas:
- URL se pasa cruda a yt-dlp (sin extraer/normalizar). Falta alinear opciones de robustez con `YtDlpMediaResolver` (certificados/args extractor/User-Agent/cookies según plataforma) y manejo claro cuando `YoutubeDL` no inicializó (init en `App.kt` se traga con `runCatching`).
- `ClipVaultDownloadSection` invoca `onCompleted(state.files)` durante composición (efecto lateral) -> riesgo de duplicar registros.
- `DownloadsScreen` registra la descarga directa como `DownloadSource.Hd(id)` con snapshot SUCCESS sintético; cancelar/estado no corresponde a un job HD/yt-dlp real. Definir modelo coherente (source propia para yt-dlp directo o registro de archivo local) y ajustar `open/cancel/remove`.

Criterio de aceptación:
- Pegar URL (YouTube/TikTok/Facebook) descarga y el archivo queda registrado una sola vez.
- Cancelar detiene el proceso real.
- Abrir/compartir/eliminar funcionan sobre el registro resultante.
- Sin side-effects en composición.

### 4) Resolver yt-dlp (fiabilidad)
Archivos:
- `app/src/main/java/io/github/ricker72/clipvault/data/YtDlpMediaResolver.kt`
- `app/src/main/java/io/github/ricker72/clipvault/data/PlatformResolvers.kt`
- `app/src/main/java/io/github/ricker72/clipvault/data/NewPipeMediaResolver.kt`

Problemas:
- `processId` fijo `"resolve-info"`: colisión en resoluciones concurrentes. Captura de JSON frágil (última línea no vacía).
- Args/User-Agent de YouTube aplicados a todas las plataformas; limitar a YouTube.
- Fallback yt-dlp se crea solo si hay `updater` (`updater?.let(::YtDlpMediaResolver)`). Decidir contrato explícito.
- `NewPipeMediaResolver` es stub inútil (si se habilita, solo añade latencia/fallo).

Criterio de aceptación:
- Resoluciones concurrentes no se pisan.
- Parseo JSON robusto (stdout completo / JSON line válido).
- Opciones por plataforma correctas.
- Cadena de resolvers sin stubs que fallen siempre (o detrás de flag).

## Smoke manual pendiente (dispositivo disponible)
- [ ] Share real (TikTok/YouTube/Facebook) desde otra app -> elegir formato -> se encola sin cerrar como “cancelada”; aparece registro.
- [ ] Cancelar desde share sheet -> cierra con toast de cancelado.
- [ ] Home destino por defecto Vault, URL con redirect -> descarga completa.
- [ ] Home destino “Downloads” (público) -> sin regresión.
- [ ] Descarga directa (incidencia 3) tras fix -> probar URLs reales.

## Comandos útiles
```powershell
$adb="C:\Users\samatha\AppData\Local\Android\Sdk\platform-tools\adb.exe"
& $adb devices
.\gradlew.bat :app:assembleDebug
& $adb install -r app\build\outputs\apk\debug\app-debug.apk
& $adb shell am start -n io.github.ricker72.clipvault/.MainActivity
& $adb logcat -d -s ClipVault AndroidRuntime:E | Select-Object -Last 120
```
