# Política de privacidad

Última actualización: 28 de noviembre de 2026.

**Tiktok Downloader** (“la app”) respeta tu privacidad. Esta política explica qué hace la app con la información que manipulas. Al usarla, aceptas lo descrito aquí.

## 1. Resumen

- No requiere cuenta ni inicio de sesión.
- No recopila datos personales, no tiene analytics ni publicidad.
- No envía información tuya a servidores propios: no existen servidores propios.
- Guarda los archivos que descargas únicamente en tu dispositivo.
- Solo usa Internet para resolver el enlace que pegas y descargar el archivo que eliges.

## 2. Información que procesa

| Dato | Para qué se usa | Dónde queda |
|------|-----------------|-------------|
| Enlace de TikTok que pegas | Resolver el video, las imágenes o el audio | Se envía al servicio de conversión público; no se almacena en la app |
| Archivo descargado | Descarga solicitada por ti | `Descargas/ssdownloader/` en tu dispositivo |
| Notificación de descarga | Avisarte cuando termina | Gestionada por el sistema Android |

La app **no** lee tu galería, **no** accede al micrófono, **no** lee contactos, **no** obtiene tu ubicación y **no** guarda historial de enlaces.

## 3. Servicios de terceros

Para resolver un enlace, la app envía la URL que pegas a un servicio de conversión público. Ese servicio recibe la URL y responde con los archivos disponibles. La app no controla las prácticas de privacidad de ese servicio ni de TikTok; sus condiciones se rigen por sus propias políticas.

La app no incluye SDK de analytics, publicidad, crash reporting ni rastreadores.

## 4. Permisos

- `INTERNET` y `ACCESS_NETWORK_STATE`: necesarios para resolver y descargar.
- `POST_NOTIFICATIONS`: se solicita al abrir la app en Android 13 o superior para mostrar el aviso de descarga; puedes denegarlo y la app seguirá funcionando.

Ya no se solicitan permisos de galería ni de micrófono.

## 5. Almacenamiento y conservación

Los archivos se guardan en `Descargas/ssdownloader/` y permanecen allí hasta que tú los borras. La app no sube esos archivos a ningún servidor y no conserva copias. El backup de datos de la app está desactivado (`allowBackup=false`).

## 6. Seguridad

- Todo el tráfico de red usa HTTPS; el tráfico en texto claro está bloqueado.
- No se registran enlaces ni errores en logs.
- No se recopilan identificadores de dispositivo.

## 7. Tus derechos

Como no se recopilan datos personales, no hay perfiles que revisar, corregir ni eliminar. Puedes borrar los archivos descargados cuando quieras y desinstalar la app para eliminar cualquier dato local residual.

## 8. Menores

La app no está dirigida a menores de 13 años y no recopila información de ellos de forma consciente.

## 9. Cambios

Esta política puede actualizarse. La versión vigente siempre estará en este archivo del repositorio y en la pantalla **Privacidad** de la app.

## 10. Contacto

Para preguntas sobre esta política, abre un issue en el repositorio del proyecto.
