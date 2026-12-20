package com.senzaproject.xios.core.apps

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import com.senzaproject.xios.R
import com.senzaproject.xios.app.Graph
import com.senzaproject.xios.core.data.IconMode
import com.senzaproject.xios.core.data.IconShape
import com.senzaproject.xios.core.model.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/**
 * Versi pipeline render ikon. Naikkan setiap kali hasil render berubah supaya bitmap lama di cache
 * memori tidak terpakai (cache hanya di memori, jadi cukup dimasukkan ke kunci).
 */
const val RENDER_VERSION = 3

/** Memuat ikon di Dispatchers.Default dengan LruCache bitmap berukuran tepat. */
class IconLoader(private val apps: AppRepository) {

    private val cache = object : LruCache<String, ImageBitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
    ) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4 / 1024
    }

    private fun cacheKey(app: AppInfo, sizePx: Int, shape: IconShape, mode: IconMode, accent: Int) =
        "${app.key}|v$RENDER_VERSION|$sizePx|${shape.ordinal}|${mode.ordinal}|${if (mode == IconMode.TINTED) accent else 0}"

    fun peek(app: AppInfo, sizePx: Int, shape: IconShape, mode: IconMode, accent: Int): ImageBitmap? =
        cache.get(cacheKey(app, sizePx, shape, mode, accent))

    suspend fun load(app: AppInfo, sizePx: Int, shape: IconShape, mode: IconMode, accent: Int): ImageBitmap? =
        withContext(Dispatchers.Default) {
            val key = cacheKey(app, sizePx, shape, mode, accent)
            cache.get(key)?.let { return@withContext it }
            val drawable = drawableFor(app) ?: return@withContext null
            val image = try {
                render(app, drawable, sizePx.coerceAtLeast(8), shape, mode, accent).asImageBitmap()
            } catch (_: Throwable) {
                return@withContext null
            }
            cache.put(key, image)
            image
        }

    /** Buang semua entri cache milik sebuah paket (kunci: "paket/aktivitas|..."). */
    fun invalidate(packageName: String) {
        cache.snapshot().keys
            .filter { it.substringBefore('|').substringBefore('/') == packageName }
            .forEach { cache.remove(it) }
    }

    /**
     * Ikon XIOS sendiri dimuat langsung dari resource aplikasi (rumah hijau di atas latar gelap)
     * agar tidak terpengaruh ikon bertema/ikon sistem; aplikasi lain lewat LauncherApps.
     */
    private fun drawableFor(app: AppInfo): Drawable? {
        val ctx = Graph.appContext
        if (app.packageName == ctx.packageName) {
            try {
                ContextCompat.getDrawable(ctx, R.mipmap.ic_launcher)?.let { return it.mutate() }
            } catch (_: Exception) {
            }
        }
        return apps.iconDrawable(app.key)
    }

    // ---------------------------------------------------------------- render

    private fun render(app: AppInfo, d: Drawable, size: Int, shape: IconShape, mode: IconMode, accent: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val sizeF = size.toFloat()
        val layer = canvas.saveLayer(0f, 0f, sizeF, sizeF, null)

        val adaptive = d as? AdaptiveIconDrawable
        val hasMono = adaptive != null && Build.VERSION.SDK_INT >= 33 && adaptive.monochrome != null
        val lumTint = mode == IconMode.TINTED && shape != IconShape.ORIGINAL && !hasMono
        when {
            lumTint -> drawTintedByLuminance(canvas, app, d, adaptive, size, accent)
            adaptive != null && shape == IconShape.ORIGINAL -> {
                adaptive.setBounds(0, 0, size, size)
                adaptive.draw(canvas)
                if (mode == IconMode.DARK) canvas.drawColor(android.graphics.Color.argb(120, 0, 0, 0), PorterDuff.Mode.SRC_ATOP)
            }
            adaptive != null -> drawAdaptive(canvas, adaptive, size, mode, accent, app.packageName)
            shape == IconShape.ORIGINAL -> {
                d.setBounds(0, 0, size, size)
                d.draw(canvas)
            }
            else -> drawLegacy(canvas, d, size, mode, accent, app.packageName)
        }

        if (shape != IconShape.ORIGINAL) {
            // Kilau lembut dari atas (putih 10%) memudar di 45% tinggi.
            val gloss = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, sizeF * 0.45f,
                    IconMath.argb(26, 255, 255, 255), IconMath.argb(0, 255, 255, 255), Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, sizeF, sizeF * 0.45f, gloss)

            val mask = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
            canvas.drawPath(shapePath(shape, sizeF), mask)

            // Sorotan tepi dalam: gradien putih 55% di atas -> 5% di bawah.
            val sw = max(1f, sizeF * 0.012f)
            val edge = shapePath(shape, sizeF - sw).also { it.offset(sw / 2f, sw / 2f) }
            val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = sw
                shader = LinearGradient(
                    0f, 0f, 0f, sizeF,
                    IconMath.argb(140, 255, 255, 255), IconMath.argb(13, 255, 255, 255), Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(edge, edgePaint)
        }
        canvas.restoreToCount(layer)
        return out
    }

    private fun gradientFill(canvas: Canvas, size: Int, top: Int, bottom: Int) {
        val p = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, size.toFloat(), top, bottom, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
    }

    /** Gambar [d] ke bitmap n x n dengan bounds tertentu lalu ambil pikselnya. */
    private fun samplePixels(d: Drawable?, n: Int, left: Int, top: Int, right: Int, bottom: Int): IntArray? {
        if (d == null) return null
        val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        try {
            d.setBounds(left, top, right, bottom)
            d.draw(Canvas(bmp))
            val px = IntArray(n * n)
            bmp.getPixels(px, 0, n, 0, 0, n, n)
            return px
        } finally {
            bmp.recycle()
        }
    }

    private val WHITE_TOP = IconMath.argb(255, 255, 255, 255)
    private val WHITE_BOTTOM = IconMath.argb(255, 242, 242, 247)
    private val DARK_TOP = IconMath.argb(255, 0x1C, 0x1C, 0x1E)
    private val DARK_BOTTOM = IconMath.argb(255, 0x2C, 0x2C, 0x2E)
    private val SOFT_WHITE = IconMath.argb(255, 0xE8, 0xE8, 0xED)

    /**
     * Warna latar pengganti untuk ikon yang latarnya transparan/kusam. Foreground yang dominan
     * putih butuh latar berwarna; foreground berwarna atau gelap cukup di atas putih bersih.
     */
    private fun backingFor(fgPixels: IntArray?, seed: String): Pair<Int, Int> {
        if (fgPixels == null) return WHITE_TOP to WHITE_BOTTOM
        val whiteFrac = IconMath.whiteFraction(fgPixels)
        if (whiteFrac < 0.6f) return WHITE_TOP to WHITE_BOTTOM
        val dom = IconMath.dominantColor(fgPixels)
        val base = if (dom != null && IconMath.luminance(dom) < 0.75f) dom else IconMath.fallbackColor(seed)
        return IconMath.gradientPair(base)
    }

    private fun isDarkGlyph(fgPixels: IntArray?): Boolean {
        if (fgPixels == null) return false
        val dom = IconMath.dominantColor(fgPixels, ignoreNearWhite = false) ?: return false
        return IconMath.luminance(dom) < 0.30f
    }

    private fun drawAdaptive(canvas: Canvas, adaptive: AdaptiveIconDrawable, size: Int, mode: IconMode, accent: Int, seed: String) {
        val bg = adaptive.background
        val fg = adaptive.foreground
        val inset = (size * 0.25f).toInt()
        val bounds = Rect(-inset, -inset, size + inset, size + inset)
        val mono: Drawable? =
            if (mode != IconMode.NORMAL && Build.VERSION.SDK_INT >= 33) adaptive.monochrome else null

        if (mode == IconMode.TINTED && mono != null) {
            val (top, bottom) = IconMath.tintedBackground(accent)
            gradientFill(canvas, size, top, bottom)
            val m = mono.mutate()
            m.setBounds(bounds.left, bounds.top, bounds.right, bounds.bottom)
            m.colorFilter = PorterDuffColorFilter(IconMath.tintedForeground(accent), PorterDuff.Mode.SRC_IN)
            m.draw(canvas)
            return
        }
        if (mode == IconMode.DARK && mono != null) {
            gradientFill(canvas, size, DARK_TOP, DARK_BOTTOM)
            val m = mono.mutate()
            m.setBounds(bounds.left, bounds.top, bounds.right, bounds.bottom)
            m.colorFilter = PorterDuffColorFilter(SOFT_WHITE, PorterDuff.Mode.SRC_IN)
            m.draw(canvas)
            return
        }

        val n = 32
        val q = (n * 0.25f).toInt()
        val bgPx = samplePixels(bg, n, -q, -q, n + q, n + q)
        val fgPx = samplePixels(fg, n, -q, -q, n + q, n + q)

        if (mode == IconMode.DARK) {
            gradientFill(canvas, size, DARK_TOP, DARK_BOTTOM)
            fg?.let {
                it.setBounds(bounds.left, bounds.top, bounds.right, bounds.bottom)
                if (isDarkGlyph(fgPx)) it.colorFilter = PorterDuffColorFilter(SOFT_WHITE, PorterDuff.Mode.SRC_IN)
                it.draw(canvas)
            }
            return
        }

        // NORMAL (dan dasar untuk TINTED tanpa layer monokrom).
        val dull = bg == null || bgPx == null ||
            IconMath.isDullBackground(IconMath.coverage(bgPx), IconMath.averageColor(bgPx))
        if (dull) {
            val (top, bottom) = backingFor(fgPx, seed)
            gradientFill(canvas, size, top, bottom)
        } else {
            bg?.let {
                it.setBounds(bounds.left, bounds.top, bounds.right, bounds.bottom)
                it.draw(canvas)
            }
        }
        fg?.let {
            it.setBounds(bounds.left, bounds.top, bounds.right, bounds.bottom)
            it.draw(canvas)
        }
    }

    private fun drawLegacy(canvas: Canvas, d: Drawable, size: Int, mode: IconMode, accent: Int, seed: String) {
        val n = 32
        val px = samplePixels(d, n, 0, 0, n, n)
        val cover = if (px != null) IconMath.coverage(px) else 0f
        val filled = cover >= 0.80f

        if (mode == IconMode.DARK && !filled) {
            gradientFill(canvas, size, DARK_TOP, DARK_BOTTOM)
            val pad = (size * 0.15f).toInt()
            d.setBounds(pad, pad, size - pad, size - pad)
            if (isDarkGlyph(px)) d.colorFilter = PorterDuffColorFilter(SOFT_WHITE, PorterDuff.Mode.SRC_IN)
            d.draw(canvas)
            return
        }

        if (filled) {
            // Seni penuh (mis. kotak berwarna): isi sudut dengan warna dominan, lalu gambar penuh.
            val base = px?.let { IconMath.dominantColor(it, ignoreNearWhite = false) } ?: WHITE_TOP
            val (top, bottom) = IconMath.gradientPair(base)
            gradientFill(canvas, size, top, bottom)
            d.setBounds(0, 0, size, size)
            d.draw(canvas)
        } else {
            val (top, bottom) = backingFor(px, seed)
            gradientFill(canvas, size, top, bottom)
            val pad = (size * 0.15f).toInt()
            d.setBounds(pad, pad, size - pad, size - pad)
            d.draw(canvas)
        }
        if (mode == IconMode.DARK) canvas.drawColor(android.graphics.Color.argb(100, 0, 0, 0), PorterDuff.Mode.SRC_ATOP)
    }

    /**
     * Mode Tinted tanpa layer monokrom: gambar ikon normal ke bitmap sementara, ubah menjadi
     * luminansi, lalu petakan ke rentang aksen gelap -> aksen terang (dibalik bila ikon dominan
     * terang, supaya hasilnya gelap berglif terang seperti iOS).
     */
    private fun drawTintedByLuminance(
        canvas: Canvas, app: AppInfo, d: Drawable, adaptive: AdaptiveIconDrawable?, size: Int, accent: Int
    ) {
        val art = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        try {
            val ac = Canvas(art)
            if (adaptive != null) drawAdaptive(ac, adaptive, size, IconMode.NORMAL, accent, app.packageName)
            else drawLegacy(ac, d, size, IconMode.NORMAL, accent, app.packageName)

            val tiny = Bitmap.createScaledBitmap(art, 8, 8, true)
            val px = IntArray(64)
            tiny.getPixels(px, 0, 8, 0, 0, 8, 8)
            if (tiny !== art) tiny.recycle()
            val invert = IconMath.luminance(IconMath.averageColor(px)) > 0.6f

            val dark = IconMath.tintedBackground(accent).second
            val light = IconMath.tintedForeground(accent)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(luminanceMatrix(dark, light, invert))
            }
            canvas.drawBitmap(art, 0f, 0f, paint)
        } finally {
            art.recycle()
        }
    }

    private fun luminanceMatrix(dark: Int, light: Int, invert: Boolean): ColorMatrix {
        val dr = IconMath.red(dark) / 255f
        val dg = IconMath.green(dark) / 255f
        val db = IconMath.blue(dark) / 255f
        val lr = IconMath.red(light) / 255f
        val lg = IconMath.green(light) / 255f
        val lb = IconMath.blue(light) / 255f
        val s = if (invert) -1f else 1f
        val base = if (invert) 1f else 0f
        fun row(d: Float, l: Float): FloatArray {
            val k = (l - d) * s
            val off = (d + (l - d) * base) * 255f
            return floatArrayOf(k * 0.299f, k * 0.587f, k * 0.114f, 0f, off)
        }
        val r = row(dr, lr)
        val g = row(dg, lg)
        val b = row(db, lb)
        return ColorMatrix(
            floatArrayOf(
                r[0], r[1], r[2], r[3], r[4],
                g[0], g[1], g[2], g[3], g[4],
                b[0], b[1], b[2], b[3], b[4],
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    companion object {
        fun shapePath(shape: IconShape, s: Float): Path = when (shape) {
            IconShape.SQUIRCLE -> squircle(s)
            IconShape.CIRCLE -> Path().apply { addOval(0f, 0f, s, s, Path.Direction.CW) }
            IconShape.ROUNDED -> Path().apply { addRoundRect(0f, 0f, s, s, s * 0.2237f, s * 0.2237f, Path.Direction.CW) }
            IconShape.ORIGINAL -> Path().apply { addRect(0f, 0f, s, s, Path.Direction.CW) }
        }

        /** Superellipse (n = 5, 360 langkah) yang meniru lekuk \"continuous corner\" iOS. */
        private fun squircle(s: Float): Path {
            val path = Path()
            val r = s / 2.0
            val steps = 360
            for (i in 0..steps) {
                val t = 2.0 * PI * i / steps
                val c = cos(t)
                val sn = sin(t)
                val x = r + r * sign(c) * abs(c).pow(2.0 / 5.0)
                val y = r + r * sign(sn) * abs(sn).pow(2.0 / 5.0)
                if (i == 0) path.moveTo(x.toFloat(), y.toFloat()) else path.lineTo(x.toFloat(), y.toFloat())
            }
            path.close()
            return path
        }
    }
}
