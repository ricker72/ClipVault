# ADR 0002: formato de bóveda CVLT

Estado: pendiente de revisión de seguridad.

La bóveda deberá usar una DEK aleatoria por archivo, AES-256-GCM por bloques, nonce único por bloque, AAD con versión/ID/índice/longitud, staging `.part` y rename atómico. No se implementa hasta aprobar parámetros y formato.
