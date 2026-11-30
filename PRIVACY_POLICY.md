<div align="center">

![Privacidad — candado animado](docs/assets/privacy.gif)

<h1><font color="#25F4EE">Política de privacidad</font></h1>

<p><font color="#FE2C55"><strong>Tus datos se quedan en tu dispositivo.</strong></font></p>

![Sin cuenta](https://img.shields.io/badge/Account-None-2E7D32?style=flat-square)
![Sin analytics](https://img.shields.io/badge/Analytics-None-2E7D32?style=flat-square)
![Sin rastreadores](https://img.shields.io/badge/Trackers-None-2E7D32?style=flat-square)
![Almacenamiento local](https://img.shields.io/badge/Storage-Local%20only-7B2FF7?style=flat-square)
![HTTPS](https://img.shields.io/badge/Traffic-HTTPS%20only-1E88E5?style=flat-square)

**Última actualización:** 29 de noviembre de 2026 · **Versión de la app:** 2.0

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
| 🔗 Enlace que pegas (TikTok, YouTube o Facebook) | Resolver el video, las imágenes o el audio disponibles | Se envía al servicio de resolución; **no se almacena en la app** |
| 🎞️ Archivo descargado | Guardar exactamente lo que pediste | `Descargas/ssdownloader/` en tu dispositivo |
| 🔔 Notificación de descarga | Avisarte de que el archivo terminó | Gestionada por el sistema Android |
| 🍪 Token de sesión efímero (solo YouTube) | Generar la firma que permite resolver el enlace | Vive en una vista web oculta; se borra al cerrarse esa vista |

La app **no** lee tu galería, **no** accede al micrófono, **no** lee contactos, **no** obtiene tu ubicación y **no** guarda historial de enlaces.

<details>
<summary><font color="#7B2FF7">🔎 Qué ocurre durante una descarga</font></summary>

1. Pegas un enlace. La app comprueba que sea HTTPS, que no incluya credenciales y que pertenezca a la plataforma elegida.
2. El enlace se envía a un servicio de resolución externo para obtener los formatos disponibles.
3. Si elegiste YouTube, una vista web oculta genera la firma de la petición. El script solo se acepta si su origen coincide exactamente con el esperado y la URL firmada es la que tú pediste.
4. `DownloadManager` baja el archivo y Android muestra el aviso de finalización si diste permiso a notificaciones.
5. La app no conserva el enlace ni una copia del archivo: solo existe el archivo en tu carpeta de descargas.

</details>

## 🌐 Servicios de terceros

Para resolver un enlace, la app lo envía a un **servicio de resolución externo**. Ese servicio recibe la URL y responde con los formatos disponibles. La app no controla las prácticas de privacidad de ese servicio ni de las plataformas de origen; sus condiciones se rigen por sus propias políticas.

- 🚫 No hay SDK de analytics, publicidad, *crash reporting* ni rastreadores.
- 🚫 No hay servidores propios ni bases de datos en la nube.
- ✅ Las direcciones de red del código están ofuscadas: no aparecen hosts en claro ni en el APK.

<details>
<summary><font color="#25F4EE">🧹 Cómo se limpia la sesión</font></summary>

La vista web oculta que se usa para generar firmas no se reutiliza entre sesiones. Al liberarla, la app elimina caché, cookies y almacenamiento local. La cabecera de firma se sanea antes de viajar y solo acepta caracteres seguros.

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
- ✅ El origen del código que genera la firma se compara con el esperado y la firma debe corresponder a la URL solicitada.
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
