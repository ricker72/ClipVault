# ADR 0003: recuperación de claves

Estado: pendiente.

El Keystore protege la clave maestra local. La recuperación portable será una exportación cifrada con contraseña y KDF revisada; una pérdida simultánea de contraseña y dispositivo no tendrá recuperación mágica. Nunca se borrarán datos automáticamente ante invalidación de clave.
