<div align="center">

![Privacidad — candado animado](docs/assets/privacy.gif)

<h1><font color="#25F4EE">Política de privacidad</font></h1>

<p><font color="#FE2C55"><strong>Tus datos se quedan en tu dispositivo.</strong></font></p>

![Sin cuenta](https://img.shields.io/badge/Account-None-2E7D32?style=flat-square)
![Sin analytics](https://img.shields.io/badge/Analytics-None-2E7D32?style=flat-square)
![Sin rastreadores](https://img.shields.io/badge/Trackers-None-2E7D32?style=flat-square)
![Almacenamiento local](https://img.shields.io/badge/Storage-Local%20only-7B2FF7?style=flat-square)
![HTTPS](https://img.shields.io/badge/Traffic-HTTPS%20only-1E88E5?style=flat-square)

**Última actualización:** 30 de noviembre de 2026 · **Versión de la app:** 2.0

</div>

---

> **<font color="#25F4EE">Tiktok Downloader</font>** (“la app”) respeta tu privacidad. Esta política explica, sin letra pequeña, qué toca la app, por qué lo hace y dónde acaba. Al usarla, aceptas lo descrito aquí.

## 🧭 Resumen

- 👤 **No requiere cuenta** ni inicio de sesión.
- 🚫 **No recopila datos personales:** cero analytics, cero publicidad, cero rastreadores.
- 🖥️ **No tiene servidores propios:** no enviamos tu información a ningún servidor controlado por nosotros.
- 📱 **Los archivos se quedan en tu móvil**, en `Descargas/ssdownloader/`.
- 🌐 **Solo usa Internet** para resolver el enlace que pegas y bajar el archivo que eliges.
- 🔒 **Nada de historial:** la app no guarda los enlaces que introduces.

## 📊 Información que procesa

| Dato | Para qué se usa | Dónde queda |
|---|---|---|
| 🔗 Enlace que pegas (TikTok, YouTube o Facebook) | Resolver el video, las imágenes o el audio disponibles | Viaja sólo a los sitios necesarios; **no se almacena en la app** |
| 🎞️ Archivo descargado | Guardar exactamente lo que pediste | `Descargas/ssdownloader/` en tu dispositivo |
| 🔔 Notificación de descarga | Avisarte de que el archivo terminó | Gestionada por el sistema Android |

La app **no** lee tu galería, **no** accede al micrófono, **no** lee contactos, **no** obtiene tu ubicación y **no** guarda historial de enlaces.

<details>
<summary><font color="#7B2FF7">🔎 Qué ocurre durante una descarga</font></summary>

1. Pegas un enlace. La app comprueba que sea HTTPS, que no incluya credenciales y que pertenezca a la plataforma elegida.
2. La app contacta a los sitios públicos necesarios para obtener los formatos disponibles. En YouTube lo hace directamente desde Kotlin, con una petición HTTPS al reproductor que sólo contiene el contexto del cliente y el id del vídeo.
3. Si el sitio pide una verificación, la descarga se detiene con un mensaje claro: la app no intenta evadir captchas ni challenges.
4. `DownloadManager` baja el archivo y Android muestra el aviso de finalización si diste permiso a notificaciones.
5. La app no conserva el enlace ni una copia del archivo: solo existe el archivo en tu carpeta de descargas. En YouTube el audio se guarda como `.m4a` (AAC), aunque en la interfaz aparezca bajo la etiqueta «MP3».

</details>

## 🌐 Servicios de terceros

Para resolver un enlace, la app contacta directamente a los **sitios públicos que sirven el contenido**. En YouTube esa consulta es un `POST` HTTPS al reproductor, sin vista web, cookies, claves de API ni tokens. Cada sitio aplica sus propias condiciones de privacidad; la app no controla esas políticas.

- 🚫 No hay SDK de analytics, publicidad, *crash reporting* ni rastreadores.
- 🚫 No hay servidores propios ni bases de datos en la nube.
- ✅ Las direcciones de red del código están ofuscadas: no aparecen hosts en claro ni en el APK.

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

Ya no se solicitan permisos de galería, micrófono, contactos ni ubicación.

## 💾 Almacenamiento y conservación

Los archivos se guardan en `Descargas/ssdownloader/` y permanecen allí hasta que tú los borras. La app no los sube a ningún servidor y no conserva copias. El backup de datos de la app está desactivado (`allowBackup="false"` y `fullBackupContent="false"`), así que esos datos no entran en los backups del sistema.

## 🛡️ Seguridad

- 🔐 Todo el tráfico de la app usa **HTTPS**; el texto claro está bloqueado por `network_security_config.xml`.
- ✅ Se valida el host en cada salto y se rechazan enlaces con credenciales embebidas.
- ✅ Los POST no siguen redirecciones, para que el cuerpo no se reenvíe a otro destino.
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
