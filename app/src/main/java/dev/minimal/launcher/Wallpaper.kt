package dev.minimal.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.drawable.Drawable
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.round
import kotlin.math.sin
import kotlin.random.Random

/** Os cinco papéis de parede. São desenhados em código, então não ocupam espaço com imagens. */
enum class Wallpaper(val id: String, val label: String) {
    PRETO("preto", "Preto"),
    NATUREZA("natureza", "Natureza"),
    TECNOLOGIA("tecnologia", "Tecnologia"),
    ESPACO("espaco", "Espaço"),
    OCEANO("oceano", "Oceano");

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: PRETO
    }
}

/**
 * Desenha um [Wallpaper] do tamanho da view.
 * [referenceWidth] serve para as miniaturas: os detalhes encolhem na mesma proporção da tela.
 */
class WallpaperDrawable(
    private val kind: Wallpaper,
    private val density: Float,
    private val referenceWidth: Int? = null,
) : Drawable() {

    private var cache: Bitmap? = null

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        var bmp = cache
        if (bmp == null || bmp.width != b.width() || bmp.height != b.height()) {
            bmp?.recycle()
            bmp = Bitmap.createBitmap(b.width(), b.height(), Bitmap.Config.ARGB_8888)
            val dp = referenceWidth?.let { density * b.width() / it } ?: density
            WallpaperPainter.paint(Canvas(bmp), b.width().toFloat(), b.height().toFloat(), kind, dp)
            cache = bmp
        }
        canvas.drawBitmap(bmp, b.left.toFloat(), b.top.toFloat(), null)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}

private object WallpaperPainter {

    private fun c(hex: String) = Color.parseColor(hex)

    fun paint(cv: Canvas, w: Float, h: Float, kind: Wallpaper, dp: Float) {
        val r = Random(7)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        when (kind) {
            Wallpaper.PRETO -> { cv.drawColor(Color.BLACK); return }
            Wallpaper.NATUREZA -> nature(cv, w, h, r, p)
            Wallpaper.TECNOLOGIA -> tech(cv, w, h, dp, r, p)
            Wallpaper.ESPACO -> space(cv, w, h, dp, r, p)
            Wallpaper.OCEANO -> ocean(cv, w, h, dp, p)
        }
        drawScrim(cv, 0f, 0f, w, h)
    }

    private fun nature(cv: Canvas, w: Float, h: Float, r: Random, p: Paint) {
        p.shader = LinearGradient(
            0f, 0f, 0f, h * 0.72f,
            intArrayOf(c("#10243a"), c("#4f5d7a"), c("#d99a6c"), c("#f0c08a")),
            floatArrayOf(0f, 0.5f, 0.85f, 1f), Shader.TileMode.CLAMP,
        )
        cv.drawRect(0f, 0f, w, h, p)
        p.shader = null
        p.color = Color.argb(230, 255, 226, 180)
        cv.drawCircle(w * 0.68f, h * 0.52f, w * 0.08f, p)

        val layers = listOf(
            Triple(0.58f, 0.10f, "#4b5f73"), Triple(0.65f, 0.09f, "#33475a"),
            Triple(0.74f, 0.07f, "#1f3140"), Triple(0.85f, 0.06f, "#0f1c26"),
        )
        for ((base, amp, color) in layers) {
            val path = Path().apply {
                moveTo(0f, h)
                for (i in 0..12) lineTo(i / 12f * w, h * (base - r.nextFloat() * amp))
                lineTo(w, h)
                close()
            }
            p.color = c(color)
            cv.drawPath(path, p)
        }
    }

    private fun tech(cv: Canvas, w: Float, h: Float, dp: Float, r: Random, p: Paint) {
        p.shader = LinearGradient(0f, 0f, w, h, c("#050912"), c("#0b1d2e"), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, w, h, p)
        p.shader = null

        val step = 24 * dp
        p.style = Paint.Style.STROKE
        p.strokeWidth = dp
        p.color = Color.argb(15, 80, 200, 255)
        var x = 0f
        while (x <= w) { cv.drawLine(x, 0f, x, h, p); x += step }
        var y = 0f
        while (y <= h) { cv.drawLine(0f, y, w, y, p); y += step }

        val dirs = listOf(1 to 0, 0 to 1, -1 to 0, 0 to -1, 1 to 1, 1 to -1, -1 to 1)
        val cols = floor(w / step)
        val rows = floor(h / step)
        p.strokeWidth = 1.4f * dp
        repeat(30) {
            var px = round(r.nextFloat() * cols) * step
            var py = round(r.nextFloat() * rows) * step
            p.color = Color.argb(((0.18f + r.nextFloat() * 0.35f) * 255).toInt(), 34, 211, 238)
            p.style = Paint.Style.FILL
            cv.drawCircle(px, py, 2.2f * dp, p)
            p.style = Paint.Style.STROKE
            val path = Path().apply { moveTo(px, py) }
            repeat(2 + r.nextInt(4)) {
                val (dx, dy) = dirs[r.nextInt(dirs.size)]
                val len = (1 + r.nextInt(4)) * step
                px += dx * len; py += dy * len
                path.lineTo(px, py)
            }
            cv.drawPath(path, p)
            cv.drawCircle(px, py, 3 * dp, p)
        }
    }

    private fun space(cv: Canvas, w: Float, h: Float, dp: Float, r: Random, p: Paint) {
        p.shader = RadialGradient(w * 0.3f, h * 0.25f, h * 0.9f, c("#23124a"), c("#07050f"), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, w, h, p)
        p.shader = null
        repeat(280) {
            p.color = Color.argb(((0.3f + r.nextFloat() * 0.7f) * 255).toInt(), 255, 255, 255)
            val radius = (0.3f + r.nextFloat() * r.nextFloat() * 1.4f) * dp
            cv.drawCircle(r.nextFloat() * w, r.nextFloat() * h, radius, p)
        }
        val cx = w * 0.82f
        val cy = h * 0.84f
        val pr = w * 0.38f
        p.shader = RadialGradient(
            cx - pr * 0.4f, cy - pr * 0.5f, pr * 1.5f,
            intArrayOf(c("#e08a5c"), c("#8a3b52"), c("#1a0a1f")),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
        )
        cv.drawCircle(cx, cy, pr, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2 * dp
        p.color = Color.argb(90, 240, 200, 170)
        cv.save()
        cv.rotate(-20f, cx, cy)
        cv.drawOval(RectF(cx - pr * 1.6f, cy - pr * 0.25f, cx + pr * 1.6f, cy + pr * 0.25f), p)
        cv.restore()
    }

    private fun ocean(cv: Canvas, w: Float, h: Float, dp: Float, p: Paint) {
        p.shader = LinearGradient(0f, 0f, 0f, h * 0.46f, c("#0b1830"), c("#2c4f78"), Shader.TileMode.CLAMP)
        cv.drawRect(0f, 0f, w, h, p)
        p.shader = null
        p.color = Color.argb(230, 235, 240, 255)
        cv.drawCircle(w * 0.3f, h * 0.2f, w * 0.05f, p)

        val top = c("#1d5a80")
        val bottom = c("#061a2c")
        for (i in 0 until 8) {
            val y0 = h * (0.45f + i * 0.075f)
            val path = Path().apply {
                moveTo(0f, h)
                lineTo(0f, y0)
                var x = 0f
                while (x <= w) {
                    val wave = sin((x / w) * PI * 2 * (1.5 + i * 0.3) + i).toFloat()
                    lineTo(x, y0 + wave * h * 0.008f * (1 + i * 0.4f))
                    x += 4 * dp
                }
                lineTo(w, h)
                close()
            }
            p.color = blend(top, bottom, i / 7f)
            cv.drawPath(path, p)
        }
        // Reflexo da lua na água.
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.5f * dp
        p.color = Color.argb(46, 255, 255, 255)
        for (i in 0 until 9) {
            val y = h * (0.47f + i * 0.03f)
            val half = w * (0.05f - i * 0.004f)
            cv.drawLine(w * 0.3f - half, y, w * 0.3f + half, y, p)
        }
    }

    private fun blend(a: Int, b: Int, t: Float) = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt(),
    )
}

/** Escurece o topo e a base para o texto continuar legível sobre qualquer fundo. */
internal fun drawScrim(cv: Canvas, left: Float, top: Float, w: Float, h: Float) {
    val p = Paint()
    p.shader = LinearGradient(
        0f, top, 0f, top + h,
        intArrayOf(Color.argb(115, 0, 0, 0), Color.argb(26, 0, 0, 0), Color.argb(26, 0, 0, 0), Color.argb(90, 0, 0, 0)),
        floatArrayOf(0f, 0.35f, 0.65f, 1f), Shader.TileMode.CLAMP,
    )
    cv.drawRect(left, top, left + w, top + h, p)
}

/** Foto do usuário cortada para preencher a tela (center crop), com o mesmo escurecimento. */
class PhotoDrawable(private val bitmap: Bitmap) : Drawable() {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val matrix = Matrix()

    override fun onBoundsChange(bounds: Rect) {
        val scale = max(bounds.width() / bitmap.width.toFloat(), bounds.height() / bitmap.height.toFloat())
        matrix.setScale(scale, scale)
        matrix.postTranslate(
            bounds.left + (bounds.width() - bitmap.width * scale) / 2,
            bounds.top + (bounds.height() - bitmap.height * scale) / 2,
        )
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        canvas.save()
        canvas.clipRect(b)
        canvas.drawBitmap(bitmap, matrix, paint)
        canvas.restore()
        drawScrim(canvas, b.left.toFloat(), b.top.toFloat(), b.width().toFloat(), b.height().toFloat())
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.OPAQUE
}

/**
 * Drawable do papel de parede com este [id]. [thumbWidth] pede uma versão pequena (miniatura).
 * Se a foto não existir mais, volta para o preto.
 */
fun wallpaperDrawable(context: Context, id: String, thumbWidth: Int? = null): Drawable {
    CustomWallpapers.fileFor(context, id)?.let { file ->
        val bitmap = if (thumbWidth != null) {
            CustomWallpapers.decodeThumb(file, thumbWidth)
        } else {
            BitmapFactory.decodeFile(file.path)
        }
        if (bitmap != null) return PhotoDrawable(bitmap)
    }
    val density = context.resources.displayMetrics.density
    val reference = if (thumbWidth != null) context.resources.displayMetrics.widthPixels else null
    return WallpaperDrawable(Wallpaper.fromId(id), density, reference)
}
