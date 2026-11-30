package com.tiktokdownloader.app.data

import java.io.IOException

/** El sitio pidió una verificación; la app no debe intentar evadirla. */
internal class VerificationRequiredException : IOException(
    "El servicio pide una verificación que la app no realiza automáticamente"
)
