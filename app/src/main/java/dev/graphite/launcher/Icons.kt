package dev.graphite.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.util.DisplayMetrics
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/** Shaped icons, rendered once off the main thread and kept in memory. */
object IconCache {
    private val cache = ConcurrentHashMap<String, ImageBitmap>()

    fun key(app: AppEntry, shape: IconShape, px: Int) = "${app.key}|${shape.name}|$px"

    fun peek(key: String): ImageBitmap? = cache[key]

    fun evict(packageName: String) {
        cache.keys.removeAll { it.startsWith("$packageName/") }
    }

    suspend fun load(context: Context, app: AppEntry, shape: IconShape, px: Int): ImageBitmap {
        val key = key(app, shape, px)
        cache[key]?.let { return it }
        return withContext(Dispatchers.Default) {
            // Ask for the highest density so legacy bitmap icons stay sharp.
            val drawable = app.info.getIcon(DisplayMetrics.DENSITY_XXXHIGH)
                ?: context.packageManager.defaultActivityIcon
            IconShaper.render(drawable, px, shape).asImageBitmap().also { cache[key] = it }
        }
    }
}

/**
 * Gives every icon the same crisp silhouette.
 *
 * Adaptive icons are composed from their layers. Older bitmap icons that already
 * fill a tile are stretched edge to edge; ones with a custom outline are centred
 * on a neutral dark tile.
 */
object IconShaper {
    private const val TILE = 0xFF1B2028.toInt()
    private const val EDGE = 0x24FFFFFF

    fun render(drawable: Drawable, size: Int, shape: IconShape): Bitmap {
        val content = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val cc = Canvas(content)
        if (drawable is AdaptiveIconDrawable && (drawable.background != null || drawable.foreground != null)) {
            cc.drawColor(TILE)
            // Layers are 108dp for a 72dp viewport, so they overhang the tile by a quarter each side.
            val o = (size * 0.25f).roundToInt()
            drawable.background?.apply { setBounds(-o, -o, size + o, size + o); draw(cc) }
            drawable.foreground?.apply { setBounds(-o, -o, size + o, size + o); draw(cc) }
        } else {
            drawLegacy(drawable, cc, size)
        }

        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        fill.shader = BitmapShader(content, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        canvas.drawPath(path(size.toFloat(), shape, 0f), fill)

        // Hairline edge so dark icons still read as a tile on a dark background.
        val strokeWidth = max(1f, size / 96f)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = EDGE
        }
        canvas.drawPath(path(size.toFloat(), shape, strokeWidth / 2f), stroke)
        content.recycle()
        return out
    }

    private fun drawLegacy(drawable: Drawable, cc: Canvas, size: Int) {
        val src = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(Canvas(src))
        val px = IntArray(size * size)
        src.getPixels(px, 0, size, 0, 0, size, size)

        var left = size
        var top = size
        var right = -1
        var bottom = -1
        var opaque = 0
        for (y in 0 until size) {
            val row = y * size
            for (x in 0 until size) {
                if (px[row + x] ushr 24 > 40) {
                    opaque++
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }
        cc.drawColor(TILE)
        if (right < left) {
            src.recycle()
            return
        }
        val w = right - left + 1
        val h = bottom - top + 1
        val coverage = opaque.toFloat() / (w * h)
        val aspect = w.toFloat() / h
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val from = Rect(left, top, right + 1, bottom + 1)
        if (coverage >= 0.88f && aspect in 0.9f..1.1f && w >= size * 0.6f) {
            // Already a filled tile: stretch it to the edges and fill any corner gaps with its own colour.
            val sampleY = (top + (h * 0.06f).toInt()).coerceAtMost(size - 1)
            cc.drawColor(px[sampleY * size + left + w / 2] or 0xFF000000.toInt())
            val over = size * 0.02f
            cc.drawBitmap(src, from, RectF(-over, -over, size + over, size + over), paint)
        } else {
            val scale = size * 0.66f / max(w, h)
            val dw = w * scale
            val dh = h * scale
            cc.drawBitmap(src, from, RectF((size - dw) / 2f, (size - dh) / 2f, (size + dw) / 2f, (size + dh) / 2f), paint)
        }
        src.recycle()
    }

    fun path(size: Float, shape: IconShape, inset: Float): Path {
        val path = Path()
        val box = RectF(inset, inset, size - inset, size - inset)
        when (shape) {
            IconShape.CIRCLE -> path.addOval(box, Path.Direction.CW)
            IconShape.ROUNDED -> {
                val r = size * 0.24f
                path.addRoundRect(box, r, r, Path.Direction.CW)
            }
            IconShape.SQUIRCLE -> {
                // Superellipse: continuous curvature, no flat-to-arc seam at the corners.
                val c = size / 2f
                val radius = c - inset
                val exponent = 2.0 / 4.0
                val steps = 180
                for (i in 0..steps) {
                    val t = 2.0 * Math.PI * i / steps
                    val ct = cos(t)
                    val st = sin(t)
                    val x = c + radius * (sign(ct) * abs(ct).pow(exponent)).toFloat()
                    val y = c + radius * (sign(st) * abs(st).pow(exponent)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
        }
        return path
    }
}
