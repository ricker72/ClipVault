# Estado de fases ClipVault

Fecha de revisión: 9 de diciembre de 2026

La verificación física del Plan E se completó en `2207117BPG` (Android 13): 76/76 pruebas instrumentadas correctas.

| Fase | Estado | Evidencia | Pendientes principales |
|---|---|---|---|
| 0 | Parcialmente cerrada | `current-state.md`; debug build, tests JVM y lint pasan | Instrumented/device matrix y mapa exhaustivo de transports nativos |
| 1 | Implementación preparada | CI debug separado, workflow release, firma sin fallback debug, README corregido | Keystore production, fingerprint, Release real y autorización humana |
| 2 | Base implementada | Room/KSP, schemas, entidades, DAO, migración legacy idempotente | Biblioteca debe leer directamente DAO; colecciones/tags/favoritos UI y migration tests instrumentados |
| 3 | Núcleo parcial | CVLT chunked AES-GCM, Keystore, staging, export/import portable, lock controller | Integrar destino privado en descargas, UI de bóveda, invalidación de clave, pruebas instrumentadas y backup de metadatos |
| 4 | Base implementada | Sanitizador, entidad/DAO de recibos | Instrumentar cada resolver/redirect y cifrar recibos en reposo |
| 5 | Motor parcial | `SaveRuleEngine` y `SaveRuleStore` | Editor/preview UI y conexión al flujo de descarga |
| 6 | No iniciada | — | Solo después de validar 3.0/3.1; OCR/transcripción opcional |

## Gates pendientes

- No publicar una Release sin keystore production, `apksigner`, SHA-256 y fingerprint verificados.
- No afirmar trazabilidad completa de red mientras yt-dlp/native no esté instrumentado exhaustivamente.
- No afirmar que la bóveda está terminada mientras el destino de descarga no pueda elegirse antes de escribir el archivo final.
- No habilitar Fase 6 antes de validar el uso de la bóveda y los recibos.
