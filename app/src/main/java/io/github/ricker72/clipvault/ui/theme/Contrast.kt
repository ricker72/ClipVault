package io.github.ricker72.clipvault.ui.theme

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Contraste WCAG 2.1 calculado sobre ARGB para poder probarlo en JVM. */
internal object Contrast {

    fun relativeLuminance(argb: Long): Double {
        fun channel(component: Long): Double {
            val value = (component and 0xFF) / 255.0
            return if (value <= 0.03928) {
                value / 12.92
            } else {
                ((value + 0.055) / 1.055).pow(2.4)
            }
        }
        val red = channel(argb shr 16)
        val green = channel(argb shr 8)
        val blue = channel(argb)
        return 0.2126 * red + 0.7152 * green + 0.0722 * blue
    }

    fun ratio(foreground: Long, background: Long): Double {
        val first = relativeLuminance(foreground)
        val second = relativeLuminance(background)
        return (max(first, second) + 0.05) / (min(first, second) + 0.05)
    }
}
