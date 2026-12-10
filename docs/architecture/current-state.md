# ClipVault — estado actual (Fase 0)

- Base: `main`, commit `753b701`.
- Stack: Kotlin, Jetpack Compose, Material 3, minSdk 24, compile/target SDK 35, Java 17.
- Persistencia: `DownloadRegistry` y `DownloadHistoryStore` usan JSON en `SharedPreferences`.
- Archivos: los flujos existentes escriben en `Download/clipvault/` y exponen mediante `FileProvider`.
- Red/resolución: resolvers propios y yt-dlp/native; `AllowedHosts` mantiene la allowlist. La observabilidad exhaustiva de procesos nativos aún no está demostrada.
- Build: debug reproducible. Release requiere ahora explícitamente `release-signing.properties` y un keystore existente.

## Verificación local

`clean testDebugUnitTest lintDebug assembleDebug` — PASS el 9 de diciembre de 2026.

Advertencias: `extractNativeLibs` declarado en el manifest, dos sobrecargas Compose deprecated y warnings de nulabilidad en `SmokeTest`.

Instrumented tests no se ejecutaron porque no se detectó un dispositivo/emulador en esta sesión.
