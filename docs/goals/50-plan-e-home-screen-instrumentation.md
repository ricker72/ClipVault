# Plan E — estabilización de `HomeScreenTest`

## Objetivo

Dejar en verde, en el dispositivo físico conectado (`2207117BPG`, Android 13), estas dos pruebas instrumentadas:

- `HomeScreenTest.laVistaPreviaApagaElIndicadorAlTerminar`
- `HomeScreenTest.siElPrincipalFallaPidePermisoAntesDeUsarYtDlp`

El plan debe demostrar que los estados de resolución, fallback y carga cambian correctamente; no se debe resolver aumentando arbitrariamente los tiempos de espera.

## Evidencia inicial

- `connectedDebugAndroidTest` ejecuta 76 pruebas en el dispositivo.
- Las dos pruebas fallan con `ComposeTimeoutException` o visibilidad incompleta.
- Las pruebas unitarias, `assembleDebug`, `lintDebug` y `git diff --check` pasan.
- El registro de pruebas usa `HomeScreen` real, `rememberCoroutineScope()` y resolvedores simulados.
- La cadena de resolvedores puede crear un resolvedor yt-dlp implícito, lo que puede introducir red, actualización o bloqueo en una prueba que debería ser determinista.

## Hipótesis a validar

1. El estado `isResolving` no vuelve a `false` de forma observable cuando el resolvedor falla o termina.
2. El `ResolverChain` de las pruebas ejecuta una ruta no simulada —NewPipe, yt-dlp o actualización— antes de llegar al resultado esperado.
3. El fallback se crea, pero el diálogo o sus controles carecen de semántica estable para Compose Test.
4. La animación de entrada/salida mantiene nodos visibles durante más tiempo que el estado lógico.
5. El nodo esperado existe fuera del viewport y la prueba usa `assertIsDisplayed()` sin desplazarlo.

## Fase E1 — reproducibilidad y trazas

- Ejecutar solo `HomeScreenTest` con `--info` y guardar el XML/HTML de resultados.
- Añadir temporalmente, bajo una bandera de prueba, estados observables:
  - `home_resolving`
  - `home_fallback_pending`
  - `home_preview_ready`
- Registrar en la prueba el número de llamadas de cada resolvedor y el momento en que termina la coroutine.
- Confirmar que cada prueba comienza con `externalFallback`, `testRegistry`, URL, plataforma y contador limpios.
- Retirar cualquier traza temporal que no aporte una aserción estable.

**Salida:** una línea temporal verificable para cada prueba, sin depender de red real.

## Fase E2 — aislar la cadena de resolvedores

- Hacer explícita la inyección de todos los resolvedores en `PlatformResolverRegistry`.
- En las pruebas de `HomeScreen`, pasar `ytDlp = null`, `newPipe = null` y `updater = null` de forma explícita.
- Verificar que `ResolverChain.resolve()` solo ejecuta:
  - YouTube: el `YouTubeResolver` falso.
  - TikTok: el `CountingResolver` primario y, cuando corresponde, el `CountingResolver` externo.
- Añadir una prueba unitaria de la cadena que compruebe que la política `ASK` devuelve `FallbackAvailable` sin invocar el externo.
- Añadir otra que compruebe que `ALLOW` invoca el externo exactamente una vez.

**Salida:** las dos pruebas instrumentadas no realizan red, actualización ni procesos externos.

## Fase E3 — contrato de estado en `HomeScreen`

- Asegurar que toda ejecución de `resolveMedia()` tiene un `finally` que publica `isResolving = false` para la solicitud vigente.
- Asegurar que una cancelación por una solicitud posterior no puede reactivar ni apagar el indicador equivocado.
- Mantener `pendingFallback` independiente de `isResolving`: al mostrar consentimiento, el indicador debe estar apagado.
- Exponer tags semánticos estables en producción:
  - `home_loading_overlay`
  - `fallback_dialog`
  - `fallback_remember`
  - `fallback_allow`
- Evitar que las pruebas dependan de textos localizados para detectar estado.

**Salida:** la UI tiene una máquina de estados observable y las pruebas esperan estados, no tiempos.

## Fase E4 — endurecer las pruebas

Para `laVistaPreviaApagaElIndicadorAlTerminar`:

- Esperar que `home_loading_overlay` desaparezca.
- Verificar que el estado vacío o el mensaje de error aparece después de la finalización.
- Comprobar que el resolvedor simulado fue llamado exactamente dos veces para los perfiles esperados.

Para `siElPrincipalFallaPidePermisoAntesDeUsarYtDlp`:

- Esperar `fallback_dialog`.
- Confirmar que el resolvedor externo sigue en cero llamadas antes de aceptar.
- Activar el permiso mediante `fallback_allow` y, opcionalmente, `fallback_remember`.
- Esperar `home_preview_ready`.
- Confirmar una llamada externa y que la política guardada sea `ALLOW`.

En ambos casos:

- Usar `waitUntil` solo sobre tags de estado deterministas.
- Usar `performScrollTo()` antes de aserciones de elementos fuera de viewport.
- No aumentar el timeout por encima de 5 segundos salvo que una medición documente una operación concreta más lenta.

## Fase E5 — verificación y criterios de salida

Ejecutar en este orden:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug --no-configuration-cache
.\gradlew.bat :app:connectedDebugAndroidTest --no-configuration-cache '-Pandroid.testInstrumentationRunnerArguments.class=io.github.ricker72.clipvault.HomeScreenTest'
.\gradlew.bat :app:connectedDebugAndroidTest --no-configuration-cache
git diff --check
```

El plan se considera terminado únicamente cuando:

- Las dos pruebas nombradas pasan en el dispositivo físico.
- `HomeScreenTest` completo pasa.
- La batería instrumentada completa pasa sin saltos.
- No quedan llamadas a red real ni procesos yt-dlp en esas pruebas.
- Unit tests, lint, debug APK y `git diff --check` siguen pasando.
- Se actualiza `docs/architecture/phase-status.md` con la evidencia y la fecha.

## Riesgos y límites

- No convertir una espera de Compose en una espera fija para ocultar una carrera.
- No desactivar el fallback real de producción; el aislamiento debe limitarse a la inyección de pruebas.
- No confundir un nodo fuera de viewport con un estado no renderizado.
- Si el dispositivo se desconecta, conservar el resultado host-only y marcar únicamente la verificación física como pendiente.
