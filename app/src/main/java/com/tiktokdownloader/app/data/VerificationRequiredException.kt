package com.tiktokdownloader.app.data

import java.io.IOException

/** El sitio pidió una verificación visible; la app no debe intentar evadirla. */
internal class VerificationRequiredException : IOException(
    "El sitio pide completar una verificación"
)
