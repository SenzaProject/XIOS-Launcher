package com.senzaproject.xios.core.apps

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Matematika warna murni (tanpa kelas android.*) untuk pipeline ikon, supaya bisa diuji unit.
 * Semua warna berupa Int ARGB.
 */
object IconMath {
    fun alpha(c: Int): Int = (c ushr 24) and 0xFF
    fun red(c: Int): Int = (c shr 16) and 0xFF
    fun green(c: Int): Int = (c shr 8) and 0xFF
    fun blue(c: Int): Int = c and 0xFF

    fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    /** Luminansi relatif sederhana 0..1. */
    fun luminance(c: Int): Float = (0.2126f * red(c) + 0.7152f * green(c) + 0.0722f * blue(c)) / 255f

    /** Kroma 0..1 ((max - min) / 255). */
    fun chroma(c: Int): Float {
        val r = red(c)
        val g = green(c)
        val b = blue(c)
        return (max(r, max(g, b)) - min(r, min(g, b))) / 255f
    }

    /** Hasil: [hue 0..360, saturasi 0..1, lightness 0..1]. */
    fun toHsl(c: Int): FloatArray {
        val r = red(c) / 255f
        val g = green(c) / 255f
        val b = blue(c) / 255f
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val l = (mx + mn) / 2f
        val d = mx - mn
        if (d < 1e-6f) return floatArrayOf(0f, 0f, l)
        val s = d / (1f - abs(2f * l - 1f)).coerceAtLeast(1e-6f)
        var h = when (mx) {
            r -> ((g - b) / d) % 6f
            g -> (b - r) / d + 2f
            else -> (r - g) / d + 4f
        } * 60f
        if (h < 0f) h += 360f
        return floatArrayOf(h, s.coerceIn(0f, 1f), l)
    }

    fun fromHsl(h: Float, s: Float, l: Float, a: Int = 255): Int {
        val hh = ((h % 360f) + 360f) % 360f
        val ss = s.coerceIn(0f, 1f)
        val ll = l.coerceIn(0f, 1f)
        val c = (1f - abs(2f * ll - 1f)) * ss
        val x = c * (1f - abs((hh / 60f) % 2f - 1f))
        val m = ll - c / 2f
        val (r1, g1, b1) = when {
            hh < 60f -> Triple(c, x, 0f)
            hh < 120f -> Triple(x, c, 0f)
            hh < 180f -> Triple(0f, c, x)
            hh < 240f -> Triple(0f, x, c)
            hh < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return argb(
            a,
            ((r1 + m) * 255f).roundToInt().coerceIn(0, 255),
            ((g1 + m) * 255f).roundToInt().coerceIn(0, 255),
            ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
        )
    }

    /** Geser lightness HSL sebesar [delta] (mis. +0.08 = 8% lebih terang). */
    fun shiftLightness(c: Int, delta: Float): Int {
        val hsl = toHsl(c)
        return fromHsl(hsl[0], hsl[1], hsl[2] + delta, alpha(c))
    }

    /** Pasangan gradien halus: atas 8% lebih terang, bawah 8% lebih gelap. */
    fun gradientPair(base: Int): Pair<Int, Int> = shiftLightness(base, 0.08f) to shiftLightness(base, -0.08f)

    /** Latar mode Tinted: aksen digelapkan (L = 18%), dengan sedikit variasi atas-bawah. */
    fun tintedBackground(accent: Int): Pair<Int, Int> {
        val hsl = toHsl(accent)
        return fromHsl(hsl[0], hsl[1], 0.22f) to fromHsl(hsl[0], hsl[1], 0.14f)
    }

    /** Warna foreground mode Tinted: aksen terang (L = 75%). */
    fun tintedForeground(accent: Int): Int {
        val hsl = toHsl(accent)
        return fromHsl(hsl[0], hsl[1], 0.75f)
    }

    private fun hueBin(c: Int): Int {
        val hue = toHsl(c)[0]
        return ((hue / 30f).toInt()).coerceIn(0, 11)
    }

    /**
     * Warna dominan dari piksel ARGB. Piksel dengan alpha < [alphaMin] diabaikan. Bila
     * [ignoreNearWhite], piksel nyaris putih/abu sangat terang juga diabaikan. Pembobotan memakai
     * alpha dan kroma sehingga warna cerah menang atas abu-abu. Null bila tidak ada piksel yang layak.
     */
    fun dominantColor(pixels: IntArray, alphaMin: Int = 40, ignoreNearWhite: Boolean = true): Int? {
        val bins = 14
        val weight = FloatArray(bins)
        val sr = FloatArray(bins)
        val sg = FloatArray(bins)
        val sb = FloatArray(bins)
        for (p in pixels) {
            val a = alpha(p)
            if (a < alphaMin) continue
            val ch = chroma(p)
            val lum = luminance(p)
            if (ignoreNearWhite && lum > 0.92f && ch < 0.12f) continue
            val bin = when {
                ch >= 0.18f -> hueBin(p)
                lum < 0.5f -> 12
                else -> 13
            }
            val w = (a / 255f) * (0.35f + ch)
            weight[bin] += w
            sr[bin] += red(p) * w
            sg[bin] += green(p) * w
            sb[bin] += blue(p) * w
        }
        var best = -1
        var bestW = 0f
        for (i in 0 until bins) {
            if (weight[i] > bestW) {
                bestW = weight[i]
                best = i
            }
        }
        if (best < 0 || bestW <= 0f) return null
        return argb(
            255,
            (sr[best] / bestW).roundToInt(),
            (sg[best] / bestW).roundToInt(),
            (sb[best] / bestW).roundToInt()
        )
    }

    /** Porsi piksel (alpha >= 200) dari seluruh piksel: 0..1. */
    fun coverage(pixels: IntArray): Float {
        if (pixels.isEmpty()) return 0f
        var n = 0
        for (p in pixels) if (alpha(p) >= 200) n++
        return n.toFloat() / pixels.size
    }

    /** Rata-rata warna berbobot alpha (opak). */
    fun averageColor(pixels: IntArray): Int {
        var w = 0f
        var r = 0f
        var g = 0f
        var b = 0f
        for (p in pixels) {
            val a = alpha(p) / 255f
            if (a <= 0f) continue
            w += a
            r += red(p) * a
            g += green(p) * a
            b += blue(p) * a
        }
        if (w <= 0f) return argb(255, 255, 255, 255)
        return argb(255, (r / w).roundToInt(), (g / w).roundToInt(), (b / w).roundToInt())
    }

    /** Porsi piksel buram yang nyaris putih (lum > 0.85, kroma < 0.12). */
    fun whiteFraction(pixels: IntArray, alphaMin: Int = 40): Float {
        var opaque = 0
        var white = 0
        for (p in pixels) {
            if (alpha(p) < alphaMin) continue
            opaque++
            if (luminance(p) > 0.85f && chroma(p) < 0.12f) white++
        }
        return if (opaque == 0) 0f else white.toFloat() / opaque
    }

    /**
     * Latar adaptive dianggap "kusam" (jadi kotak abu/putih pudar) bila transparan, atau nyaris
     * putih/abu terang tanpa warna.
     */
    fun isDullBackground(coverage: Float, average: Int): Boolean {
        if (coverage < 0.9f) return true
        return chroma(average) < 0.10f && luminance(average) > 0.35f
    }

    /** Warna cadangan yang stabil per paket (HSL, cukup jenuh). */
    fun fallbackColor(seed: String): Int {
        val hue = (seed.hashCode() and 0x7FFFFFFF) % 360
        return fromHsl(hue.toFloat(), 0.58f, 0.52f)
    }
}
