<div align="center">

![Privacidad — candado animado](docs/assets/privacy.gif)

<h1><font color="#25F4EE">Política de privacidad</font></h1>

<p><font color="#FE2C55"><strong>Tus datos se quedan en tu dispositivo.</strong></font></p>

![Sin cuenta](https://img.shields.io/badge/Account-None-2E7D32?style=flat-square)
![Sin analytics](https://img.shields.io/badge/Analytics-None-2E7D32?style=flat-square)
![Sin rastreadores](https://img.shields.io/badge/Trackers-None-2E7D32?style=flat-square)
![Almacenamiento local](https://img.shields.io/badge/Storage-Local%20only-7B2FF7?style=flat-square)
![HTTPS](https://img.shields.io/badge/Traffic-HTTPS%20only-1E88E5?style=flat-square)

**Última actualización:** 9 de diciembre de 2026 · **Versión de la app:** 2.4

</div>

---

> **<font color="#25F4EE">ClipVault</font>** (“la app”) respeta tu privacidad. Esta política explica, sin letra pequeña, qué toca la app, por qué lo hace y dónde acaba. Al usarla, aceptas lo descrito aquí.

## 🧭 Resumen

- 👤 **No requiere cuenta** ni inicio de sesión.
- 🚫 **No recopila datos personales:** cero analytics, cero publicidad, cero rastreadores.
- 🖥️ **No tiene servidores propios:** no enviamos tu información a ningún servidor controlado por nosotros.
- 🔐 **Los archivos privados se quedan cifrados en tu móvil**, dentro del almacenamiento privado de ClipVault.
- 📤 **La exportación a la galería o a `Downloads` solo ocurre si la eliges explícitamente.**
- 🌐 **Solo usa Internet** para resolver el enlace que pegas y bajar el archivo que eliges.
- 🧩 **Usa sus propios métodos de resolución** para consultar el contenido público de las plataformas compatibles.
- 🎚️ **Las calidades HD de YouTube se procesan en tu dispositivo:** si eliges una calidad adaptativa, la app descarga vídeo y audio y los une localmente antes de guardarlos.
- 📦 **Historial local y borrable:** la app no guarda los enlaces originales que introduces. Guarda hasta 100 registros de descargas previas (título, autor, miniatura y nombre de archivo) para que puedas reabrir o eliminar los archivos; puedes borrar el historial completo desde Descargas en cualquier momento.

## 📊 Información que procesa

| Dato | Para qué se usa | Dónde queda |
|---|---|---|
| 🔗 Enlace que pegas (TikTok, YouTube o Facebook) | Resolver el video, las imágenes o el audio disponibles | Se consulta directamente con los métodos propios y **no se almacena en la app**. |
| 🎞️ Archivo descargado | Guardar exactamente lo que pediste | Almacenamiento privado cifrado de ClipVault, salvo que elijas exportarlo |
| 🧩 Pistas temporales HD (YouTube) | Unir vídeo y audio en un solo MP4 | Carpeta temporal interna de la app; se eliminan al terminar o fallar |
| 🔔 Notificación de descarga | Avisarte del progreso o finalización | Gestionada por el sistema Android |

La app **no** lee tu galería, **no** accede al micrófono, **no** lee contactos, **no** obtiene tu ubicación y **no** guarda los enlaces originales que introduces.

<details>
<summary><font color="#7B2FF7">🔎 Qué ocurre durante una descarga</font></summary>

1. Pegas un enlace. La app comprueba que sea HTTPS, que no incluya credenciales y que pertenezca a la plataforma elegida.
2. La app contacta a los sitios públicos necesarios para obtener los formatos disponibles. En YouTube lo hace directamente desde Kotlin, con una petición HTTPS al reproductor que sólo contiene el contexto del cliente y el id del vídeo.
3. En TikTok, YouTube y Facebook se usan los métodos propios de la app para obtener los medios públicos disponibles.
4. Si el sitio pide una verificación, la descarga se detiene con un mensaje claro: la app no intenta evadir captchas ni challenges.
5. El archivo se descarga al almacenamiento privado cifrado de ClipVault. Solo una exportación elegida por ti lo copia a una ubicación pública.
6. Las pistas temporales HD se borran tras el proceso. En YouTube el audio se guarda como `.m4a` (AAC), aunque en la interfaz aparezca bajo la etiqueta «MP3».

</details>

## 🌐 Conexiones de red

Para resolver un enlace, la app contacta directamente a los **sitios públicos de la plataforma indicada**, mediante HTTPS y sin iniciar sesión. No utiliza servicios intermediarios de descarga.

- 🚫 No hay SDK de analytics, publicidad, *crash reporting* ni rastreadores propios.
- 🚫 No hay servidores propios ni bases de datos en la nube.
- ✅ Las descargas HD y el método propio se validan contra la lista blanca de hosts.

<details>
<summary><font color="#25F4EE">🧹 Sesiones y verificación</font></summary>

La app no crea sesiones persistentes ni guarda cookies de YouTube: cada consulta es independiente y usa únicamente el id del vídeo y un perfil público de cliente. Si el sitio solicita verificación, la operación termina sin reintentos automáticos.

</details>

## 🔑 Permisos

| Permiso | Cuándo se pide | Se puede denegar |
|---|---|---|
| `INTERNET` | Necesario para resolver y descargar | No: sin él la app no puede funcionar |
| `ACCESS_NETWORK_STATE` | Para saber si hay conexión | Sí, sin pérdida funcional relevante |
| `POST_NOTIFICATIONS` | **Solo al iniciar una descarga**, desde Android 13 | **Sí**: la descarga sigue funcionando, solo pierdes el aviso |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` | Para mantener la descarga HD mientras se une el archivo | No para ese tipo de descarga HD; los formatos simples siguen disponibles |
| `WRITE_EXTERNAL_STORAGE` (máx. API 28) | Solo en Android 7–9 para guardar en `Descargas/clipvault/` | Sí, pero la descarga HD no podrá publicarse en esa carpeta |

No se solicitan permisos de galería, micrófono, contactos ni ubicación.

## 💾 Almacenamiento y conservación

Los archivos finales se guardan cifrados en el almacenamiento privado de ClipVault y permanecen allí hasta que tú los borras. La biblioteca privada requiere autenticación del dispositivo. Las descargas HD pueden crear archivos temporales internos; se eliminan al finalizar, cancelar o fallar. La app no sube archivos a servidores propios ni conserva copias fuera del dispositivo. El reproductor integrado está previsto para una próxima versión y todavía no procesa contenido.

## 🛡️ Seguridad

- 🔐 Todo el tráfico de la app usa **HTTPS**; el texto claro está bloqueado por `network_security_config.xml`.
- ✅ Se valida el host en cada salto y se rechazan enlaces con credenciales embebidas.
- ✅ Los POST no siguen redirecciones, para que el cuerpo no se reenvíe a otro destino.
- ✅ Las descargas HD validan cada redirección, aceptan solo respuestas esperadas y eliminan temporales al terminar.
- ✅ YouTube se consulta desde Kotlin puro, sin vista web, cookies ni credenciales.
- 🚫 No se escriben logs con enlaces ni errores que puedan revelar lo que descargas.
- 🚫 No se recopilan identificadores de dispositivo.

## ⚖️ Tus derechos

Como no se recopilan datos personales, no hay perfiles que revisar, corregir ni eliminar. Puedes borrar los archivos descargados cuando quieras y desinstalar la app para eliminar cualquier dato local residual.

## 👶 Menores

La app no está dirigida a menores de 13 años y no recopila información de ellos de forma consciente.

## 🔄 Cambios

Esta política puede actualizarse. La versión vigente siempre estará en este archivo del repositorio y en la pantalla **Privacidad** de la app.

## ✉️ Contacto

Para preguntas sobre esta política, abre un issue en el repositorio del proyecto.

---

<p align="center"><font color="#2E7D32">Sin cuentas. Sin rastreo. Solo tus archivos.</font> 🔒</p>
