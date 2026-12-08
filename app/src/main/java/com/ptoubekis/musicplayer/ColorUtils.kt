package com.ptoubekis.musicplayer

import android.graphics.Color
import androidx.annotation.ColorInt
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class ColorUtils {

    data class Rgb(val red: Int, val green: Int, val blue: Int) {
        companion object {
            fun fromInt(rgb: Int): Rgb {
                return Rgb(Color.red(rgb), Color.green(rgb), Color.blue(rgb))
            }
        }

        @ColorInt
        fun toInt(): Int {
            return Color.rgb(red, green, blue)
        }
    }

    data class Hsl(val hue: Double, val saturation: Double, val lightness: Double)

    companion object {

        fun toHsl(color: Rgb): Hsl {
            val r = color.red.coerceIn(0, 255) / 255.0
            val g = color.green.coerceIn(0, 255) / 255.0
            val b = color.blue.coerceIn(0, 255) / 255.0

            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val delta = maxC - minC
            val lightness = (maxC + minC) / 2.0

            if (delta == 0.0) return Hsl(0.0, 0.0, lightness)

            val saturation = delta / (1.0 - abs(2.0 * lightness - 1.0))
            val hue = when (maxC) {
                r -> 60.0 * (((g - b) / delta) % 6.0)
                g -> 60.0 * ((b - r) / delta + 2.0)
                else -> 60.0 * ((r - g) / delta + 4.0)
            }

            return Hsl((hue + 360.0) % 360.0, saturation, lightness)
        }

        fun fromHsl(hue: Double, saturation: Double, lightness: Double): Rgb {
            val c = (1.0 - abs(2.0 * lightness - 1.0)) * saturation
            val h = hue / 60.0
            val x = c * (1.0 - abs(h % 2.0 - 1.0))

            val (r1, g1, b1) = when {
                h < 1 -> Triple(c, x, 0.0)
                h < 2 -> Triple(x, c, 0.0)
                h < 3 -> Triple(0.0, c, x)
                h < 4 -> Triple(0.0, x, c)
                h < 5 -> Triple(x, 0.0, c)
                else -> Triple(c, 0.0, x)
            }

            val m = lightness - c / 2.0
            fun channel(value: Double) = ((value + m) * 255.0).toInt().coerceIn(0, 255)

            return Rgb(channel(r1), channel(g1), channel(b1))
        }

        private fun linearize(channel: Int): Double {
            val c = channel / 255.0
            return if (c <= 0.04045) c / 12.92
            else ((c + 0.055) / 1.055).pow(2.4)
        }

        private fun relativeLuminance(color: Rgb): Double =
            0.2126 * linearize(color.red) +
                    0.7152 * linearize(color.green) +
                    0.0722 * linearize(color.blue)

        fun withWhiteness(color: Rgb, target: Double): Rgb {
            require(target in 0.0..1.0)

            val hsl = toHsl(color)
            var low = 0.0
            var high = 1.0

            repeat(10) {
                val mid = (low + high) / 2.0
                val candidate = fromHsl(hsl.hue, hsl.saturation, mid)

                if (relativeLuminance(candidate) < target) {
                    low = mid
                } else {
                    high = mid
                }
            }

            // Return whichever rounded RGB result is closest to the requested target.
            val a = fromHsl(hsl.hue, hsl.saturation, low)
            val b = fromHsl(hsl.hue, hsl.saturation, high)
            return if (abs(relativeLuminance(a) - target) <
                abs(relativeLuminance(b) - target)
            ) a else b
        }
    }
}